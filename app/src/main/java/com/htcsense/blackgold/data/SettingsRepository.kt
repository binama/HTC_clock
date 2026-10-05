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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

/** The three shipped themes (spec section 10). */
enum class WidgetTheme(val key: String, @androidx.annotation.StringRes val labelRes: Int) {
    CLASSIC("classic", com.htcsense.blackgold.R.string.theme_classic),
    AMOLED("amoled", com.htcsense.blackgold.R.string.theme_amoled),
    LUXURY("luxury", com.htcsense.blackgold.R.string.theme_luxury);

    companion object {
        fun fromKey(key: String?): WidgetTheme =
            entries.firstOrNull { it.key == key } ?: LUXURY
    }
}

/** Everything the renderer needs, resolved in one read. */
data class Settings(
    val use24Hour: Boolean = true,
    val useFahrenheit: Boolean = false,
    val theme: WidgetTheme = WidgetTheme.LUXURY,
    val city: City? = null,
    val useAutoLocation: Boolean = false,
    val backgroundAlphaPct: Int = 100,
    val goldIntensity: Float = 1.0f,
    val brightness: Float = 1.0f,
    val showDate: Boolean = true,
    val showCity: Boolean = true,
    val showHighLow: Boolean = true,
    val showWeatherDesc: Boolean = true,
    /** Empty string means "follow the system locale". */
    val languageTag: String = "",
) {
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

    fun temperature(celsius: Double): Int {
        val v = if (useFahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
        return kotlin.math.round(v).toInt()
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val TIME_24H = booleanPreferencesKey("time_24h")
        val FAHRENHEIT = booleanPreferencesKey("fahrenheit")
        val THEME = stringPreferencesKey("theme")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_COUNTRY = stringPreferencesKey("city_country")
        val CITY_ADMIN = stringPreferencesKey("city_admin")
        val CITY_LAT = stringPreferencesKey("city_lat")
        val CITY_LON = stringPreferencesKey("city_lon")
        val AUTO_LOCATION = booleanPreferencesKey("auto_location")
        val BG_ALPHA = intPreferencesKey("bg_alpha")
        val GOLD_INTENSITY = floatPreferencesKey("gold_intensity")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val SHOW_CITY = booleanPreferencesKey("show_city")
        val SHOW_HIGH_LOW = booleanPreferencesKey("show_high_low")
        val SHOW_DESC = booleanPreferencesKey("show_desc")
        val LANGUAGE = stringPreferencesKey("language_tag")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val lat = p[Keys.CITY_LAT]?.toDoubleOrNull()
        val lon = p[Keys.CITY_LON]?.toDoubleOrNull()
        val name = p[Keys.CITY_NAME]
        Settings(
            use24Hour = p[Keys.TIME_24H] ?: true,
            useFahrenheit = p[Keys.FAHRENHEIT] ?: false,
            theme = WidgetTheme.fromKey(p[Keys.THEME]),
            city = if (name != null && lat != null && lon != null) {
                City(name, p[Keys.CITY_COUNTRY].orEmpty(), p[Keys.CITY_ADMIN].orEmpty(), lat, lon)
            } else {
                null
            },
            useAutoLocation = p[Keys.AUTO_LOCATION] ?: false,
            backgroundAlphaPct = p[Keys.BG_ALPHA] ?: 100,
            goldIntensity = p[Keys.GOLD_INTENSITY] ?: 1.0f,
            brightness = p[Keys.BRIGHTNESS] ?: 1.0f,
            showDate = p[Keys.SHOW_DATE] ?: true,
            showCity = p[Keys.SHOW_CITY] ?: true,
            showHighLow = p[Keys.SHOW_HIGH_LOW] ?: true,
            showWeatherDesc = p[Keys.SHOW_DESC] ?: true,
            languageTag = p[Keys.LANGUAGE].orEmpty(),
        )
    }

    suspend fun set24Hour(value: Boolean) = put { it[Keys.TIME_24H] = value }
    suspend fun setFahrenheit(value: Boolean) = put { it[Keys.FAHRENHEIT] = value }
    suspend fun setTheme(theme: WidgetTheme) = put { it[Keys.THEME] = theme.key }
    suspend fun setAutoLocation(value: Boolean) = put { it[Keys.AUTO_LOCATION] = value }
    suspend fun setBackgroundAlpha(pct: Int) = put { it[Keys.BG_ALPHA] = pct.coerceIn(0, 100) }
    suspend fun setGoldIntensity(v: Float) = put { it[Keys.GOLD_INTENSITY] = v.coerceIn(0.5f, 1.5f) }
    suspend fun setBrightness(v: Float) = put { it[Keys.BRIGHTNESS] = v.coerceIn(0.4f, 1.4f) }
    suspend fun setShowDate(v: Boolean) = put { it[Keys.SHOW_DATE] = v }
    suspend fun setShowCity(v: Boolean) = put { it[Keys.SHOW_CITY] = v }
    suspend fun setShowHighLow(v: Boolean) = put { it[Keys.SHOW_HIGH_LOW] = v }
    suspend fun setShowWeatherDesc(v: Boolean) = put { it[Keys.SHOW_DESC] = v }

    /** Pass an empty tag to follow the system locale again. */
    suspend fun setLanguage(tag: String) = put { it[Keys.LANGUAGE] = tag }

    suspend fun setCity(city: City) = put {
        it[Keys.CITY_NAME] = city.name
        it[Keys.CITY_COUNTRY] = city.country
        it[Keys.CITY_ADMIN] = city.admin
        it[Keys.CITY_LAT] = city.latitude.toString()
        it[Keys.CITY_LON] = city.longitude.toString()
    }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}