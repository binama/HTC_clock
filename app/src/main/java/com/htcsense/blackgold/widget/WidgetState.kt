package com.htcsense.blackgold.widget

import com.htcsense.blackgold.data.DeviceInfo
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
    /**
     * Battery and next alarm, read at paint time. Null on the provider's first
     * frame, which must stay free of system calls, so the row simply appears one
     * paint later.
     */
    val device: DeviceInfo? = null,
) {
    /** Below this height the weather description row is dropped. */
    val isShort: Boolean get() = minHeightPx in 1 until SHORT_HEIGHT_PX

    /** Below this width the high/low row is dropped. */
    val isNarrow: Boolean get() = minWidthPx in 1 until NARROW_WIDTH_PX

    /**
     * Night styling for the moment the digits are drawn (clock.md §38).
     *
     * Resolved here rather than in the renderer so the preview reaches the same
     * answer from the same three inputs. The minute tick rebuilds the state, so
     * the phase changes on the first tick after sunset with no extra alarm and
     * no refetch of the reading the sun times came from.
     */
    val isNight: Boolean
        get() = settings.dayNight.isNight(
            calendar.timeInMillis,
            weather?.sunriseAt,
            weather?.sunsetAt,
        )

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
     * Lines the left column already spends, in the order they appear.
     *
     * The column is date, city, sun row, then the device row; the strip it sits
     * in is a weighted 38% of the body, not a wrap_content box, so the budget is
     * measured in lines rather than in pixels RemoteViews cannot measure.
     */
    private val leftLinesUsed: Int
        get() = (if (showDate) 1 else 0) + (if (showCity) 1 else 0) +
            (if (showSunTimes) 1 else 0)

    /**
     * Three lines fit while the forecast row takes its height from the same
     * body; four only when it does not. Measured on the device: with the row on,
     * date/city/sun filled the column exactly and the fourth line was clipped to
     * nothing at the strip's bottom edge.
     */
    private val leftLinesAvailable: Int get() = if (showHourly) 3 else 4

    /**
     * Charge chip: the setting, a line left in the column, and a battery that is
     * actually reporting. -1 is not "empty", it is "unknown", and showing it
     * would be a lie.
     *
     * Luxury-only for the same measured reason the city line is.
     */
    val showBattery: Boolean
        get() = settings.showBattery && isLuxury && !isShort &&
            leftLinesUsed < leftLinesAvailable && (device?.batteryLevel ?: -1) >= 0

    /**
     * Alarm chip. Null is the common case - most phones have no alarm set - so
     * this half disappears on its own without touching the charge half.
     */
    val showAlarm: Boolean
        get() = settings.showNextAlarm && isLuxury && !isShort &&
            leftLinesUsed < leftLinesAvailable && device?.nextAlarmAt != null

    /** The row exists only to hold at least one of the two chips. */
    val showDeviceRow: Boolean get() = showBattery || showAlarm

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

        /**
         * Night keeps every element where it is and lowers what it emits: the
         * digits lose a third of their alpha, the gold texts are scaled down,
         * and the secondary rows dim as whole groups. Nothing is swapped for a
         * night asset set, so clock.md:409's ban on rebuilding bitmaps holds and
         * the approved composition survives the phase change.
         *
         * 0.62 keeps the metal readable on AMOLED black - below roughly half the
         * glyphs stop reading as metal and start reading as smudges.
         */
        const val NIGHT_DIGIT_ALPHA = 0.62f
        const val NIGHT_GOLD_FACTOR = 0.75f
        const val NIGHT_TEXT_ALPHA = 0.78f
    }
}