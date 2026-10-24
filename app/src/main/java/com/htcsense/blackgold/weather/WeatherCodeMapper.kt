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

    data class Style(val iconRes: Int, val descriptionRes: Int)

    /**
     * `isDay` used to gate only the description, so a clear night rendered the
     * noon sun. Spec section 8 asks for two night icons and exactly two exist,
     * so they cover codes 0..2 - the clear/partly family. Rain, snow and thunder
     * keep their day icon: inventing a night glyph for them is not in the spec
     * and would leave the set inconsistent.
     */
    fun style(code: Int, isDay: Boolean): Style = when (code) {
        0 -> Style(
            if (isDay) R.drawable.ic_clear else R.drawable.ic_clear_night,
            if (isDay) R.string.weather_clear else R.string.weather_clear_night,
        )
        // "Mostly clear" at night reads as a clear sky, which is what its own
        // night string already says.
        1 -> Style(
            if (isDay) R.drawable.ic_partly else R.drawable.ic_clear_night,
            if (isDay) R.string.weather_mostly_clear else R.string.weather_mostly_clear_night,
        )
        2 -> Style(
            if (isDay) R.drawable.ic_partly else R.drawable.ic_partly_night,
            if (isDay) R.string.weather_partly_cloudy else R.string.weather_cloudy_night,
        )
        3 -> Style(R.drawable.ic_overcast, R.string.weather_overcast)

        45, 48 -> Style(R.drawable.ic_fog, R.string.weather_fog)

        51, 53, 55 -> Style(R.drawable.ic_rain, R.string.weather_drizzle)
        56, 57 -> Style(R.drawable.ic_rain, R.string.weather_freezing_drizzle)

        61 -> Style(R.drawable.ic_rain, R.string.weather_light_rain)
        63 -> Style(R.drawable.ic_rain, R.string.weather_rain)
        65 -> Style(R.drawable.ic_heavyrain, R.string.weather_heavy_rain)
        66, 67 -> Style(R.drawable.ic_heavyrain, R.string.weather_freezing_rain)

        71 -> Style(R.drawable.ic_snow, R.string.weather_light_snow)
        73 -> Style(R.drawable.ic_snow, R.string.weather_snow)
        75 -> Style(R.drawable.ic_snow, R.string.weather_heavy_snow)
        77 -> Style(R.drawable.ic_snow, R.string.weather_snow_grains)

        80 -> Style(R.drawable.ic_rain, R.string.weather_light_showers)
        81 -> Style(R.drawable.ic_rain, R.string.weather_showers)
        82 -> Style(R.drawable.ic_heavyrain, R.string.weather_violent_showers)

        85 -> Style(R.drawable.ic_snow, R.string.weather_snow_showers)
        86 -> Style(R.drawable.ic_snow, R.string.weather_heavy_snow_showers)

        95 -> Style(R.drawable.ic_thunder, R.string.weather_thunderstorm)
        96, 99 -> Style(R.drawable.ic_thunder, R.string.weather_thunderstorm_hail)

        else -> Style(R.drawable.ic_partly, R.string.weather_unknown)
    }

    /** Night variants, used when a day icon would look wrong against black. */
    fun nightStyle(code: Int): Style = style(code, isDay = false)

    /** Resolve a [Style] against the given locale-aware [Context]. */
    fun description(context: Context, code: Int, isDay: Boolean): String =
        context.getString(style(code, isDay).descriptionRes)
}