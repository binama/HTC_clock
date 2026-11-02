package com.htcsense.blackgold.design

import androidx.annotation.ColorInt
import com.htcsense.blackgold.data.WidgetTheme

/**
 * The colours the app's own screens (home, settings, weather details) paint
 * with, as a function of the selected widget theme.
 *
 * The reference sheet gives the silver themes a silver UI, not just silver
 * digits: the same metal runs through the menu chrome, the chips, the sliders
 * and the weather screen. Before this, every app screen was hardcoded to
 * [GoldPalette], so a Platinum or Carbon widget was driven from a gold menu.
 *
 * The gold themes return [GoldPalette]'s exact values, so switching between
 * Classic / AMOLED / Luxury is pixel-identical to the frozen build. Only
 * Platinum and Carbon take the silver mapping, sourced from [ThemeSkin] so the
 * menu and the widget agree on what "this theme's metal" is.
 *
 * Colours are [ColorInt] ints, not Compose [androidx.compose.ui.graphics.Color],
 * to keep this object free of the UI layer; the ui package wraps them.
 */
data class AppPalette(
    @ColorInt val background: Int,
    @ColorInt val surface: Int,
    @ColorInt val surfaceDark: Int,
    @ColorInt val accent: Int,
    @ColorInt val accentLight: Int,
    @ColorInt val accentDim: Int,
    @ColorInt val border: Int,
    @ColorInt val textPrimary: Int,
    @ColorInt val textSecondary: Int,
    @ColorInt val textMuted: Int,
    @ColorInt val onAccent: Int,
) {
    companion object {
        fun of(theme: WidgetTheme): AppPalette = when (theme) {
            WidgetTheme.PLATINUM, WidgetTheme.CARBON -> {
                val p = ThemeSkin.palette(theme)
                AppPalette(
                    background = GoldPalette.AMOLED_BLACK,
                    surface = p.cardMid,
                    surfaceDark = p.pivotBody,
                    accent = p.accent,
                    accentLight = p.textPrimary,
                    accentDim = p.textMuted,
                    border = p.frame,
                    textPrimary = p.textPrimary,
                    textSecondary = p.textMuted,
                    textMuted = p.textMuted,
                    onAccent = GoldPalette.AMOLED_BLACK,
                )
            }
            else -> AppPalette(
                background = GoldPalette.AMOLED_BLACK,
                surface = GoldPalette.BG_LEVEL_2,
                surfaceDark = GoldPalette.SURFACE_DARK,
                accent = GoldPalette.GOLD,
                accentLight = GoldPalette.GOLD_LIGHT,
                accentDim = GoldPalette.GOLD_DIM,
                border = GoldPalette.GOLD_BORDER,
                textPrimary = GoldPalette.TEXT_PRIMARY,
                textSecondary = GoldPalette.TEXT_SECONDARY,
                textMuted = GoldPalette.TEXT_MUTED,
                onAccent = GoldPalette.AMOLED_BLACK,
            )
        }
    }
}
