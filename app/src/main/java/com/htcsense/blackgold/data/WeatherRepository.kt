package com.htcsense.blackgold.data

import android.content.Context
import android.util.Log
import com.htcsense.blackgold.util.LocationUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Single source of truth for weather (spec section 7).
 *
 * Rules:
 *  - one network call per refresh, never per minute;
 *  - the last successful reading is persisted so the widget still renders
 *    something meaningful with no connectivity;
 *  - a mutex collapses concurrent refreshes (tick + WorkManager + manual tap)
 *    into a single request.
 */
class WeatherRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val api = WeatherApiFactory.forecast
    private val geocoding = WeatherApiFactory.geocoding
    private val mutex = Mutex()

    /**
     * The current reading as observable state.
     *
     * Reading the cache on every recomposition left the screen showing a stale
     * value: pressing Refresh downloaded and persisted a new reading, the
     * widget repainted, and the UI only caught up after a process restart.
     * Emitting here instead means every writer - the manual Refresh button, the
     * WorkManager job, the minute tick - updates the app for free.
     */
    private val _state = MutableStateFlow<Weather?>(null)
    val state: StateFlow<Weather?> = _state.asStateFlow()

    init {
        _state.value = readCache()
    }

    /** The cached reading, or null if nothing was ever fetched. */
    fun cached(): Weather? = readCache()

    private fun readCache(): Weather? {
        val raw = prefs.getString(KEY_PAYLOAD, null) ?: return null
        return runCatching { parse(JSONObject(raw)) }.getOrNull()
    }

    /**
     * Refresh, keeping the old reading on any failure.
     *
     * @return the fresh reading on success, otherwise the cached one, otherwise null.
     */
    suspend fun refresh(settings: Settings, force: Boolean = false): Weather? = withContext(Dispatchers.IO) {
        if (!force && mutex.isLocked) return@withContext cached()
        mutex.withLock {
            val city = resolveCity(settings) ?: return@withLock cached()
            try {
                val response = api.forecast(
                    latitude = city.latitude,
                    longitude = city.longitude,
                )
                val current = response.current
                val temp = current?.temperature_2m
                if (temp == null) {
                    Log.w(TAG, "forecast returned no current temperature")
                    return@withLock cached()
                }
                val reading = Weather(
                    temperatureC = temp,
                    weatherCode = current.weather_code ?: 0,
                    isDay = (current.is_day ?: 1) == 1,
                    highC = response.daily?.temperature_2m_max?.firstOrNull(),
                    lowC = response.daily?.temperature_2m_min?.firstOrNull(),
                    cityName = city.shortName,
                    fetchedAt = System.currentTimeMillis(),
                    sunriseAt = todayAt(response.daily?.sunrise),
                    sunsetAt = todayAt(response.daily?.sunset),
                )
                persist(reading)
                reading
            } catch (t: Throwable) {
                // Offline, DNS failure, HTTP error: keep showing the last known data.
                Log.w(TAG, "weather refresh failed, keeping cached reading", t)
                cached()
            }
        }
    }

    /**
     * Refresh only when the cached reading is older than [intervalMs].
     *
     * The minute tick calls this so an ordinary clock update costs no network
     * traffic at all (spec sections 6 and 7).
     */
    suspend fun refreshIfStale(
        settings: Settings,
        intervalMs: Long = DEFAULT_INTERVAL_MS,
    ): Weather? {
        val cached = cached()
        val age = System.currentTimeMillis() - (cached?.fetchedAt ?: 0L)
        return if (cached == null || age > intervalMs) refresh(settings) else cached
    }

    suspend fun searchCity(query: String): List<City> = withContext(Dispatchers.IO) {
        runCatching {
            geocoding.search(query.trim()).results.orEmpty().map {
                City(
                    name = it.name,
                    country = it.country.orEmpty(),
                    admin = it.admin1.orEmpty(),
                    latitude = it.latitude,
                    longitude = it.longitude,
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Automatic city detection is optional; without a permission or a stored
     * city we simply have no weather rather than blocking anything (spec §9).
     */
    private suspend fun resolveCity(settings: Settings): City? {
        if (settings.useAutoLocation) {
            val located = LocationUtils.lastKnownCityName(appContext)
            if (located != null) {
                val results = searchCity(located)
                results.firstOrNull()?.let { return it }
            }
        }
        return settings.city
    }

    private fun persist(weather: Weather) {
        val json = JSONObject().apply {
            put("t", weather.temperatureC)
            put("c", weather.weatherCode)
            put("d", if (weather.isDay) 1 else 0)
            weather.highC?.let { put("hi", it) }
            weather.lowC?.let { put("lo", it) }
            weather.sunriseAt?.let { put("sr", it) }
            weather.sunsetAt?.let { put("ss", it) }
            put("n", weather.cityName)
            put("at", weather.fetchedAt)
        }
        prefs.edit().putString(KEY_PAYLOAD, json.toString()).apply()
        _state.value = weather
    }

    /**
     * First element of a daily array as epoch millis.
     *
     * `forecast_days=1`, so index 0 is the day being shown. The endpoint answers
     * in seconds (see [WeatherApi.forecast] on why), and a missing value arrives
     * as zero or null - both mean "no sun time", not midnight.
     */
    private fun todayAt(values: List<Long?>?): Long? =
        values?.firstOrNull()?.takeIf { it != 0L }?.let { it * 1000L }

    private fun parse(json: JSONObject): Weather? {
        val temp = json.optDouble("t", Double.NaN)
        if (temp.isNaN()) return null
        return Weather(
            temperatureC = temp,
            weatherCode = json.optInt("c", 0),
            isDay = json.optInt("d", 1) == 1,
            highC = if (json.has("hi")) json.optDouble("hi") else null,
            lowC = if (json.has("lo")) json.optDouble("lo") else null,
            sunriseAt = if (json.has("sr")) json.optLong("sr") else null,
            sunsetAt = if (json.has("ss")) json.optLong("ss") else null,
            cityName = json.optString("n"),
            fetchedAt = json.optLong("at", System.currentTimeMillis()),
        )
    }

    companion object {
        private const val TAG = "WeatherRepository"
        private const val PREFS = "weather_cache"
        private const val KEY_PAYLOAD = "last_payload"

        /** Weather cadence: 30 minutes sits inside spec section 7's 30-60 range. */
        const val DEFAULT_INTERVAL_MS = 30 * 60 * 1000L
    }
}