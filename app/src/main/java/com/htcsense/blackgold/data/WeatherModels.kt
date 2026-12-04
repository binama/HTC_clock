package com.htcsense.blackgold.data

import androidx.annotation.StringRes
import com.htcsense.blackgold.R
import java.time.DateTimeException
import java.time.ZoneId

enum class WeatherSource(val model: String, @StringRes val labelRes: Int) {
    AUTOMATIC("best_match", R.string.pref_provider_open_meteo),
    ECMWF("ecmwf_ifs025", R.string.pref_provider_ecmwf),
    NOAA("gfs_seamless", R.string.pref_provider_noaa),
    MET_NORWAY("met_norway", R.string.pref_provider_met_norway);

    companion object {
        fun fromModel(model: String?): WeatherSource = entries.firstOrNull { it.model == model } ?: AUTOMATIC
    }
}

/** A resolved place we can request weather for. */
data class City(
    val name: String,
    val country: String = "",
    val admin: String = "",
    val latitude: Double,
    val longitude: Double,
    val countryCode: String? = null,
    val timeZoneId: String? = null,
) {
    val displayName: String
        get() = listOf(name, admin.takeIf { it.isNotBlank() }, country.takeIf { it.isNotBlank() })
            .filterNotNull()
            .joinToString(", ")

    /** Short form for the widget, where horizontal space is tight. */
    val shortName: String get() = name.uppercase()
}

/** The weather currently shown by the widget. */
data class Weather(
    val temperatureC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val highC: Double?,
    val lowC: Double?,
    val cityName: String,
    /** Epoch millis of the moment this reading was produced. */
    val fetchedAt: Long,
    /** Epoch millis of today's sunrise at the city, null when the feed had none. */
    val sunriseAt: Long? = null,
    /** Epoch millis of today's sunset at the city, null when the feed had none. */
    val sunsetAt: Long? = null,
    /**
     * The short forecast, oldest first (clock.md §38). Empty until a reading
     * carries it, including every reading cached before that field existed.
     */
    val hourly: List<HourPoint> = emptyList(),
    /**
     * The detail block behind the weather tap (reference sheet §3 "DETAILS").
     * All nullable: a reading cached before these fields existed, or a feed
     * that omits one, shows a dash rather than a fabricated zero.
     */
    val feelsLikeC: Double? = null,
    val humidityPct: Int? = null,
    val windKmh: Double? = null,
    val pressureHpa: Double? = null,
    /** UV index and visibility are hourly-only on Open-Meteo, read at "now". */
    val uvIndex: Double? = null,
    val visibilityM: Double? = null,
    /**
     * The 10-day outlook behind the details screen (reference §2), oldest first,
     * today included. Empty until a reading carries it.
     */
    val daily: List<DailyPoint> = emptyList(),
    val forecastOffsetSeconds: Int? = null,
    val location: WeatherLocation? = null,
    val countryCode: String? = null,
    val forecastTimeZoneId: String? = null,
) {
    fun matchesLocation(settings: Settings): Boolean = when (val place = location) {
        WeatherLocation.Automatic -> settings.useAutoLocation
        is WeatherLocation.Manual -> settings.city?.let { city ->
            place.latitude == city.latitude && place.longitude == city.longitude
        } ?: false
        null -> false
    }

    val forecastZone: ZoneId
        get() = forecastTimeZoneId.toForecastZone()
            ?: forecastOffsetSeconds?.let { java.time.ZoneOffset.ofTotalSeconds(it) }
            ?: ZoneId.systemDefault()

    fun forecastDate(at: Long): java.time.LocalDate =
        java.time.Instant.ofEpochMilli(at).atZone(forecastZone).toLocalDate()

    val isStale: Boolean
        get() = System.currentTimeMillis() - fetchedAt > STALE_AFTER_MS

    companion object {
        const val STALE_AFTER_MS = 3 * 60 * 60 * 1000L
    }
}

internal fun String?.toForecastZone(): ZoneId? = try {
    this?.let(ZoneId::of)
} catch (_: DateTimeException) {
    null
}

sealed interface WeatherLocation {
    data object Automatic : WeatherLocation
    data class Manual(val latitude: Double, val longitude: Double) : WeatherLocation
}

/** One hour of the short forecast, already resolved to a displayable point. */
data class HourPoint(
    /** Epoch millis of the start of the hour, so the row can be cut at "now". */
    val at: Long,
    val temperatureC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
)

/** One day of the 10-day outlook, already resolved to a displayable point. */
data class DailyPoint(
    /** Epoch millis of the day's local midnight, so the cell can print a weekday. */
    val dateMillis: Long,
    val weatherCode: Int,
    val maxC: Double,
    val minC: Double,
    /** That day's hourly forecast (up to 24 points), for the tap-through detail. */
    val hours: List<HourPoint> = emptyList(),
)

// --------------------------- Open-Meteo wire models ---------------------------

@kotlinx.serialization.Serializable
data class ForecastResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String? = null,
    val utc_offset_seconds: Int? = null,
    val current: CurrentDto? = null,
    val daily: DailyDto? = null,
    val hourly: HourlyDto? = null,
)

@kotlinx.serialization.Serializable
data class CurrentDto(
    val temperature_2m: Double? = null,
    val weather_code: Int? = null,
    val is_day: Int? = null,
    val apparent_temperature: Double? = null,
    val relative_humidity_2m: Double? = null,
    val wind_speed_10m: Double? = null,
    val pressure_msl: Double? = null,
)

@kotlinx.serialization.Serializable
data class DailyDto(
    /**
     * Epoch seconds of each day's start. Returned without asking for it (listing
     * `time` in the daily query is an error on Open-Meteo), which is what makes
     * the daily arrays joinable by index and lets a cell print a weekday.
     */
    val time: List<Long?>? = null,
    val temperature_2m_max: List<Double?>? = null,
    val temperature_2m_min: List<Double?>? = null,
    val weather_code: List<Int?>? = null,
    /** Epoch seconds, asked for as `unixtime` (see [WeatherApi.forecast]). */
    val sunrise: List<Long?>? = null,
    /** Epoch seconds, asked for as `unixtime` (see [WeatherApi.forecast]). */
    val sunset: List<Long?>? = null,
)

@kotlinx.serialization.Serializable
data class HourlyDto(
    /**
     * Epoch seconds of each hour's start. Comes back without asking for it,
     * which is what makes the arrays joinable by index.
     */
    val time: List<Long?>? = null,
    val temperature_2m: List<Double?>? = null,
    val weather_code: List<Int?>? = null,
    val is_day: List<Int?>? = null,
    /** Hourly-only on Open-Meteo; the repository reads the current hour from these. */
    val uv_index: List<Double?>? = null,
    val visibility: List<Double?>? = null,
)

@kotlinx.serialization.Serializable
data class GeocodingResponse(
    val results: List<GeocodingResultDto>? = null,
)

@kotlinx.serialization.Serializable
data class GeocodingResultDto(
    val name: String = "",
    val country: String? = null,
    val country_code: String? = null,
    val timezone: String? = null,
    val admin1: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)
