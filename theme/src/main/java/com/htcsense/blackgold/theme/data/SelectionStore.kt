package com.htcsense.blackgold.theme.data

import android.content.Context
import com.htcsense.blackgold.theme.catalog.DEFAULT_ROLE_BY_WALLPAPER
import com.htcsense.blackgold.theme.catalog.WallpaperRole

/**
 * What the app remembers between launches.
 *
 * SharedPreferences on purpose: the state is a handful of strings, it has to be
 * readable synchronously during `attachBaseContext` (the locale is applied
 * before the first composition), and pulling in DataStore for it would add a
 * dependency for no behaviour. A missing or unknown key falls back to the
 * defaults rather than throwing, so a corrupt entry can never brick the app.
 */
class SelectionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /**
     * The wallpaper the user last looked at in full screen.
     *
     * This is the selection, not the applied state. They are kept apart on
     * purpose: opening a wallpaper must never imply that the phone's wallpaper
     * changed, and only the confirmation screen may move [appliedWallpaperKey].
     */
    var selectedWallpaperKey: String?
        get() = prefs.getString(KEY_SELECTED, null)
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_SELECTED) else putString(KEY_SELECTED, value)
        }.apply()

    /** The wallpaper the system accepted last, or null if we never applied one. */
    var appliedWallpaperKey: String?
        get() = prefs.getString(KEY_APPLIED, null)
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_APPLIED) else putString(KEY_APPLIED, value)
        }.apply()

    /** The preset the user picked last, or null for a manual wallpaper choice. */
    var selectedPresetKey: String?
        get() = prefs.getString(KEY_PRESET, null)
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_PRESET) else putString(KEY_PRESET, value)
        }.apply()

    /** "system", "ru" or "en". [LANGUAGE_SYSTEM] means "follow the phone". */

    var language: String
        get() = prefs.getString(KEY_LANG, LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM
        set(value) = prefs.edit().putString(KEY_LANG, value).apply()

    /**
     * The approved role of a wallpaper.
     *
     * Roles are not stored here and not user-editable: they come from the
     * approved map in [DEFAULT_ROLE_BY_WALLPAPER]. An earlier draft persisted a
     * per-wallpaper role string, which let a stray tap leave the catalogue
     * showing a role the presets screen contradicted. Keeping the assignment in
     * code is what makes every screen agree.
     */
    fun roleOf(wallpaperKey: String): WallpaperRole =
        DEFAULT_ROLE_BY_WALLPAPER[wallpaperKey] ?: WallpaperRole.EXTRA

    private companion object {
        const val FILE = "theme_pack_selection"
        const val KEY_SELECTED = "selected_wallpaper"
        const val KEY_APPLIED = "applied_wallpaper"
        const val KEY_PRESET = "selected_preset"
        const val KEY_LANG = "language"

        const val LANGUAGE_SYSTEM = "system"
    }
}