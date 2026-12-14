package com.htcsense.blackgold.util

import android.text.format.DateFormat
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Single place where the clock's text is produced, shared by the widget and the
 * app preview so both always agree.
 *
 * Weekday and month names come from [DateFormatSymbols] for the active locale,
 * not from a hardcoded list. That is what makes the widget read "TUE, 16 APR"
 * in English and "ВТ, 16 АПР" in Russian without any per-language code path.
 */
object DateTimeUtils {

    /**
     * "TUE, 16 APR" / "ВТ, 16 АПР".
     *
     * The clock face is all caps, so the localised names are upper-cased using
     * the same locale (Turkish and Azeri lower-case "i" to a dotless form, and
     * Locale#toUpperCase handles that correctly).
     */
    fun dateLine(calendar: Calendar, locale: Locale = Locale.getDefault()): String {
        val symbols = DateFormatSymbols.getInstance(locale)
        val dow = symbols.shortWeekdays[calendar.get(Calendar.DAY_OF_WEEK)].uppercase(locale)
        val month = symbols.shortMonths[calendar.get(Calendar.MONTH)].uppercase(locale)
        return String.format(
            locale, "%s, %d %s", dow, calendar.get(Calendar.DAY_OF_MONTH), month
        )
    }

    data class DateParts(val weekday: String, val month: String, val day: String)

    fun widgetDateParts(calendar: Calendar, locale: Locale): DateParts {
        val symbols = DateFormatSymbols.getInstance(locale)
        val weekday = symbols.weekdays[calendar.get(Calendar.DAY_OF_WEEK)]
        val month = calendar.getDisplayName(Calendar.MONTH, Calendar.LONG_STANDALONE, locale)
            ?: symbols.months[calendar.get(Calendar.MONTH)]
        return DateParts(
            weekday.uppercase(locale),
            month.uppercase(locale),
            String.format(locale, "%d", calendar.get(Calendar.DAY_OF_MONTH)),
        )
    }

    /** Use the locale's numeric date when an abbreviated month would no longer fit. */
    fun widgetDateLine(calendar: Calendar, locale: Locale, widthDp: Int, fontScale: Float): String {
        val effectiveWidth = (widthDp.takeIf { it > 0 } ?: 350) / fontScale.coerceAtLeast(1f)
        val skeleton = when {
            effectiveWidth < 220 -> "ddMM"
            effectiveWidth < 290 -> "EEEddMM"
            else -> return dateLine(calendar, locale)
        }
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = calendar.timeZone
        }.format(calendar.time).uppercase(locale)
    }

    /** Same text as [dateLine]; kept as an alias for call sites that read better. */
    fun dayLine(calendar: Calendar, locale: Locale = Locale.getDefault()): String =
        dateLine(calendar, locale)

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

    /**
     * Marker text for [Digits.ampm] in the locale being rendered, or null in
     * 24-hour mode.
     *
     * Taken from [DateFormatSymbols] for the same reason the date line is: a
     * hardcoded "AM"/"PM" would be a per-language code path, and upper-casing a
     * literal is exactly the Turkish dotted-i mistake this file exists to avoid.
     */
    fun ampmLabel(ampm: AM_PM?, locale: Locale = Locale.getDefault()): String? =
        ampm?.let {
            DateFormatSymbols.getInstance(locale).amPmStrings.getOrNull(it.ordinal)
                ?.uppercase(locale)
        }

    data class Digits(
        val hourTens: Int,
        val hourOnes: Int,
        val minuteTens: Int,
        val minuteOnes: Int,
        val ampm: AM_PM?,
    )

    /**
     * A wall-clock time for an instant: "06:12", or "6:12" in 12-hour mode.
     *
     * Written from Calendar fields rather than a SimpleDateFormat because the
     * format is the widget's own 24-hour setting, not the system's, and because
     * the text is short enough that the two would otherwise disagree.
     *
     * No AM/PM marker: sunrise and sunset are the two moments that cannot be
     * confused, and a marker would cost half the width of the row they live in.
     */
    fun timeLine(
        millis: Long,
        use24Hour: Boolean,
        locale: Locale = Locale.getDefault(),
        zone: TimeZone = TimeZone.getDefault(),
    ): String {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val raw = cal.get(Calendar.HOUR_OF_DAY)
        val hours = if (use24Hour) raw else ((raw + 11) % 12) + 1
        val pattern = if (use24Hour) "%02d:%02d" else "%d:%02d"
        return String.format(locale, pattern, hours, cal.get(Calendar.MINUTE))
    }

    /**
     * Hour label for one forecast slot: "04" in 24-hour mode, "4" in 12-hour.
     *
     * No AM/PM marker: five consecutive hours ascend, so the sequence already
     * says which half of the day it is, and a marker would cost a third of the
     * width of a slot.
     */
    fun hourLabel(
        millis: Long,
        use24Hour: Boolean,
        locale: Locale = Locale.getDefault(),
        zone: TimeZone = TimeZone.getDefault(),
    ): String {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val raw = cal.get(Calendar.HOUR_OF_DAY)
        val hours = if (use24Hour) raw else ((raw + 11) % 12) + 1
        return String.format(locale, if (use24Hour) "%02d" else "%d", hours)
    }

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
