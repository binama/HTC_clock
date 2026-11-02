package com.htcsense.blackgold.design

import androidx.annotation.ColorInt
import com.htcsense.blackgold.data.WidgetTheme

/**
 * Material roles of the Design System Pass, as a function of theme and day/night.
 *
 * The point of splitting these into roles is the failure the app had before: one
 * accent colour painted on every block, so a gold hairline sat around each
 * rectangle and nothing on the screen ranked above anything else. Hero metal,
 * control metal, panel steps, hairline and glow are separate here, and a theme
 * may change only these - never the layout.
 *
 * Values are ported from the approved mockups
 * (`docs/review/design_system/mockups/mockup.html`), where the same separation
 * exists as CSS custom properties.
 *
 * Night is not a dim overlay: every token moves on its own. The hero metal keeps
 * roughly 85-90% of its day brightness while panels, captions and the glow fall
 * much harder, so the screen reads as locally lit rather than as the same screen
 * turned down.
 *
 * [ColorInt] ints only, so this stays out of the UI layer like [AppPalette].
 */
data class MaterialSpec(
    @ColorInt val background: Int,
    /** Tinted radial light behind the whole screen; the theme's colour temperature. */
    @ColorInt val vignette: Int,
    @ColorInt val panel: Int,
    @ColorInt val panelLift: Int,
    @ColorInt val panelSunk: Int,
    @ColorInt val divider: Int,
    /** Top-to-bottom stops of the polished metal used for hero numerals. */
    val heroMetal: IntArray,
    /** Stops for buttons, switches and chips. Always below [heroMetal] in brightness. */
    val controlMetal: IntArray,
    @ColorInt val onControl: Int,
    /** Stops of the single 1dp metal edge, reserved for the hero and the active tab. */
    val hairline: IntArray,
    @ColorInt val glow: Int,
    val glowRadiusDp: Float,
    @ColorInt val textPrimary: Int,
    @ColorInt val textSecondary: Int,
    @ColorInt val textMuted: Int,
    @ColorInt val textCaption: Int,
    @ColorInt val accent: Int,
) {
    override fun equals(other: Any?): Boolean = other is MaterialSpec &&
        background == other.background && panel == other.panel && panelSunk == other.panelSunk &&
        heroMetal.contentEquals(other.heroMetal) && controlMetal.contentEquals(other.controlMetal) &&
        hairline.contentEquals(other.hairline) && glow == other.glow

    override fun hashCode(): Int =
        ((background * 31 + panel) * 31 + heroMetal.contentHashCode()) * 31 + hairline.contentHashCode()

    companion object {
        /**
         * Platinum and Carbon each own their metal. Classic, AMOLED and Luxury
         * share the gold family because that is what the frozen widget already
         * does for them - `ThemeSkin` routes all three to one gold card set, and
         * the app must not invent a fourth look behind its back.
         */
        fun of(theme: WidgetTheme, night: Boolean): MaterialSpec = when (theme) {
            WidgetTheme.PLATINUM -> if (night) SilverNight else SilverDay
            WidgetTheme.CARBON -> if (night) GraphiteNight else GraphiteDay
            else -> if (night) GoldNight else GoldDay
        }
    }
}
