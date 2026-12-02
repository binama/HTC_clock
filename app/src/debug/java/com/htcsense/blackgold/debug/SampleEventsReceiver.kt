package com.htcsense.blackgold.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.CalendarEvent
import java.time.LocalDate

/**
 * DEBUG ONLY - compiled into debug builds, absent from the release APK.
 *
 * Fills the local day-entry store so the calendar screen can be judged in the
 * states a real feed cannot be steered into on demand: a day with one entry, a
 * day with several, an all-day entry, a timed entry, an entry whose title needs
 * two lines, a day in the past, and a day with nothing at all.
 *
 * The sample is relative to today rather than pinned to a date, so the same
 * broadcast exercises TODAY, a selected day that is not today, and a selection
 * in the previous week, whenever it is run.
 *
 * Production behaviour is untouched: the release build has no receiver for these
 * actions, and the screen keeps reading the user's own store either way. Titles
 * are sample data, not UI text, so they are not run through the locale.
 */
class SampleEventsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val entries = when (intent.action) {
            ACTION_SAMPLE -> sample(LocalDate.now())
            ACTION_CLEAR -> emptyList()
            else -> return
        }
        HTCApp.graph(context).eventRepository.replaceAll(entries)
    }

    private companion object {
        const val ACTION_SAMPLE = "com.htcsense.blackgold.debug.SAMPLE_EVENTS"
        const val ACTION_CLEAR = "com.htcsense.blackgold.debug.CLEAR_SAMPLE_EVENTS"

        fun sample(today: LocalDate): List<CalendarEvent> {
            var id = 1L
            fun event(
                date: LocalDate,
                start: Int?,
                end: Int? = null,
                title: String,
            ) = CalendarEvent(id = id++, date = date, title = title, startMinutes = start, endMinutes = end)

            return listOf(
                event(today, 10 * 60, 10 * 60 + 30, "Standup"),
                event(
                    today,
                    15 * 60 + 30,
                    title = "Design review of the month grid, the selected-day card and the Upcoming list, in three themes",
                ),
                event(today, null, title = "Field day"),
                event(today.plusDays(1), 9 * 60, 10 * 60, "Run in the park"),
                event(today.plusDays(2), null, title = "Birthday"),
                event(today.plusDays(5), 20 * 60, 21 * 60, "Evening class"),
                event(today.minusDays(3), 18 * 60 + 45, 19 * 60 + 15, "Dentist"),
            )
        }
    }
}
