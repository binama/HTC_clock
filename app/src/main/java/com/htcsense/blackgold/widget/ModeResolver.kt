package com.htcsense.blackgold.widget

import android.content.Context

/**
 * Resolves the widget layout from the space reported by the launcher.
 *
 * Why this exists: HyperOS normalises the size of a freshly placed widget and
 * ignores both `minHeight` and `targetCellHeight`. Measured on a POCO X6 Pro
 * (480dpi, 3.0 px per dp):
 *
 *   automatic placement      1063 x 570 px = 354 x 190 dp  -> Compact
 *   user drags it taller      1042 x 817 px = 347 x 272 dp  -> Luxury
 *
 * So the taller layout is only reachable by dragging, and the mode has to be
 * derived from the live container rather than from what we request.
 *
 * The switch uses hysteresis. Without it a container hovering near the
 * threshold would flip on every one-pixel resize, and each flip re-inflates the
 * whole RemoteViews tree, which is visible to the user as a flicker.
 */
object ModeResolver {

    /** Enter Luxury at or above this height. */
    const val LUXURY_ENTER_DP = 240

    /** Stay Luxury until the height drops below this. */
    const val LUXURY_EXIT_DP = 225

    /** Use the low profile when the host is wide enough for three weather columns. */
    fun isWide(widthDp: Int, heightDp: Int, fontScale: Float): Boolean =
        widthDp >= 320 && heightDp >= 155 && fontScale <= 1.25f && widthDp / heightDp.toFloat() >= 1.9f

    private const val PREFS = "widget_modes"
    private const val KEY_PREFIX = "luxury_"

    /**
     * @param heightDp value of OPTION_APPWIDGET_MIN_HEIGHT, or 0 when the host
     *   did not report one (in which case Compact is the safe answer).
     * @return true when this instance should render the Luxury layout.
     */
    fun isLuxury(context: Context, widgetId: Int, heightDp: Int): Boolean {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = KEY_PREFIX + widgetId
        // Default false: the automatic placement is always the Compact one.
        val wasLuxury = prefs.getBoolean(key, false)

        val luxury = when {
            heightDp <= 0 -> false
            wasLuxury && heightDp < LUXURY_EXIT_DP -> false
            !wasLuxury && heightDp >= LUXURY_ENTER_DP -> true
            else -> wasLuxury
        }

        if (luxury != wasLuxury) {
            prefs.edit().putBoolean(key, luxury).apply()
        }
        return luxury
    }
}
