package com.htcsense.blackgold.util

import java.util.Calendar
import java.util.Locale

/**
 * Single place where the clock's text is produced, shared by the widget and the
 * app preview so both always agree.
 */
object DateTimeUtils {

    private val MONTHS = listOf(
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
    )
    private val DAYS = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")

    /** "TUE, 16 APR" - the weekday sits next to the date, as in the reference. */
    fun dateLine(calendar: Calendar, locale: Locale = Locale.getDefault()): String {
        val dow = DAYS[calendar.get(Calendar.DAY_OF_WEEK) - 1]
        val month = MONTHS[calendar.get(Calendar.MONTH)]
        return String.format(locale, "%s, %d %s", dow, calendar.get(Calendar.DAY_OF_MONTH), month)
    }

    fun dayLine(calendar: Calendar, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%s, %d %s",
            DAYS[calendar.get(Calendar.DAY_OF_WEEK) - 1],
            calendar.get(Calendar.DAY_OF_MONTH),
            MONTHS[calendar.get(Calendar.MONTH)],
        )

    fun now(): Calendar = Calendar.getInstance()

    /**
     * Hours and minutes as display digits.
     *
     * 12-hour mode returns 1..12 with an [ampm] flag so the renderer can show a
     * small AM/PM marker instead of silently lying about the hour.
     */
    fun timeDigits(calendar: Calendar, use24Hour: Boolean): Digits {
        val rawHours = calendar.get(Calendar.HOUR_OF_DAY)
        val hours = if (use24Hour) rawHours else ((rawHours + 11) % 12) + 1
        val minutes = calendar.get(Calendar.MINUTE)
        val ampm = if (rawHours < 12) AM_PM.AM else AM_PM.PM
        return Digits(
            hourTens = hours / 10,
            hourOnes = hours % 10,
            minuteTens = minutes / 10,
            minuteOnes = minutes % 10,
            ampm = if (use24Hour) null else ampm,
        )
    }

    enum class AM_PM { AM, PM }

    data class Digits(
        val hourTens: Int,
        val hourOnes: Int,
        val minuteTens: Int,
        val minuteOnes: Int,
        val ampm: AM_PM?,
    )

    /**
     * The next whole minute, used to schedule the next clock tick.
     * Returns absolute epoch millis.
     */
    fun nextMinuteBoundary(from: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = from }
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, 1)
        return cal.timeInMillis
    }
}