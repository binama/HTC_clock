package com.htcsense.blackgold.theme.catalog

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.htcsense.blackgold.theme.R

/**
 * The role a wallpaper plays in the finished product.
 *
 * Eight wallpapers is more than anyone needs at once, so the UI never asks the
 * user to make eight decisions. It asks for four: which one is the hero, which
 * one is the accent, which one is the calm AMOLED one, and which one is the
 * strict geometric one. Everything else is available but unnamed.
 *
 * These are **approved assignments**, not user preferences. The first build let
 * the user re-tag a wallpaper in the UI, and on the very next screen the
 * catalogue disagreed with the presets about what carbon was - exactly the kind
 * of contradiction a reviewer catches. The map below is the single source of
 * truth and the UI only reads it.
 */
enum class WallpaperRole(@param:StringRes val labelRes: Int) {
    HERO(R.string.role_hero),
    ACCENT(R.string.role_accent),
    AMOLED(R.string.role_amoled),
    TECH(R.string.role_tech),
    EXTRA(R.string.role_extra),
}

/**
 * A preset is a named wallpaper plus the reason to pick it.
 *
 * A preset never applies anything on its own. It selects the wallpaper and drops
 * the user on the same confirmation screen every other apply goes through, so
 * "Luxury" is not a back door around the confirmation the user has to see
 * before their system wallpaper changes.
 */
data class Preset(
    val key: String,
    val wallpaperKey: String,
    val role: WallpaperRole,
    @param:DrawableRes val drawableRes: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
)

/** The four presets, ordered hero -> accent -> AMOLED -> tech, matching the slots above. */
val PRESETS: List<Preset> = listOf(
    Preset(
        key = "luxury",
        wallpaperKey = "luxury",
        role = WallpaperRole.HERO,
        drawableRes = R.drawable.wallpaper_luxury,
        titleRes = R.string.preset_luxury_title,
        bodyRes = R.string.preset_luxury_body,
    ),
    Preset(
        key = "flow",
        wallpaperKey = "flow",
        role = WallpaperRole.ACCENT,
        drawableRes = R.drawable.wallpaper_flow,
        titleRes = R.string.preset_flow_title,
        bodyRes = R.string.preset_flow_body,
    ),
    Preset(
        key = "carbon",
        wallpaperKey = "carbon",
        role = WallpaperRole.AMOLED,
        drawableRes = R.drawable.wallpaper_carbon,
        titleRes = R.string.preset_carbon_title,
        bodyRes = R.string.preset_carbon_body,
    ),
    Preset(
        key = "tech",
        wallpaperKey = "tech",
        role = WallpaperRole.TECH,
        drawableRes = R.drawable.wallpaper_tech,
        titleRes = R.string.preset_tech_title,
        bodyRes = R.string.preset_tech_body,
    ),
)

/** Where each wallpaper sits before the user changes anything. */
val DEFAULT_ROLE_BY_WALLPAPER: Map<String, WallpaperRole> = mapOf(
    "luxury" to WallpaperRole.HERO,
    "flow" to WallpaperRole.ACCENT,
    "carbon" to WallpaperRole.AMOLED,
    "tech" to WallpaperRole.TECH,
)

/**
 * Wallpapers offered as "the one to put on the phone", in a fixed order.
 *
 * The rest of the set is still reachable from the full catalogue; this is the
 * shortlist, so it only contains the four that carry a role.
 */
val ROLLED_OUT_WALLPAPERS: List<Wallpaper> =
    PRESETS.map { preset ->
        WALLPAPERS.first { it.key == preset.wallpaperKey }
    }