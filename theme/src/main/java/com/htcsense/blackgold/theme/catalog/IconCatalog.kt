package com.htcsense.blackgold.theme.catalog

import androidx.annotation.DrawableRes
import com.htcsense.blackgold.theme.R

/**
 * The 18 Black & Gold glyphs, in the order `tools/gen_icon_pack.py` writes them.
 *
 * Listed as resource ids rather than looked up by name at runtime: the assets
 * are frozen and approved, so a missing one has to be a compile error here, not
 * an empty cell on a screen the user is judging the pack by.
 *
 * The names double as the app labels in the preview grid, which is why they are
 * the app names rather than the drawable names.
 */
data class IconGlyph(val label: String, @param:DrawableRes val drawableRes: Int)

val ICON_GLYPHS: List<IconGlyph> = listOf(
    IconGlyph("Clock", R.drawable.ic_blackgold_clock),
    IconGlyph("Calendar", R.drawable.ic_calendar),
    IconGlyph("Camera", R.drawable.ic_camera),
    IconGlyph("Chrome", R.drawable.ic_chrome),
    IconGlyph("Compass", R.drawable.ic_compass),
    IconGlyph("Contacts", R.drawable.ic_contacts),
    IconGlyph("Gallery", R.drawable.ic_gallery),
    IconGlyph("Gmail", R.drawable.ic_gmail),
    IconGlyph("Maps", R.drawable.ic_maps),
    IconGlyph("Messages", R.drawable.ic_messages),
    IconGlyph("Music", R.drawable.ic_music),
    IconGlyph("Notes", R.drawable.ic_notes),
    IconGlyph("Phone", R.drawable.ic_phone),
    IconGlyph("Files", R.drawable.ic_files),
    IconGlyph("Photos", R.drawable.ic_photos),
    IconGlyph("Play Store", R.drawable.ic_playstore),
    IconGlyph("Settings", R.drawable.ic_settings),
    IconGlyph("Weather", R.drawable.ic_weather),
    IconGlyph("YouTube", R.drawable.ic_youtube),
)