package com.htcsense.blackgold.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.htcsense.blackgold.R
import com.htcsense.blackgold.util.LocaleUtils
import com.htcsense.blackgold.util.LocationUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Calendar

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
    private var metRetryAt = 0L

    /**
     * The current reading as observable state.
     *
     * Reading the cache on every recomposition left the screen showing a stale
     * value: pressing Refresh downloaded and persisted a new reading, the
     * widget repainted, and the UI only caught up after a process restart.
     * Emitting here instead means every writer - the manual Refresh button, the
     * WorkManager job, the minute tick - updates the app for free.
     */
    private val _readings = MutableStateFlow(
        WeatherSource.entries.mapNotNull { source -> readCache(source)?.let { source to it } }.toMap(),
    )
    val readings: StateFlow<Map<WeatherSource, Weather>> = _readings.asStateFlow()

    /** Last successful reading compatible with the selected model and place. */
    fun cached(settings: Settings): Weather? =
        _readings.value[settings.weatherSource]?.takeIf { it.matchesLocation(settings) }

    private fun cacheKey(source: WeatherSource): String =
        if (source == WeatherSource.AUTOMATIC) KEY_PAYLOAD else "${KEY_PAYLOAD}_${source.model}"

    private fun readCache(source: WeatherSource): Weather? {
        val raw = prefs.getString(cacheKey(source), null) ?: return null
        return runCatching { parse(JSONObject(raw)) }.getOrNull()
    }

    /**
     * Refresh, keeping the old reading on any failure.
     *
     * @return the fresh reading on success, otherwise the cached one, otherwise null.
     */
    suspend fun refresh(
        settings: Settings,
        force: Boolean = false,
        userActive: Boolean = false,
    ): Weather? = withContext(Dispatchers.IO) {
        val source = settings.weatherSource
        if (source == WeatherSource.MET_NORWAY && !userActive) return@withContext cached(settings)
        if (!force && mutex.isLocked) return@withContext cached(settings)
        mutex.withLock {
            try {
                val place = resolvePlace(settings) ?: return@withLock cached(settings)
                val forecast = when (source) {
                    WeatherSource.MET_NORWAY -> metNorwayForecast(place)
                    else -> openMeteoForecast(place, source)
                }
                if (forecast == null) {
                    Log.w(TAG, "forecast returned no current temperature")
                    return@withLock cached(settings)
                }
                val reading = forecast.copy(
                    cityName = place.name,
                    location = place.location,
                    countryCode = place.countryCode,
                )
                persist(source, reading)
                reading
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Offline, DNS failure, HTTP error: keep showing the last known data.
                Log.w(TAG, "${source.model} refresh failed, keeping its cached reading", e)
                cached(settings)
            }
        }
    }

    private suspend fun openMeteoForecast(place: ForecastPlace, source: WeatherSource): Weather? {
        val response = api.forecast(place.latitude, place.longitude, source.model)
        val current = response.current ?: return null
        val temperature = current.temperature_2m ?: return null
        val offset = response.utc_offset_seconds?.takeIf { it in -64800..64800 }
        val zoneId = response.timezone.toForecastZone()
        val zone = zoneId ?: offset?.let(ZoneOffset::ofTotalSeconds) ?: ZoneId.systemDefault()
        return Weather(
            temperatureC = temperature,
            weatherCode = current.weather_code ?: -1,
            isDay = (current.is_day ?: 1) == 1,
            highC = response.daily?.temperature_2m_max?.firstOrNull(),
            lowC = response.daily?.temperature_2m_min?.firstOrNull(),
            cityName = place.name,
            fetchedAt = System.currentTimeMillis(),
            sunriseAt = todayAt(response.daily?.sunrise),
            sunsetAt = todayAt(response.daily?.sunset),
            hourly = hourlyPoints(response.hourly),
            feelsLikeC = current.apparent_temperature,
            humidityPct = current.relative_humidity_2m?.roundToIntOrNull(),
            windKmh = current.wind_speed_10m,
            pressureHpa = current.pressure_msl,
            uvIndex = currentHourValue(response.hourly) { it.uv_index },
            visibilityM = currentHourValue(response.hourly) { it.visibility },
            daily = dailyPoints(response.daily, response.hourly, zone),
            forecastOffsetSeconds = offset,
            forecastTimeZoneId = zoneId?.id,
        )
    }

    private suspend fun metNorwayForecast(place: ForecastPlace): Weather? {
        if (SystemClock.elapsedRealtime() < metRetryAt) throw java.io.IOException("MET Norway rate limit")
        // MET Norway asks clients to truncate to four decimal places for caching.
        val lat = ((place.latitude * 10_000).toInt() / 10_000.0).toString()
        val lon = ((place.longitude * 10_000).toInt() / 10_000.0).toString()
        val zone = if (place.location == WeatherLocation.Automatic) {
            ZoneId.systemDefault()
        } else {
            val previous = readings.value.values.filter { it.location == place.location }
            place.timeZoneId.toForecastZone()
                ?: previous.firstNotNullOfOrNull { it.forecastTimeZoneId.toForecastZone() }
                ?: previous.firstNotNullOfOrNull { it.forecastOffsetSeconds?.let(ZoneOffset::ofTotalSeconds) }
                ?: ZoneId.systemDefault()
        }
        val forecast = try {
            WeatherApiFactory.metNorway.forecast(lat, lon)
        } catch (error: HttpException) {
            if (error.code() == 429) {
                val retrySeconds = error.response()?.headers()?.get("Retry-After")?.toLongOrNull() ?: 60L
                metRetryAt = SystemClock.elapsedRealtime() + retrySeconds.coerceIn(60, 86_400) * 1_000L
            }
            throw error
        }
        return forecast.reading(zone, Instant.now())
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
        userActive: Boolean = false,
    ): Weather? {
        val cached = cached(settings)
        val age = System.currentTimeMillis() - (cached?.fetchedAt ?: 0L)
        return if (cached == null || age > intervalMs) refresh(settings, userActive = userActive) else cached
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
                    countryCode = it.country_code,
                    timeZoneId = it.timezone,
                )
            }
        }.getOrDefault(emptyList())
    }

    private data class ForecastPlace(
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val location: WeatherLocation = WeatherLocation.Manual(latitude, longitude),
        val countryCode: String? = null,
        val timeZoneId: String? = null,
    )

    private suspend fun resolvePlace(settings: Settings): ForecastPlace? {
        if (settings.useAutoLocation) {
            val fix = LocationUtils.lastKnownLocation(appContext)
            if (fix != null) {
                val context = LocaleUtils.localized(appContext, settings.languageTag)
                val locale = context.resources.configuration.locales[0]
                val address = LocationUtils.addressAt(context, fix, locale)
                val name = address?.locality ?: address?.subAdminArea
                    ?: context.getString(R.string.weather_current_location)
                return ForecastPlace(
                    name.uppercase(locale), fix.latitude, fix.longitude,
                    WeatherLocation.Automatic, address?.countryCode,
                )
            }
        }
        val city = settings.city ?: return null
        return ForecastPlace(
            city.shortName, city.latitude, city.longitude,
            countryCode = city.countryCode, timeZoneId = city.timeZoneId,
        )
    }

    private fun persist(source: WeatherSource, weather: Weather) {
        val json = JSONObject().apply {
            put("t", weather.temperatureC)
            weather.countryCode?.let { put("country", it) }
            put("c", weather.weatherCode)
            put("d", if (weather.isDay) 1 else 0)
            weather.highC?.let { put("hi", it) }
            weather.lowC?.let { put("lo", it) }
            weather.sunriseAt?.let { put("sr", it) }
            weather.sunsetAt?.let { put("ss", it) }
            weather.feelsLikeC?.let { put("fk", it) }
            weather.humidityPct?.let { put("hu", it) }
            weather.windKmh?.let { put("ws", it) }
            weather.pressureHpa?.let { put("pr", it) }
            weather.uvIndex?.let { put("uv", it) }
            weather.visibilityM?.let { put("vi", it) }
            if (weather.hourly.isNotEmpty()) {
                // One short array per hour instead of an object per hour: this
                // sits in a SharedPreferences string, and the field names would
                // have cost more than the values.
                put("hr", JSONArray().apply {
                    weather.hourly.forEach {
                        put(
                            JSONArray()
                                .put(it.at)
                                .put(it.weatherCode)
                                .put(if (it.isDay) 1 else 0)
                                .put(it.temperatureC),
                        )
                    }
                })
            }
            put("n", weather.cityName)
            put("at", weather.fetchedAt)
            when (val location = weather.location) {
                WeatherLocation.Automatic -> put("auto", true)
                is WeatherLocation.Manual -> {
                    put("lat", location.latitude)
                    put("lon", location.longitude)
                }
                null -> Unit
            }
            weather.forecastOffsetSeconds?.let { put("tz", it) }
            weather.forecastTimeZoneId?.let { put("zone", it) }
            if (weather.daily.isNotEmpty()) {
                put("dy", JSONArray().apply {
                    weather.daily.forEach { d ->
                        put(
                            JSONArray()
                                .put(d.dateMillis)
                                .put(d.weatherCode)
                                .put(d.maxC)
                                .put(d.minC)
                                .put(JSONArray().apply {
                                    d.hours.forEach {
                                        put(
                                            JSONArray()
                                                .put(it.at)
                                                .put(it.weatherCode)
                                                .put(if (it.isDay) 1 else 0)
                                                .put(it.temperatureC),
                                        )
                                    }
                                }),
                        )
                    }
                })
            }
        }
        prefs.edit().putString(cacheKey(source), json.toString()).apply()
        _readings.update { it + (source to weather) }
    }

    /**
     * First element of a daily array as epoch millis.
     *
     * Index 0 is today, whatever `forecast_days` asks for. The endpoint answers
     * in seconds (see [WeatherApi.forecast] on why), and a missing value arrives
     * as zero or null - both mean "no sun time", not midnight.
     */
    private fun todayAt(values: List<Long?>?): Long? =
        values?.firstOrNull()?.takeIf { it != 0L }?.let { it * 1000L }

    /**
     * The hourly arrays joined into points, from the running hour onward.
     *
     * Past hours are dropped here rather than at render time: they are the past,
     * and caching them spends the payload on values nobody can read. A day is
     * kept, not the five the row shows, because a reading can sit in the cache
     * for hours before the next refresh and the row still has to have something.
     */
    private fun hourlyPoints(dto: HourlyDto?): List<HourPoint> {
        if (dto == null) return emptyList()
        val times = dto.time.orEmpty()
        if (times.isEmpty()) return emptyList()
        val from = hourStart(System.currentTimeMillis())
        val out = ArrayList<HourPoint>(HOURLY_KEEP)
        for (i in times.indices) {
            val millis = times[i]?.times(1000L) ?: continue
            if (millis < from) continue
            val temp = dto.temperature_2m?.getOrNull(i) ?: continue
            out += HourPoint(
                at = millis,
                temperatureC = temp,
                weatherCode = dto.weather_code?.getOrNull(i) ?: -1,
                isDay = (dto.is_day?.getOrNull(i) ?: 1) == 1,
            )
            if (out.size == HOURLY_KEEP) break
        }
        return out
    }

    private fun hourStart(millis: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /**
     * The daily arrays joined into points, today first, capped at [DAILY_KEEP],
     * each carrying its own day's hourly slice.
     *
     * A day with no max/min is dropped rather than guessed: the outlook cell
     * would otherwise show a fabricated temperature. The hourly points are
     * grouped by local calendar day so tapping a day in the outlook can show
     * that day's hour-by-hour forecast without a second network call.
     */
    private fun dailyPoints(dto: DailyDto?, hourly: HourlyDto?, zone: java.time.ZoneId): List<DailyPoint> {
        if (dto == null) return emptyList()
        val times = dto.time.orEmpty()
        if (times.isEmpty()) return emptyList()
        val byDay = hourlyByDay(hourly, zone)
        val out = ArrayList<DailyPoint>(DAILY_KEEP)
        for (i in times.indices) {
            val millis = times[i]?.times(1000L) ?: continue
            val max = dto.temperature_2m_max?.getOrNull(i) ?: continue
            val min = dto.temperature_2m_min?.getOrNull(i) ?: continue
            val dayKey = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
            out += DailyPoint(
                dateMillis = millis,
                weatherCode = dto.weather_code?.getOrNull(i) ?: -1,
                maxC = max,
                minC = min,
                hours = byDay[dayKey].orEmpty(),
            )
            if (out.size == DAILY_KEEP) break
        }
        return out
    }

    /** The hourly arrays grouped by local calendar day (epoch-day → points, oldest first). */
    private fun hourlyByDay(dto: HourlyDto?, zone: java.time.ZoneId): Map<Long, List<HourPoint>> {
        val h = dto ?: return emptyMap()
        val times = h.time.orEmpty()
        if (times.isEmpty()) return emptyMap()
        val out = HashMap<Long, MutableList<HourPoint>>()
        for (i in times.indices) {
            val seconds = times[i] ?: continue
            val temp = h.temperature_2m?.getOrNull(i) ?: continue
            val millis = seconds * 1000L
            val dayKey = java.time.Instant.ofEpochSecond(seconds).atZone(zone).toLocalDate().toEpochDay()
            out.getOrPut(dayKey) { ArrayList(24) } += HourPoint(
                at = millis,
                temperatureC = temp,
                weatherCode = h.weather_code?.getOrNull(i) ?: -1,
                isDay = (h.is_day?.getOrNull(i) ?: 1) == 1,
            )
        }
        return out
    }

    /**
     * The value of an hourly-only variable (uv_index, visibility) at the running
     * hour. Open-Meteo does not expose these in `current`, so the details block
     * reads the same slot the hourly row starts from; before that hour the array
     * is the past, so the first element at-or-after "now" is the live one.
     */
    private fun currentHourValue(dto: HourlyDto?, selector: (HourlyDto) -> List<Double?>?): Double? {
        val times = dto?.time.orEmpty()
        if (times.isEmpty()) return null
        val from = hourStart(System.currentTimeMillis())
        val values = selector(dto ?: return null) ?: return null
        for (i in times.indices) {
            val millis = times[i]?.times(1000L) ?: continue
            if (millis < from) continue
            return values.getOrNull(i)
        }
        return null
    }

    private fun Double?.roundToIntOrNull(): Int? = this?.let { kotlin.math.round(it).toInt() }

    private fun parse(json: JSONObject): Weather? {
        val temp = json.optDouble("t", Double.NaN)
        if (temp.isNaN()) return null
        val latitude = json.optDouble("lat")
        val longitude = json.optDouble("lon")
        val location = when {
            json.optBoolean("auto") -> WeatherLocation.Automatic
            latitude in -90.0..90.0 && longitude in -180.0..180.0 -> WeatherLocation.Manual(latitude, longitude)
            else -> null
        }
        return Weather(
            temperatureC = temp,
            weatherCode = json.optInt("c", 0),
            isDay = json.optInt("d", 1) == 1,
            highC = if (json.has("hi")) json.optDouble("hi") else null,
            lowC = if (json.has("lo")) json.optDouble("lo") else null,
            sunriseAt = if (json.has("sr")) json.optLong("sr") else null,
            sunsetAt = if (json.has("ss")) json.optLong("ss") else null,
            hourly = parseHourly(json.optJSONArray("hr")),
            cityName = json.optString("n"),
            fetchedAt = json.optLong("at", System.currentTimeMillis()),
            feelsLikeC = if (json.has("fk")) json.optDouble("fk") else null,
            humidityPct = if (json.has("hu")) json.optInt("hu") else null,
            windKmh = if (json.has("ws")) json.optDouble("ws") else null,
            pressureHpa = if (json.has("pr")) json.optDouble("pr") else null,
            uvIndex = if (json.has("uv")) json.optDouble("uv") else null,
            visibilityM = if (json.has("vi")) json.optDouble("vi") else null,
            daily = parseDaily(json.optJSONArray("dy")),
            forecastOffsetSeconds = json.optInt("tz", Int.MIN_VALUE).takeIf { it in -64800..64800 },
            location = location,
            countryCode = json.optString("country").takeIf(String::isNotBlank),
            forecastTimeZoneId = json.optString("zone").takeIf(String::isNotBlank),
        )
    }

    /** The compact rows written by [persist], or empty when the cache predates them. */
    private fun parseHourly(rows: JSONArray?): List<HourPoint> {
        if (rows == null) return emptyList()
        val out = ArrayList<HourPoint>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONArray(i) ?: continue
            if (row.length() < 4) continue
            val temp = row.optDouble(3, Double.NaN)
            if (temp.isNaN()) continue
            out += HourPoint(
                at = row.optLong(0),
                temperatureC = temp,
                weatherCode = row.optInt(1),
                isDay = row.optInt(2) == 1,
            )
        }
        return out
    }

    /** The daily rows written by [persist], or empty when the cache predates them. */
    private fun parseDaily(rows: JSONArray?): List<DailyPoint> {
        if (rows == null) return emptyList()
        val out = ArrayList<DailyPoint>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONArray(i) ?: continue
            if (row.length() < 4) continue
            val max = row.optDouble(2, Double.NaN)
            val min = row.optDouble(3, Double.NaN)
            if (max.isNaN() || min.isNaN()) continue
            out += DailyPoint(
                dateMillis = row.optLong(0),
                weatherCode = row.optInt(1),
                maxC = max,
                minC = min,
                hours = parseHourly(row.optJSONArray(4)),
            )
        }
        return out
    }

    companion object {
        private const val TAG = "WeatherRepository"
        private const val PREFS = "weather_cache"
        private const val KEY_PAYLOAD = "last_payload"

        /** Weather cadence: 30 minutes sits inside spec section 7's 30-60 range. */
        const val DEFAULT_INTERVAL_MS = 30 * 60 * 1000L

        /** Hours of forecast kept per reading; see [hourlyPoints]. */
        const val HOURLY_KEEP = 24

        /** Days of outlook kept per reading; see [dailyPoints]. */
        const val DAILY_KEEP = 11
    }
}
