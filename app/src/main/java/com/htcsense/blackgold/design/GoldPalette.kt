package com.htcsense.blackgold.design

import androidx.annotation.ColorInt

/**
 * Black & Gold design tokens (spec section 3).
 *
 * The governing rule is that black must dominate: gold is an accent on a large
 * dark field, never a wash. The values here are the app-side mirror of
 * res/values/colors.xml and of the gradients baked into the generated digit
 * WebP assets.
 */
object GoldPalette {

    @ColorInt val AMOLED_BLACK: Int = 0xFF000000.toInt()
    @ColorInt val BG_BASE: Int = 0xFF080808.toInt()
    @ColorInt val BG_LEVEL_2: Int = 0xFF181714.toInt()
    @ColorInt val SURFACE_DARK: Int = 0xFF24221E.toInt()

    /**
     * Widget housing, mirror of @color/housing_* in res/values/colors.xml.
     *
     * Three stops of the shallow bowl widget_bg_p100 draws; the Compose preview
     * has to draw the same field or it stops being a preview of anything.
     */
    @ColorInt val HOUSING_TOP: Int = 0xFF0F0D09.toInt()
    @ColorInt val HOUSING_MID: Int = 0xFF080705.toInt()
    @ColorInt val HOUSING_BOTTOM: Int = 0xFF120F0A.toInt()

    @ColorInt val CARD_FACE: Int = 0xFF10100F.toInt()
    @ColorInt val CARD_FACE_HIGH: Int = 0xFF191814.toInt()
    @ColorInt val CARD_SEAM: Int = 0xFF060504.toInt()
    @ColorInt val CARD_SEAM_HIGHLIGHT: Int = 0xFF8A6A34.toInt()

    /** Mechanical hinge shown on the edges of each flip card. */
    @ColorInt val PIVOT_BODY: Int = 0xFF24221E.toInt()

    @ColorInt val GOLD: Int = 0xFFD6A84B.toInt()
    @ColorInt val GOLD_LIGHT: Int = 0xFFF2D58A.toInt()
    @ColorInt val GOLD_HIGHLIGHT: Int = 0xFFFFD978.toInt()
    @ColorInt val GOLD_BORDER: Int = 0xFFA87838.toInt()
    @ColorInt val GOLD_DEEP: Int = 0xFFA07030.toInt()
    @ColorInt val GOLD_DIM: Int = 0xFFB78A38.toInt()

    @ColorInt val TEXT_PRIMARY: Int = 0xFFF1ECE1.toInt()
    @ColorInt val TEXT_SECONDARY: Int = 0xFFB9B2A5.toInt()
    @ColorInt val TEXT_MUTED: Int = 0xFF8A8278.toInt()

    /**
     * Metallic gold gradient measured from the reference mockup, sampled from
     * top (0f) to bottom (1f). Used by the Compose preview so the in-app
     * preview matches the pre-rendered WebP digits as closely as possible.
     */
    fun digitGradient(t: Float): Int {
        val stops = arrayOf(
            0.00f to 0xFFA87030.toInt(),
            0.18f to 0xFFC09050.toInt(),
            0.42f to 0xFFE8BE76.toInt(),
            0.50f to 0xFFF0D090.toInt(),
            0.56f to 0xFFB38440.toInt(),
            0.68f to 0xFFA07030.toInt(),
            0.84f to 0xFFC69A56.toInt(),
            1.00f to 0xFFD0A060.toInt(),
        )
        val c = t.coerceIn(0f, 1f)
        for (i in 0 until stops.size - 1) {
            val (t0, c0) = stops[i]
            val (t1, c1) = stops[i + 1]
            if (c in t0..t1) {
                val f = if (t1 == t0) 0f else (c - t0) / (t1 - t0)
                return lerpColor(c0, c1, f)
            }
        }
        return stops.last().second
    }

    /** Vertical position of the split-flap seam, measured from the mockup. */
    const val SEAM_POSITION: Float = 0.498f

    fun lerpColor(a: Int, b: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        val aa = (a ushr 24) and 0xFF
        val ar = (a ushr 16) and 0xFF
        val ag = (a ushr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b ushr 16) and 0xFF
        val bg = (b ushr 8) and 0xFF
        val bb = b and 0xFF
        val r = (ar + (br - ar) * k).toInt()
        val g = (ag + (bg - ag) * k).toInt()
        val bl = (ab + (bb - ab) * k).toInt()
        return (aa shl 24) or (r shl 16) or (g shl 8) or bl
    }

    /**
     * Scale a colour's brightness, used by the gold-intensity and brightness
     * settings.
     *
     * The clamp is the real range of the product of the two sliders - intensity
     * 0.5..1.5 times brightness 0.4..1.4 - and not a round number. With the old
     * 0.4..1.6 bounds both ends of both sliders were dead: dragging intensity
     * down to 0.5 and brightness to 0.4 asked for 0.2 and got 0.4.
     */
    fun scaleBrightness(color: Int, factor: Float): Int {
        val k = factor.coerceIn(0.2f, 2.1f)
        val r = (((color ushr 16) and 0xFF) * k).toInt().coerceIn(0, 255)
        val g = (((color ushr 8) and 0xFF) * k).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * k).toInt().coerceIn(0, 255)
        return (color and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
    }
}