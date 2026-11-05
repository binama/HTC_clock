package com.htcsense.blackgold.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Day entries held by this app, in its own storage.
 *
 * There is no system-calendar read behind this. Querying CalendarContract needs
 * a runtime permission plus a ContentResolver join, and neither is in scope for
 * a screen whose purpose right now is the presentation model. The store is local
 * so the screen has a real source to bind to rather than values baked into the
 * composition, and swapping the source later touches this class alone.
 *
 * SharedPreferences + a compact JSON array, the same shape [AlarmRepository]
 * uses: one list, one file, observable, and no second DataStore for it.
 */
class EventRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _events = MutableStateFlow(read())
    val events: StateFlow<List<CalendarEvent>> = _events.asStateFlow()

    /**
     * Replaces the whole list, persists and re-emits.
     *
     * The only writer today is the debug sample; the screen reads. Keeping this
     * one method rather than add/update/remove is deliberate: an editor UI is not
     * part of this stage, and three mutation methods with no caller would be a
     * promise the app cannot keep yet.
     */
    fun replaceAll(list: List<CalendarEvent>) = write(CalendarEvent.sorted(list))

    private fun write(list: List<CalendarEvent>) {
        _events.value = list
        persist(list)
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
                    .put("e", e.endMinutes ?: -1),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val PREFS = "events"
        const val KEY = "list"
    }
}
