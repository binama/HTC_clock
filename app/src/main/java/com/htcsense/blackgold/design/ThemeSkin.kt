package com.htcsense.blackgold.design

import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.WidgetTheme

/**
 * Text colours and flat palette values shared by the widget and app screens.
 * The launcher and preview draw the housing, card face and hinge resources
 * selected below.
 */
data class ThemePalette(
    @ColorInt val accent: Int,
    @ColorInt val textPrimary: Int,
    @ColorInt val textMuted: Int,
    @ColorInt val divider: Int,
    @ColorInt val frame: Int,
    @ColorInt val cardMid: Int,
    @ColorInt val cardSeam: Int,
    @ColorInt val cardSeamHighlight: Int,
    @ColorInt val pivotBody: Int,
)

object ThemeSkin {

    @ColorInt private val SILVER_ACCENT = 0xFFE7ECF3.toInt()
    @ColorInt private val SILVER_TEXT = 0xFFF2F5F9.toInt()
    @ColorInt private val SILVER_MUTED = 0xFFA3AAB3.toInt()
    @ColorInt private val SILVER_DIVIDER = 0xFF9AA3AE.toInt()
    @ColorInt private val SILVER_FRAME = 0xFFAAB4C2.toInt()
    @ColorInt private val SILVER_CARD_MID = 0xFF15171A.toInt()
    @ColorInt private val SILVER_SEAM = 0xFF050607.toInt()
    @ColorInt private val SILVER_SEAM_HI = 0xFFB8C1CC.toInt()
    @ColorInt private val SILVER_PIVOT_BODY = 0xFF2A2E34.toInt()

    @ColorInt private val STEEL_ACCENT = 0xFFDCE1E7.toInt()
    @ColorInt private val STEEL_TEXT = 0xFFEDEFF2.toInt()
    @ColorInt private val STEEL_MUTED = 0xFF8F959D.toInt()
    @ColorInt private val STEEL_DIVIDER = 0xFF7A818A.toInt()
    @ColorInt private val STEEL_FRAME = 0xFF7A8088.toInt()
    @ColorInt private val STEEL_CARD_MID = 0xFF111214.toInt()
    @ColorInt private val STEEL_SEAM = 0xFF020303.toInt()
    @ColorInt private val STEEL_SEAM_HI = 0xFF929AA4.toInt()
    @ColorInt private val STEEL_PIVOT_BODY = 0xFF1F2226.toInt()

    /**
     * Housing image for a background-alpha bucket.
     *
     * p0 stays the shared transparent drawable for every theme: with no housing
     * there is no rim to colour, and adding one would change what the slider's
     * zero setting means.
     */
    @DrawableRes
    fun housing(theme: WidgetTheme, variant: Int, night: Boolean): Int = when (theme) {
        WidgetTheme.PLATINUM -> when (variant) {
            0 -> R.drawable.widget_bg_p0
            25 -> R.drawable.widget_bg_platinum_p25
            50 -> R.drawable.widget_bg_platinum_p50
            75 -> R.drawable.widget_bg_platinum_p75
            else -> R.drawable.widget_bg_platinum_p100
        }
        WidgetTheme.CARBON -> when (variant) {
            0 -> R.drawable.widget_bg_p0
            25 -> R.drawable.widget_bg_carbon_p25
            50 -> R.drawable.widget_bg_carbon_p50
            75 -> R.drawable.widget_bg_carbon_p75
            else -> R.drawable.widget_bg_carbon_p100
        }
        else -> when (variant) {
            0 -> R.drawable.widget_bg_p0
            25 -> R.drawable.widget_bg_p25
            50 -> R.drawable.widget_bg_p50
            75 -> R.drawable.widget_bg_p75
            else -> if (theme == WidgetTheme.LUXURY && !night) {
                R.drawable.widget_bg_luxury_p100
            } else {
                R.drawable.widget_bg_p100
            }
        }
    }

    @DrawableRes
    fun card(theme: WidgetTheme): Int = when (theme) {
        WidgetTheme.PLATINUM -> R.drawable.flip_card_platinum
        WidgetTheme.CARBON -> R.drawable.flip_card_carbon
        else -> R.drawable.flip_card
    }

    @DrawableRes
    fun pivot(theme: WidgetTheme): Int = when (theme) {
        WidgetTheme.PLATINUM -> R.drawable.flip_pivot_platinum
        WidgetTheme.CARBON -> R.drawable.flip_pivot_carbon
        else -> R.drawable.flip_pivot
    }

    /**
     * Engraved bevel between the card band and the weather strip.
     *
     * Only the tall layout has this row. Platinum and Carbon would otherwise
     * keep the gold gradient, which is the one warm accent the reference sheet
     * does not give them.
     */
    @DrawableRes
    fun hairline(theme: WidgetTheme): Int = when (theme) {
        WidgetTheme.PLATINUM -> R.drawable.widget_hairline_platinum
        WidgetTheme.CARBON -> R.drawable.widget_hairline_carbon
        else -> R.drawable.widget_hairline
    }

    fun palette(theme: WidgetTheme): ThemePalette = when (theme) {
        WidgetTheme.PLATINUM -> ThemePalette(
            accent = SILVER_ACCENT,
            textPrimary = SILVER_TEXT,
            textMuted = SILVER_MUTED,
            divider = SILVER_DIVIDER,
            frame = SILVER_FRAME,
            cardMid = SILVER_CARD_MID,
            cardSeam = SILVER_SEAM,
            cardSeamHighlight = SILVER_SEAM_HI,
            pivotBody = SILVER_PIVOT_BODY,
        )
        WidgetTheme.CARBON -> ThemePalette(
            accent = STEEL_ACCENT,
            textPrimary = STEEL_TEXT,
            textMuted = STEEL_MUTED,
            divider = STEEL_DIVIDER,
            frame = STEEL_FRAME,
            cardMid = STEEL_CARD_MID,
            cardSeam = STEEL_SEAM,
            cardSeamHighlight = STEEL_SEAM_HI,
            pivotBody = STEEL_PIVOT_BODY,
        )
        else -> ThemePalette(
            accent = GoldPalette.GOLD_LIGHT,
            textPrimary = GoldPalette.TEXT_PRIMARY,
            textMuted = GoldPalette.TEXT_MUTED,
            divider = 0xFF888277.toInt(),
            frame = GoldPalette.GOLD_BORDER,
            cardMid = 0xFF171611.toInt(),
            cardSeam = GoldPalette.CARD_SEAM,
            cardSeamHighlight = GoldPalette.CARD_SEAM_HIGHLIGHT,
            pivotBody = GoldPalette.PIVOT_BODY,
        )
    }
}
