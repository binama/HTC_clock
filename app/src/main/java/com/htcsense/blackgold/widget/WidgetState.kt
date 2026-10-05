package com.htcsense.blackgold.widget

import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import java.util.Calendar

/**
 * Immutable snapshot of everything a widget draw needs.
 *
 * Rendering is a pure function of this value, which keeps the renderer free of
 * IO and makes the Compose preview and the real widget share the same inputs.
 */
data class WidgetState(
    val settings: Settings,
    val weather: Weather?,
    val calendar: Calendar,
    val minWidthPx: Int = 0,
    val minHeightPx: Int = 0,
    /**
     * True when the user dragged this instance tall enough for the Luxury
     * layout. See [ModeResolver]: HyperOS always places the widget at the
     * Compact height, so this only becomes true after a manual resize.
     */
    val isLuxury: Boolean = false,
) {
    /** Below this height the weather description row is dropped. */
    val isShort: Boolean get() = minHeightPx in 1 until SHORT_HEIGHT_PX

    /** Below this width the high/low row is dropped. */
    val isNarrow: Boolean get() = minWidthPx in 1 until NARROW_WIDTH_PX

    val showDescription: Boolean get() = settings.showWeatherDesc && !isShort && isLuxury
    val showHighLow: Boolean get() = settings.showHighLow && !isShort && !isNarrow
    val showCity: Boolean get() = settings.showCity && !isShort
    val showDate: Boolean get() = settings.showDate

    companion object {
        const val SHORT_HEIGHT_PX = 150
        const val NARROW_WIDTH_PX = 250
    }
}