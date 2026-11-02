package com.htcsense.blackgold.ui

import androidx.annotation.DrawableRes
import com.htcsense.blackgold.R
import com.htcsense.blackgold.weather.WeatherCodeMapper

/**
 * Hero-sized weather art, for the app's own screens only.
 *
 * The widget keeps drawing `ic_*` at 256 px, which is the right size for the
 * strip inside it. The Home hero asks for ~104 dp — about 312 device px on this
 * phone — so reusing the widget asset there meant upscaling, and the volume
 * shading went soft. `weather_hero_*` is the same artwork rendered at 512 px
 * (see `tools/gen_weather_hero_icons.py`), so the hero now downscales.
 *
 * The mapping is keyed off the widget drawable rather than the WMO code, so
 * `WeatherCodeMapper` stays the single place that decides which condition shows
 * which art. A code with no hero twin falls back to the widget asset instead of
 * rendering nothing.
 */
object WeatherHero {

    @DrawableRes
    fun iconRes(code: Int, isDay: Boolean): Int =
        HERO[WeatherCodeMapper.style(code, isDay).iconRes]
            ?: WeatherCodeMapper.style(code, isDay).iconRes

    @DrawableRes
    private val HERO: Map<Int, Int> = mapOf(
        R.drawable.ic_clear to R.drawable.weather_hero_clear,
        R.drawable.ic_partly to R.drawable.weather_hero_partly,
        R.drawable.ic_overcast to R.drawable.weather_hero_overcast,
        R.drawable.ic_rain to R.drawable.weather_hero_rain,
        R.drawable.ic_heavyrain to R.drawable.weather_hero_heavyrain,
        R.drawable.ic_snow to R.drawable.weather_hero_snow,
        R.drawable.ic_thunder to R.drawable.weather_hero_thunder,
        R.drawable.ic_fog to R.drawable.weather_hero_fog,
        R.drawable.ic_clear_night to R.drawable.weather_hero_clear_night,
        R.drawable.ic_partly_night to R.drawable.weather_hero_partly_night,
    )
}
