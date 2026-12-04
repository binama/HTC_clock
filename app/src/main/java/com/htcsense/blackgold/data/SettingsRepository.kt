package com.htcsense.blackgold.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.htcsense.blackgold.widget.SearchWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

/**
 * The shipped themes.
 *
 * The first three are the Black & Gold set the widget was frozen with. Platinum
 * Silver and Carbon Dark come from the second reference sheet
 * (etalon/Роскошный погодный UI в трёх темах.png): same composition, neutral
 * metal instead of gold. Their key doubles as the suffix of the digit assets
 * (digit_4_platinum.webp) and as the value exported in the clock profile.
 */
enum class WidgetTheme(val key: String, @androidx.annotation.StringRes val labelRes: Int) {
    CLASSIC("classic", com.htcsense.blackgold.R.string.theme_classic),
    AMOLED("amoled", com.htcsense.blackgold.R.string.theme_amoled),
    LUXURY("luxury", com.htcsense.blackgold.R.string.theme_luxury),
    PLATINUM("platinum", com.htcsense.blackgold.R.string.theme_platinum),
    CARBON("carbon", com.htcsense.blackgold.R.string.theme_carbon);

    companion object {
        fun fromKey(key: String?): WidgetTheme =
            entries.firstOrNull { it.key == key } ?: CARBON
    }
}

enum class WidgetForecast(val key: String, @androidx.annotation.StringRes val labelRes: Int) {
    DAILY("daily", com.htcsense.blackgold.R.string.pref_forecast_daily),
    HOURLY("hourly", com.htcsense.blackgold.R.string.pref_forecast_hourly),
    OFF("off", com.htcsense.blackgold.R.string.pref_forecast_off),
}

/** Everything the renderer needs, resolved in one read. */
data class Settings(
    val use24Hour: Boolean = true,
    val useFahrenheit: Boolean = false,
    val theme: WidgetTheme = WidgetTheme.CARBON,
    /**
     * Day/night styling (clock.md §38). Day by default, like every other V3
     * addition: the reference mockup has no night look, so a fresh install has
     * to draw the composition the mockup pass was judged against. Auto is the
     * "automatic" half of the requirement and Night is the variant itself.
     */
    val dayNight: DayNightMode = DayNightMode.DAY,
    val city: City? = null,
    val useAutoLocation: Boolean = false,
    val showNationalHolidays: Boolean = false,
    val backgroundAlphaPct: Int = 100,
    val goldIntensity: Float = 1.0f,
    val brightness: Float = 1.0f,
    val showDate: Boolean = true,
    val showCity: Boolean = true,
    val showHighLow: Boolean = true,
    val showWeatherDesc: Boolean = true,
    /**
     * Sunrise and sunset row (clock.md §38, V3). Off by default: the reference
     * mockup has no such row, so the composition the mockup pass was judged
     * against has to stay what a fresh install draws.
     */
    val showSunTimes: Boolean = false,
    val widgetForecast: WidgetForecast = WidgetForecast.DAILY,
    /**
     * Battery charge (clock.md §38, V3). Off by default like every other V3
     * row, and separate from the alarm half: the charge is always known, the
     * next alarm usually is not, and one switch for both would hide a working
     * reading behind a missing one.
     */
    val showBattery: Boolean = false,
    /** Next alarm the user set, from the framework's own notion of it. */
    val showNextAlarm: Boolean = false,
    /**
     * Split-flap transition when a digit changes (clock.md §5). Off by default:
     * the same section forbids constant animation, and a transition nobody
     * asked for costs the user a redraw they cannot turn off.
     */
    val flipAnimation: Boolean = false,
    /** Empty string means "follow the system locale". */
    val languageTag: String = "",
    val weatherSource: WeatherSource = WeatherSource.AUTOMATIC,
) {
    val showHourlyForecast: Boolean get() = widgetForecast == WidgetForecast.HOURLY

    /** BCP-47 tags offered in Settings, in menu order. */
    val languageLocale: Locale?
        get() = if (languageTag.isBlank()) null else Locale.forLanguageTag(languageTag)

    /** True when the widget should render in a language other than the system one. */
    val hasExplicitLanguage: Boolean get() = languageTag.isNotBlank()
    /** Background drawable variant; RemoteViews has no setAlpha, so we swap. */
    val backgroundVariant: Int
        get() = when (backgroundAlphaPct) {
            in 0..12 -> 0
            in 13..37 -> 25
            in 38..62 -> 50
            in 63..87 -> 75
            else -> 100
        }

    /**
     * The two sliders multiplied together. They span 0.2 to 2.1, which is far
     * wider than the gold can be pushed as a *colour*: #F2D58A at 2.1 saturates
     * every channel to 255, so the temperature turns white instead of brighter,
     * and at 0.2 it lands on (48,42,27), invisible on the card. The colour scale
     * therefore stops at both ends and the headroom beyond them is spent on the
     * digit assets and on view alpha instead.
     *
     * Lives here rather than in the renderer because the preview has to apply the
     * identical scale, and as two separate copies it was free to drift.
     */
    val goldFactor: Float
        get() = (goldIntensity * brightness).coerceIn(GOLD_FACTOR_MIN, GOLD_FACTOR_MAX)

    /** True above the colour ceiling: hotter baked metal instead of a brighter tint. */
    val useBrightDigits: Boolean
        get() = goldIntensity * brightness > GOLD_FACTOR_MAX

    /**
     * Below the colour ceiling the digits cannot dim any further as a colour, so
     * they dim as a view instead: View.setAlpha is a @RemotableViewMethod, which
     * makes this free, while brightening would need pixels we had to bake.
     */
    val digitAlpha: Float
        get() = if (goldIntensity * brightness < GOLD_FACTOR_MIN) DIGIT_DIM_ALPHA else 1f

    fun temperature(celsius: Double): Int {
        val v = if (useFahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
        return kotlin.math.round(v).toInt()
    }

    companion object {
        const val GOLD_FACTOR_MIN = 0.55f
        const val GOLD_FACTOR_MAX = 1.3f
        private const val DIGIT_DIM_ALPHA = 0.72f
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val TIME_24H = booleanPreferencesKey("time_24h")
        val FAHRENHEIT = booleanPreferencesKey("fahrenheit")
        val THEME = stringPreferencesKey("theme")
        val DAY_NIGHT = stringPreferencesKey("day_night")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_COUNTRY = stringPreferencesKey("city_country")
        val CITY_COUNTRY_CODE = stringPreferencesKey("city_country_code")
        val CITY_TIME_ZONE = stringPreferencesKey("city_time_zone")
        val CITY_ADMIN = stringPreferencesKey("city_admin")
        val CITY_LAT = stringPreferencesKey("city_lat")
        val CITY_LON = stringPreferencesKey("city_lon")
        val AUTO_LOCATION = booleanPreferencesKey("auto_location")
        val SHOW_NATIONAL_HOLIDAYS = booleanPreferencesKey("show_national_holidays")
        val BG_ALPHA = intPreferencesKey("bg_alpha")
        val GOLD_INTENSITY = floatPreferencesKey("gold_intensity")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val SHOW_CITY = booleanPreferencesKey("show_city")
        val SHOW_HIGH_LOW = booleanPreferencesKey("show_high_low")
        val SHOW_DESC = booleanPreferencesKey("show_desc")
        val SHOW_SUN = booleanPreferencesKey("show_sun")
        val SHOW_HOURLY = booleanPreferencesKey("show_hourly")
        val WIDGET_FORECAST = stringPreferencesKey("widget_forecast")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")
        val SHOW_ALARM = booleanPreferencesKey("show_alarm")
        val FLIP_ANIM = booleanPreferencesKey("flip_anim")
        val LANGUAGE = stringPreferencesKey("language_tag")
        val WEATHER_SOURCE = stringPreferencesKey("weather_source")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val lat = p[Keys.CITY_LAT]?.toDoubleOrNull()
        val lon = p[Keys.CITY_LON]?.toDoubleOrNull()
        val name = p[Keys.CITY_NAME]
        Settings(
            weatherSource = WeatherSource.fromModel(p[Keys.WEATHER_SOURCE]),
            use24Hour = p[Keys.TIME_24H] ?: true,
            useFahrenheit = p[Keys.FAHRENHEIT] ?: false,
            theme = WidgetTheme.fromKey(p[Keys.THEME]),
            dayNight = DayNightMode.fromKey(p[Keys.DAY_NIGHT]),
            city = if (name != null && lat != null && lon != null) {
                City(
                    name = name,
                    country = p[Keys.CITY_COUNTRY].orEmpty(),
                    admin = p[Keys.CITY_ADMIN].orEmpty(),
                    latitude = lat,
                    longitude = lon,
                    countryCode = p[Keys.CITY_COUNTRY_CODE],
                    timeZoneId = p[Keys.CITY_TIME_ZONE],
                )
            } else {
                null
            },
            useAutoLocation = p[Keys.AUTO_LOCATION] ?: false,
            showNationalHolidays = p[Keys.SHOW_NATIONAL_HOLIDAYS] ?: false,
            backgroundAlphaPct = p[Keys.BG_ALPHA] ?: 100,
            goldIntensity = p[Keys.GOLD_INTENSITY] ?: 1.0f,
            brightness = p[Keys.BRIGHTNESS] ?: 1.0f,
            showDate = p[Keys.SHOW_DATE] ?: true,
            showCity = p[Keys.SHOW_CITY] ?: true,
            showHighLow = p[Keys.SHOW_HIGH_LOW] ?: true,
            showWeatherDesc = p[Keys.SHOW_DESC] ?: true,
            showSunTimes = p[Keys.SHOW_SUN] ?: false,
            widgetForecast = WidgetForecast.entries.firstOrNull { it.key == p[Keys.WIDGET_FORECAST] }
                ?: if (p[Keys.SHOW_HOURLY] == true) WidgetForecast.HOURLY else WidgetForecast.DAILY,
            showBattery = p[Keys.SHOW_BATTERY] ?: false,
            showNextAlarm = p[Keys.SHOW_ALARM] ?: false,
            flipAnimation = p[Keys.FLIP_ANIM] ?: false,
            languageTag = p[Keys.LANGUAGE].orEmpty(),
        )
    }

    suspend fun set24Hour(value: Boolean) = put { it[Keys.TIME_24H] = value }
    suspend fun setWeatherSource(source: WeatherSource) = put { it[Keys.WEATHER_SOURCE] = source.model }
    suspend fun setFahrenheit(value: Boolean) = put { it[Keys.FAHRENHEIT] = value }
    suspend fun setTheme(theme: WidgetTheme) {
        put { it[Keys.THEME] = theme.key }
        SearchWidgetProvider.refresh(context)
    }

    suspend fun setDayNight(mode: DayNightMode) {
        put { it[Keys.DAY_NIGHT] = mode.key }
        SearchWidgetProvider.refresh(context)
    }

    suspend fun setAutoLocation(value: Boolean) = put { it[Keys.AUTO_LOCATION] = value }
    suspend fun setBackgroundAlpha(pct: Int) = put { it[Keys.BG_ALPHA] = pct.coerceIn(0, 100) }
    suspend fun setGoldIntensity(v: Float) = put { it[Keys.GOLD_INTENSITY] = v.coerceIn(0.5f, 1.5f) }
    suspend fun setBrightness(v: Float) = put { it[Keys.BRIGHTNESS] = v.coerceIn(0.4f, 1.4f) }
    suspend fun setShowDate(v: Boolean) = put { it[Keys.SHOW_DATE] = v }
    suspend fun setShowCity(v: Boolean) = put { it[Keys.SHOW_CITY] = v }
    suspend fun setShowNationalHolidays(show: Boolean) = put { it[Keys.SHOW_NATIONAL_HOLIDAYS] = show }
    suspend fun setShowHighLow(v: Boolean) = put { it[Keys.SHOW_HIGH_LOW] = v }
    suspend fun setShowWeatherDesc(v: Boolean) = put { it[Keys.SHOW_DESC] = v }
    suspend fun setShowSunTimes(v: Boolean) = put { it[Keys.SHOW_SUN] = v }
    suspend fun setWidgetForecast(mode: WidgetForecast) = put { it[Keys.WIDGET_FORECAST] = mode.key }
    suspend fun setShowBattery(v: Boolean) = put { it[Keys.SHOW_BATTERY] = v }
    suspend fun setShowNextAlarm(v: Boolean) = put { it[Keys.SHOW_ALARM] = v }
    suspend fun setFlipAnimation(v: Boolean) = put { it[Keys.FLIP_ANIM] = v }

    /** Pass an empty tag to follow the system locale again. */
    suspend fun setLanguage(tag: String) = put { it[Keys.LANGUAGE] = tag }

    suspend fun setCity(city: City) = put {
        it[Keys.CITY_NAME] = city.name
        it[Keys.CITY_COUNTRY] = city.country
        val code = city.countryCode
        if (code == null) it.remove(Keys.CITY_COUNTRY_CODE) else it[Keys.CITY_COUNTRY_CODE] = code
        val timeZone = city.timeZoneId
        if (timeZone == null) it.remove(Keys.CITY_TIME_ZONE) else it[Keys.CITY_TIME_ZONE] = timeZone
        it[Keys.CITY_ADMIN] = city.admin
        it[Keys.CITY_LAT] = city.latitude.toString()
        it[Keys.CITY_LON] = city.longitude.toString()
    }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
