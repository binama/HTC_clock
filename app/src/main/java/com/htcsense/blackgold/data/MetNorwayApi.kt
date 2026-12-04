package com.htcsense.blackgold.data

import com.htcsense.blackgold.BuildConfig
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

internal interface MetNorwayApi {
    @Headers("User-Agent: HTCClock/${BuildConfig.VERSION_NAME} (+https://github.com/binama/HTC_clock)")
    @GET("weatherapi/locationforecast/2.0/compact")
    suspend fun forecast(@Query("lat") latitude: String, @Query("lon") longitude: String): MetForecast
}

@Serializable
internal data class MetForecast(private val properties: MetProperties) {
    fun reading(zone: ZoneId, now: Instant): Weather? {
        val samples = properties.timeseries.mapNotNull { it.sample() }.sortedBy { it.hour.at }
        val today = now.atZone(zone).toLocalDate()
        val current = samples.lastOrNull { it.hour.at <= now.toEpochMilli() } ?: samples.firstOrNull() ?: return null
        val hours = samples.filter { it.hour.at >= current.hour.at }.take(WeatherRepository.HOURLY_KEEP)
        val days = samples.groupBy { Instant.ofEpochMilli(it.hour.at).atZone(zone).toLocalDate() }
            .filterKeys { !it.isBefore(today) }
            .entries.take(WeatherRepository.DAILY_KEEP)
            .map { (date, samplesOnDay) ->
                val noon = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
                val closest = samplesOnDay.filter { it.hour.weatherCode >= 0 }.minByOrNull { abs(it.hour.at - noon) }
                DailyPoint(
                    dateMillis = date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    weatherCode = closest?.hour?.weatherCode ?: -1,
                    maxC = samplesOnDay.maxOf { it.hour.temperatureC },
                    minC = samplesOnDay.minOf { it.hour.temperatureC },
                    hours = samplesOnDay.map { it.hour },
                )
            }
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dailyToday = days.firstOrNull { it.dateMillis == todayStart }
        return Weather(
            temperatureC = current.hour.temperatureC,
            weatherCode = current.hour.weatherCode,
            isDay = current.hour.isDay,
            highC = dailyToday?.maxC,
            lowC = dailyToday?.minC,
            cityName = "",
            fetchedAt = now.toEpochMilli(),
            hourly = hours.map { it.hour },
            humidityPct = current.details.humidity?.roundToInt(),
            windKmh = current.details.windSpeed?.times(3.6),
            pressureHpa = current.details.pressure,
            daily = days,
            forecastTimeZoneId = zone.id,
        )
    }
}

@Serializable
internal data class MetProperties(val timeseries: List<MetTimePoint> = emptyList())

@Serializable
internal data class MetTimePoint(private val time: String, private val data: MetPointData) {
    fun sample(): MetSample? {
        val at = try {
            Instant.parse(time).toEpochMilli()
        } catch (_: DateTimeParseException) {
            return null
        }
        val details = data.instant.details
        val temperature = details.temperature ?: return null
        val symbol = data.nextHour?.summary?.symbol ?: data.nextSixHours?.summary?.symbol
            ?: data.nextTwelveHours?.summary?.symbol
        return MetSample(
            HourPoint(at, temperature, metWeatherCode(symbol), symbol?.endsWith("_night") != true),
            details,
        )
    }
}

internal data class MetSample(val hour: HourPoint, val details: MetDetails)

@Serializable
internal data class MetPointData(
    val instant: MetInstant,
    @SerialName("next_1_hours") val nextHour: MetPeriod? = null,
    @SerialName("next_6_hours") val nextSixHours: MetPeriod? = null,
    @SerialName("next_12_hours") val nextTwelveHours: MetPeriod? = null,
)

@Serializable
internal data class MetInstant(val details: MetDetails)

@Serializable
internal data class MetDetails(
    @SerialName("air_temperature") val temperature: Double? = null,
    @SerialName("relative_humidity") val humidity: Double? = null,
    @SerialName("wind_speed") val windSpeed: Double? = null,
    @SerialName("air_pressure_at_sea_level") val pressure: Double? = null,
)

@Serializable
internal data class MetPeriod(val summary: MetSummary? = null)

@Serializable
internal data class MetSummary(@SerialName("symbol_code") val symbol: String? = null)

private fun metWeatherCode(symbol: String?): Int {
    val code = symbol?.substringBefore('_') ?: return -1
    return when {
        code.endsWith("andthunder") -> 95
        code.contains("sleet") -> 68
        code.startsWith("heavysnowshowers") -> 86
        code.contains("snowshowers") -> 85
        code == "heavysnow" -> 75
        code == "lightsnow" -> 71
        code == "snow" -> 73
        code.startsWith("heavyrainshowers") -> 82
        code.startsWith("lightrainshowers") -> 80
        code.contains("rainshowers") -> 81
        code == "heavyrain" -> 65
        code == "lightrain" -> 61
        code == "rain" -> 63
        code == "fog" -> 45
        code == "cloudy" -> 3
        code == "partlycloudy" -> 2
        code == "fair" -> 1
        code == "clearsky" -> 0
        else -> -1
    }
}
