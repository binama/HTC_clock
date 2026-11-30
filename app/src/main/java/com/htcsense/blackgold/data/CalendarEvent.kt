package com.htcsense.blackgold.data

import java.time.LocalDate
import java.time.MonthDay

enum class CalendarReminder { EVENT, BIRTHDAY }

/** A local calendar entry. A birthday recurs every year from its saved date. */
data class CalendarEvent(
    val id: Long,
    /** The day the event belongs to. Times are wall-clock, so a day needs no zone. */
    val date: LocalDate,
    val title: String,
    /** Minutes from midnight, or null when the event covers the whole day. */
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
    val reminder: CalendarReminder? = null,
) {
    val isAllDay: Boolean get() = startMinutes == null

    /** All-day entries lead a day's list, then the rest run in time order. */
    val sortKey: Int get() = startMinutes ?: -1

    fun nextOccurrence(from: LocalDate): LocalDate? {
        if (!date.isBefore(from)) return date
        if (reminder != CalendarReminder.BIRTHDAY) return null
        val anniversary = MonthDay.from(date)
        val thisYear = anniversary.atYear(from.year)
        return if (thisYear.isBefore(from)) anniversary.atYear(from.year + 1) else thisYear
    }

    companion object {
        /**
         * Ordering used everywhere the screen lists events, so the grid's dot,
         * the selected-day list and Upcoming cannot disagree about what is first.
         */
        fun sorted(events: List<CalendarEvent>): List<CalendarEvent> =
            events.sortedWith(compareBy({ it.date }, { it.sortKey }, { it.title }))
    }
}
