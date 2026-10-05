package com.htcsense.blackgold.weather

import com.htcsense.blackgold.R

/**
 * Maps WMO weather codes (what Open-Meteo returns) onto our own icon set and a
 * short English label. Emoji are deliberately not used anywhere in the UI
 * (spec section 8).
 */
object WeatherCodeMapper {

    data class Style(val iconRes: Int, val description: String)

    fun style(code: Int, isDay: Boolean): Style = when (code) {
        0 -> Style(R.drawable.ic_clear, if (isDay) "Clear" else "Clear night")
        1 -> Style(R.drawable.ic_partly, if (isDay) "Mostly clear" else "Mostly clear night")
        2 -> Style(R.drawable.ic_partly, if (isDay) "Partly cloudy" else "Cloudy night")
        3 -> Style(R.drawable.ic_overcast, "Overcast")

        45, 48 -> Style(R.drawable.ic_fog, "Fog")

        51, 53, 55 -> Style(R.drawable.ic_rain, "Drizzle")
        56, 57 -> Style(R.drawable.ic_rain, "Freezing drizzle")

        61 -> Style(R.drawable.ic_rain, "Light rain")
        63 -> Style(R.drawable.ic_rain, "Rain")
        65 -> Style(R.drawable.ic_heavyrain, "Heavy rain")
        66, 67 -> Style(R.drawable.ic_heavyrain, "Freezing rain")

        71 -> Style(R.drawable.ic_snow, "Light snow")
        73 -> Style(R.drawable.ic_snow, "Snow")
        75 -> Style(R.drawable.ic_snow, "Heavy snow")
        77 -> Style(R.drawable.ic_snow, "Snow grains")

        80 -> Style(R.drawable.ic_rain, "Light showers")
        81 -> Style(R.drawable.ic_rain, "Showers")
        82 -> Style(R.drawable.ic_heavyrain, "Violent showers")

        85 -> Style(R.drawable.ic_snow, "Snow showers")
        86 -> Style(R.drawable.ic_snow, "Heavy snow showers")

        95 -> Style(R.drawable.ic_thunder, "Thunderstorm")
        96, 99 -> Style(R.drawable.ic_thunder, "Thunderstorm, hail")

        else -> Style(R.drawable.ic_partly, "Unknown")
    }

    /** Night variants, used when a day icon would look wrong against black. */
    fun nightStyle(code: Int): Style = style(code, isDay = false)
}