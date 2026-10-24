package com.htcsense.blackgold.data

import com.htcsense.blackgold.BuildConfig
import com.htcsense.blackgold.util.NetworkModule
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Open-Meteo forecast endpoint. Free tier, no API key, no account.
 *
 * Only one call per refresh carries `current` + `daily` + `hourly`, which
 * keeps the data path cheap: one request per half hour, not one per minute
 * (spec section 7).
 *
 * `forecast_days=2` is for the hourly array. One day ends at local midnight,
 * so an evening widget would have nothing left to show; two days cost 48 tiny
 * numbers and keep the row alive through the night.
 *
 * `timeformat=unixtime` matters for the sun times: they are epoch seconds, so
 * the app can compare them against `System.currentTimeMillis()` without
 * carrying the location's UTC offset to the device. The default ISO-8601 form
 * is a local wall-clock string with no zone, which would only be right if the
 * phone and the city always agreed.
 */
interface WeatherApi {

    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,is_day",
        @Query("daily") daily: String = "temperature_2m_max,temperature_2m_min,sunrise,sunset",
        @Query("hourly") hourly: String = "temperature_2m,weather_code,is_day",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 2,
        @Query("timeformat") timeFormat: String = "unixtime",
    ): ForecastResponse
}

/** Open-Meteo geocoding, used to turn a typed city name into coordinates. */
interface GeocodingApi {

    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 8,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): GeocodingResponse
}

object WeatherApiFactory {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(NetworkModule.client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val forecast: WeatherApi by lazy {
        retrofit(BuildConfig.OPEN_METEO_BASE_URL).create(WeatherApi::class.java)
    }

    val geocoding: GeocodingApi by lazy {
        retrofit(BuildConfig.OPEN_METEO_GEO_BASE_URL).create(GeocodingApi::class.java)
    }
}