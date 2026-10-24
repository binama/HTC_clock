package com.htcsense.blackgold.widget

import com.htcsense.blackgold.data.HourPoint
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

    val showHighLow: Boolean get() = settings.showHighLow && !isShort && !isNarrow
    val showCity: Boolean get() = settings.showCity && !isShort
    val showDate: Boolean get() = settings.showDate

    /**
     * Sunrise/sunset row: needs the setting, room for a third line and a reading
     * that carries both times. A cached reading from before sun times were
     * fetched has neither, and half a row would look like a rendering fault.
     */
    val showSunTimes: Boolean
        get() = settings.showSunTimes && !isShort &&
            weather?.let { it.sunriseAt != null && it.sunsetAt != null } == true

    /**
     * The next [HOURLY_SLOTS] whole hours, oldest first.
     *
     * Cut here rather than in the repository so the row follows the clock: a
     * reading can sit in the cache for half an hour, and an hour that had not
     * started when it was fetched must not still be on screen afterwards. The
     * calendar is the one the digits are drawn from, so the two cannot disagree.
     */
    val hourlyPoints: List<HourPoint>
        get() = weather?.hourly
            ?.filter { it.at > calendar.timeInMillis }
            ?.take(HOURLY_SLOTS)
            .orEmpty()

    /** The forecast row: a slot for every hour, or no row at all. */
    val showHourly: Boolean
        get() = settings.showHourlyForecast && !isShort && !isNarrow && isLuxury &&
            hourlyPoints.size == HOURLY_SLOTS

    /**
     * The caption yields to the forecast row.
     *
     * Both live in the strip's right column, and the row takes its own height
     * from the weighted area: measured with both on, the strip ended above the
     * caption and the caption was clipped out of existence. A rule the user can
     * read beats a line that silently disappears behind a neighbour.
     */
    val showDescription: Boolean
        get() = settings.showWeatherDesc && !isShort && isLuxury && !showHourly

    companion object {
        const val SHORT_HEIGHT_PX = 150
        const val NARROW_WIDTH_PX = 250

        /** Hours the forecast row shows; the Luxury layout has exactly this many slots. */
        const val HOURLY_SLOTS = 5
    }
}