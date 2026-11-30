package com.htcsense.blackgold.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Local calendar entries and their last delivered reminders. */
class EventRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _events = MutableStateFlow(read())
    val events: StateFlow<List<CalendarEvent>> = _events.asStateFlow()

    /** Replaces the list for the debug sample. */
    fun replaceAll(list: List<CalendarEvent>) = write(CalendarEvent.sorted(list))

    @Synchronized
    fun save(existing: CalendarEvent?, date: LocalDate, title: String, reminder: CalendarReminder) {
        val entries = _events.value
        val id = existing?.id ?: maxOf(System.currentTimeMillis(), (entries.maxOfOrNull { it.id } ?: 0L) + 1)
        val event = existing?.copy(date = date, title = title, reminder = reminder)
            ?: CalendarEvent(id, date, title, reminder = reminder)
        if (existing != null && existing.date != date) prefs.edit().remove(reminderKey(id)).apply()
        write(CalendarEvent.sorted(entries.filterNot { it.id == id } + event))
    }

    @Synchronized
    fun remove(id: Long) {
        write(_events.value.filterNot { it.id == id })
        prefs.edit().remove(reminderKey(id)).apply()
    }

    fun wasNotified(id: Long, date: LocalDate): Boolean = prefs.getLong(reminderKey(id), Long.MIN_VALUE) == date.toEpochDay()

    fun markNotified(id: Long, date: LocalDate) {
        prefs.edit().putLong(reminderKey(id), date.toEpochDay()).apply()
    }

    private fun reminderKey(id: Long) = "notified_$id"

    private fun write(list: List<CalendarEvent>) {
        persist(list)
        _events.value = list
    }

    private fun read(): List<CalendarEvent> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(o.getString("d")) }.getOrNull()
                ?: return@mapNotNull null
            val start = o.optInt("s", -1).takeIf { it >= 0 }
            val end = o.optInt("e", -1).takeIf { it >= 0 }
            CalendarEvent(
                id = o.optLong("i", date.toEpochDay() * 1000),
                date = date,
                title = o.optString("t"),
                startMinutes = start,
                endMinutes = end,
                reminder = CalendarReminder.entries.firstOrNull { it.name == o.optString("r") },
            )
        }
    }

    private fun persist(list: List<CalendarEvent>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("i", e.id)
                    .put("d", e.date.toString())
                    .put("t", e.title)
                    .put("s", e.startMinutes ?: -1)
                    .put("e", e.endMinutes ?: -1)
                    .put("r", e.reminder?.name),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val PREFS = "events"
        const val KEY = "list"
    }
}
