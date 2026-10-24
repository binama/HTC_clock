package com.htcsense.blackgold.data

/** A resolved place we can request weather for. */
data class City(
    val name: String,
    val country: String = "",
    val admin: String = "",
    val latitude: Double,
    val longitude: Double,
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
) {
    val isStale: Boolean
        get() = System.currentTimeMillis() - fetchedAt > STALE_AFTER_MS

    companion object {
        const val STALE_AFTER_MS = 3 * 60 * 60 * 1000L
    }
}

// --------------------------- Open-Meteo wire models ---------------------------

@kotlinx.serialization.Serializable
data class ForecastResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String? = null,
    val current: CurrentDto? = null,
    val daily: DailyDto? = null,
)

@kotlinx.serialization.Serializable
data class CurrentDto(
    val temperature_2m: Double? = null,
    val weather_code: Int? = null,
    val is_day: Int? = null,
)

@kotlinx.serialization.Serializable
data class DailyDto(
    val temperature_2m_max: List<Double?>? = null,
    val temperature_2m_min: List<Double?>? = null,
    /** Epoch seconds, asked for as `unixtime` (see [WeatherApi.forecast]). */
    val sunrise: List<Long?>? = null,
    /** Epoch seconds, asked for as `unixtime` (see [WeatherApi.forecast]). */
    val sunset: List<Long?>? = null,
)

@kotlinx.serialization.Serializable
data class GeocodingResponse(
    val results: List<GeocodingResultDto>? = null,
)

@kotlinx.serialization.Serializable
data class GeocodingResultDto(
    val name: String = "",
    val country: String? = null,
    val admin1: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)