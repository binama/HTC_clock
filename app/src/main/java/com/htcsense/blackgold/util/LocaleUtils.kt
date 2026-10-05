package com.htcsense.blackgold.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Applies the language chosen in Settings.
 *
 * Inside the activity the official App Languages API
 * ([AppCompatDelegate.setApplicationLocales]) is used, which recreates the
 * activity for us. A placed widget is rendered by the launcher from our
 * process, not from an activity, so the App Languages API does not reach it;
 * there we wrap the Context with an explicit configuration instead.
 */
object LocaleUtils {

    /** Locale list for the App Languages API; empty means "follow the system". */
    fun localeList(tag: String): LocaleListCompat =
        if (tag.isBlank()) LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(tag)

    /** Apply the chosen language to the whole app. */
    fun applyToApp(tag: String) {
        AppCompatDelegate.setApplicationLocales(localeList(tag))
    }

    /** BCP-47 tags offered in Settings. */
    val supported: List<String> = listOf("", "en", "ru")

    /**
     * A Context that resolves resources in [tag], or [this] when the user
     * follows the system locale.
     *
     * Used when rendering RemoteViews: the string resources baked into the
     * widget must match the language chosen in Settings even though the render
     * happens outside any activity.
     */
    fun localized(context: Context, tag: String): Context {
        if (tag.isBlank()) return context
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}