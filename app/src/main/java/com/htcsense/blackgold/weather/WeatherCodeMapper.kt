package com.htcsense.blackgold.weather

import android.content.Context
import com.htcsense.blackgold.R

/**
 * Maps WMO weather codes (what Open-Meteo returns) onto our own icon set and a
 * short description.
 *
 * The description is a string resource id, never a literal: the widget is
 * localised, so "Partly cloudy" has to resolve to "Переменная облачность" on a
 * Russian device. Emoji are deliberately not used anywhere in the UI (spec
 * section 8).
 */
object WeatherCodeMapper {

    data class Style(val artwork: WeatherArtwork, val descriptionRes: Int)

    /** Clear and partly cloudy weather use separate day and night artwork. */
    fun style(code: Int, isDay: Boolean): Style = when (code) {
        0 -> Style(
            if (isDay) WeatherArtwork.CLEAR_DAY else WeatherArtwork.CLEAR_NIGHT,
            if (isDay) R.string.weather_clear else R.string.weather_clear_night,
        )
        // "Mostly clear" at night reads as a clear sky, which is what its own
        // night string already says.
        1 -> Style(
            if (isDay) WeatherArtwork.PARTLY_CLOUDY_DAY else WeatherArtwork.CLEAR_NIGHT,
            if (isDay) R.string.weather_mostly_clear else R.string.weather_mostly_clear_night,
        )
        2 -> Style(
            if (isDay) WeatherArtwork.PARTLY_CLOUDY_DAY else WeatherArtwork.PARTLY_CLOUDY_NIGHT,
            if (isDay) R.string.weather_partly_cloudy else R.string.weather_cloudy_night,
        )
        3 -> Style(WeatherArtwork.OVERCAST, R.string.weather_overcast)

        45, 48 -> Style(WeatherArtwork.FOG, R.string.weather_fog)

        51, 53, 55 -> Style(WeatherArtwork.RAIN, R.string.weather_drizzle)
        56, 57 -> Style(WeatherArtwork.SLEET, R.string.weather_freezing_drizzle)

        61 -> Style(WeatherArtwork.RAIN, R.string.weather_light_rain)
        63 -> Style(WeatherArtwork.RAIN, R.string.weather_rain)
        65 -> Style(WeatherArtwork.HEAVY_RAIN, R.string.weather_heavy_rain)
        66, 67 -> Style(WeatherArtwork.SLEET, R.string.weather_freezing_rain)
        68 -> Style(WeatherArtwork.SLEET, R.string.weather_sleet)

        71 -> Style(WeatherArtwork.SNOW, R.string.weather_light_snow)
        73 -> Style(WeatherArtwork.SNOW, R.string.weather_snow)
        75 -> Style(WeatherArtwork.SNOW, R.string.weather_heavy_snow)
        77 -> Style(WeatherArtwork.SNOW, R.string.weather_snow_grains)

        80 -> Style(WeatherArtwork.RAIN, R.string.weather_light_showers)
        81 -> Style(WeatherArtwork.RAIN, R.string.weather_showers)
        82 -> Style(WeatherArtwork.HEAVY_RAIN, R.string.weather_violent_showers)

        85 -> Style(WeatherArtwork.SNOW, R.string.weather_snow_showers)
        86 -> Style(WeatherArtwork.SNOW, R.string.weather_heavy_snow_showers)

        95 -> Style(WeatherArtwork.THUNDERSTORM, R.string.weather_thunderstorm)
        96, 99 -> Style(WeatherArtwork.THUNDERSTORM, R.string.weather_thunderstorm_hail)

        else -> Style(WeatherArtwork.CLOUDY, R.string.weather_unknown)
    }

    /** Night variants, used when a day icon would look wrong against black. */
    fun nightStyle(code: Int): Style = style(code, isDay = false)

    /** Resolve a [Style] against the given locale-aware [Context]. */
    fun description(context: Context, code: Int, isDay: Boolean): String =
        context.getString(style(code, isDay).descriptionRes)
}
