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
 * Only one call per refresh carries `current` + `daily` for a single day, which
 * keeps the response tiny and the data path cheap (spec section 7).
 */
interface WeatherApi {

    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,is_day",
        @Query("daily") daily: String = "temperature_2m_max,temperature_2m_min",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 1,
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