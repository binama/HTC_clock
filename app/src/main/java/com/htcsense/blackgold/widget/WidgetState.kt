package com.htcsense.blackgold.widget

import com.htcsense.blackgold.data.DeviceInfo
import com.htcsense.blackgold.data.DailyPoint
import com.htcsense.blackgold.data.HourPoint
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.data.WidgetForecast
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
    val minWidthDp: Int = 0,
    val minHeightDp: Int = 0,
    val fontScale: Float = 1f,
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
    val isWide: Boolean get() = !isLuxury && ModeResolver.isWide(minWidthDp, minHeightDp, fontScale)

    /** Below this height the weather description row is dropped. */
    val isShort: Boolean get() = minHeightDp in 1 until SHORT_HEIGHT_DP

    /** Below this width the high/low row is dropped. */
    val isNarrow: Boolean get() = minWidthDp in 1 until NARROW_WIDTH_DP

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

    private val textScale: Float get() = fontScale.coerceAtLeast(1f)

    /** The three weather columns share the space left below the digits. */
    private val weatherDetailsFit: Boolean
        get() = isLuxury ||
            (minWidthDp == 0 || minWidthDp / textScale >= 285) &&
            (minHeightDp == 0 || minHeightDp / textScale >= 155)

    val showHighLow: Boolean get() = settings.showHighLow && !isShort && !isNarrow && weatherDetailsFit
    val showCity: Boolean
        get() = settings.showCity && !isShort &&
            (!showDate || weatherDetailsFit && (isLuxury || isWide || minHeightDp / textScale >= 175))
    val showDate: Boolean get() = settings.showDate
    val showExpandedDate: Boolean
        get() = showDate && !settings.showSunTimes &&
            (minWidthDp == 0 || minWidthDp / textScale >= 220) &&
            (isLuxury || minHeightDp == 0 || minHeightDp >= EXPANDED_DATE_HEIGHT_DP)

    /**
     * Sunrise/sunset row: needs the setting, room for a third line and a reading
     * that carries both times. A cached reading from before sun times were
     * fetched has neither, and half a row would look like a rendering fault.
     */
    val showSunTimes: Boolean
        get() = settings.showSunTimes && isLuxury && !isShort &&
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
        get() = settings.showHourlyForecast && forecastFits &&
            hourlyPoints.size == HOURLY_SLOTS

    private val forecastFits: Boolean
        get() = !isNarrow && isLuxury &&
            minHeightDp >= ModeResolver.LUXURY_ENTER_DP * fontScale.coerceAtLeast(1f)

    fun dailyForecast(): List<DailyPoint> {
        if (settings.widgetForecast != WidgetForecast.DAILY) return emptyList()
        val reading = weather ?: return emptyList()
        val today = reading.forecastDate(calendar.timeInMillis)
        return reading.daily.filter { !reading.forecastDate(it.dateMillis).isBefore(today) }
            .take(HOURLY_SLOTS)
    }

    fun widgetDays(): List<DailyPoint> = if (forecastFits) dailyForecast() else emptyList()

    /**
     * The tall strip grows to fit the device row. A negative reading means the
     * system cannot report a battery level.
     */
    val showBattery: Boolean
        get() = settings.showBattery && isLuxury && !isShort &&
            (device?.batteryLevel ?: -1) >= 0

    /**
     * Alarm chip. Null is the common case - most phones have no alarm set - so
     * this half disappears on its own without touching the charge half.
     */
    val showAlarm: Boolean
        get() = settings.showNextAlarm && isLuxury && !isShort &&
            device?.nextAlarmAt != null

    /** The row exists only to hold at least one of the two chips. */
    val showDeviceRow: Boolean get() = showBattery || showAlarm

    val showDescription: Boolean
        get() = settings.showWeatherDesc && !isShort && weatherDetailsFit && (isLuxury || isWide)

    companion object {
        const val SHORT_HEIGHT_DP = 150
        const val NARROW_WIDTH_DP = 250
        private const val EXPANDED_DATE_HEIGHT_DP = 225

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
