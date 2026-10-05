package com.htcsense.blackgold.theme.ui

import android.content.Context
import android.content.res.Configuration
import com.htcsense.blackgold.theme.data.SelectionStore
import java.util.Locale

/**
 * Per-app language, RU and EN, with "follow the phone" as the default.
 *
 * The locale is applied in `attachBaseContext`, before the first composition,
 * because a locale applied later leaves `stringResource` reading the old
 * configuration for the whole first frame. This is the classic pre-Android-13
 * per-app language path and it still works on Android 13+, where the framework
 * locale APIs are unavailable to a plain `ComponentActivity`.
 *
 * The app deliberately does not use `AppCompatDelegate.setApplicationLocales`:
 * that API needs an `AppCompatActivity` with an AppCompat theme, and switching
 * the manifest theme for it would re-skin the frozen visual language for no
 * user-visible gain.
 */
object LocaleSupport {

    const val SYSTEM = "system"
    const val RUSSIAN = "ru"
    const val ENGLISH = "en"

    val options: List<String> = listOf(SYSTEM, RUSSIAN, ENGLISH)

    /**
     * Wraps [base] so that resources resolve in the stored language.
     *
     * @param languageTag one of [options]; anything else means "follow the
     * phone", which is why the caller can pass a stored value straight through.
     */
    fun wrap(base: Context, languageTag: String): Context {
        val locale = localeFor(base, languageTag) ?: return base
        val configuration = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(configuration)
    }

    fun applyTo(base: Context): Context = wrap(base, SelectionStore(base).language)

    /** The locale the stored choice resolves to, or null when it is "system". */
    private fun localeFor(context: Context, languageTag: String): Locale? = when (languageTag) {
        RUSSIAN -> Locale.forLanguageTag("ru")
        ENGLISH -> Locale.forLanguageTag("en")
        // A "system" pick has to fall back to the language the phone is actually
        // in, not to the default locale, or a Russian phone would get English.
        else -> context.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)
    }
}