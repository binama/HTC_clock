package com.htcsense.blackgold.data

import java.time.LocalDate

/**
 * One day entry as the calendar screen shows it.
 *
 * Deliberately narrower than a system CalendarContract row: the screen has to
 * print a day, a time or its absence, and a title. Anything an real backend
 * would add (recurrence, attendees, reminders, a remote id) is not modelled
 * here, because the screen cannot show it and modelling it would imply support
 * this stage does not claim.
 */
data class CalendarEvent(
    val id: Long,
    /** The day the event belongs to. Times are wall-clock, so a day needs no zone. */
    val date: LocalDate,
    val title: String,
    /** Minutes from midnight, or null when the event covers the whole day. */
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
) {
    val isAllDay: Boolean get() = startMinutes == null

    /** All-day entries lead a day's list, then the rest run in time order. */
    val sortKey: Int get() = startMinutes ?: -1

    companion object {
        /**
         * Ordering used everywhere the screen lists events, so the grid's dot,
         * the selected-day list and Upcoming cannot disagree about what is first.
         */
        fun sorted(events: List<CalendarEvent>): List<CalendarEvent> =
            events.sortedWith(compareBy({ it.date }, { it.sortKey }, { it.title }))
    }
}
