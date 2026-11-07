package com.htcsense.blackgold.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Stores the user's own alarms and exposes them as observable state.
 *
 * SharedPreferences + a compact JSON array, mirroring [WeatherRepository]'s
 * cache rather than adding a second DataStore file for one list. Every mutation
 * persists and re-emits, so the alarm screen and the scheduler both react.
 */
class AlarmRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _alarms = MutableStateFlow(read())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    fun current(): List<Alarm> = _alarms.value

    fun add(hour: Int, minute: Int, label: String, repeatDays: Set<DayOfWeek>, soundUri: String?): Alarm {
        val alarm = Alarm(
            id = System.currentTimeMillis(),
            hour = hour,
            minute = minute,
            enabled = true,
            label = label,
            repeatDays = repeatDays,
            soundUri = soundUri,
        )
        write(_alarms.value + alarm)
        return alarm
    }

    fun update(alarm: Alarm) = write(_alarms.value.map { if (it.id == alarm.id) alarm else it })

    fun toggle(id: Long, enabled: Boolean) =
        write(_alarms.value.map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun remove(id: Long) = write(_alarms.value.filterNot { it.id == id })

    /** Drop a one-shot alarm after it fires; re-arming repeats stay listed. */
    fun consumeIfOneShot(id: Long) {
        val alarm = _alarms.value.firstOrNull { it.id == id } ?: return
        if (alarm.repeatDays.isEmpty()) remove(id)
    }

    private fun write(list: List<Alarm>) {
        val gone = _alarms.value.filterNot { old -> list.any { it.id == old.id } }
        _alarms.value = list
        persist(list)
        // Any change to the set re-arms AlarmManager: an edit to one alarm
        // cancels and replaces the whole schedule, which is cheap at a handful
        // of alarms and leaves no stale wake-up behind. The alarms that are no
        // longer in the list are handed over separately, because a wake-up can
        // only be cancelled by the pending intent it was armed with.
        com.htcsense.blackgold.alarms.AlarmScheduler.rescheduleAll(appContext, list, gone)
    }

    private fun persist(list: List<Alarm>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("h", a.hour)
                    .put("m", a.minute)
                    .put("on", if (a.enabled) 1 else 0)
                    .put("lb", a.label)
                    .put("su", a.soundUri ?: "")
                    .put("rd", JSONArray().apply { a.repeatDays.forEach { put(it.value) } }),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private fun read(): List<Alarm> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Alarm>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val days = o.optJSONArray("rd")?.let { d ->
                (0 until d.length()).mapNotNull { idx -> DayOfWeek.of(d.optInt(idx)) }.toSet()
            }.orEmpty()
            out += Alarm(
                id = o.optLong("id", System.currentTimeMillis() + i),
                hour = o.optInt("h"),
                minute = o.optInt("m"),
                enabled = o.optInt("on", 1) == 1,
                label = o.optString("lb"),
                repeatDays = days,
                soundUri = o.optString("su").takeIf { it.isNotBlank() },
            )
        }
        return out
    }

    companion object {
        private const val PREFS = "alarms"
        private const val KEY = "list"

        /**
         * The next epoch millis this alarm should fire, or null when it can
         * never fire again (a disabled one-shot already passed).
         *
         * For a repeating alarm the search walks at most a week of days; for a
         * one-shot it is simply the next hour:minute, today or tomorrow.
         */
        fun nextFireMillis(alarm: Alarm, from: Long = System.currentTimeMillis()): Long? {
            if (!alarm.enabled) return null
            val start = java.time.Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDateTime()
            var candidate = start.toLocalDate().atTime(alarm.hour, alarm.minute)
            if (alarm.repeatDays.isEmpty()) {
                if (candidate.isBefore(start)) candidate = candidate.plusDays(1)
                return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            for (offset in 0..7) {
                val day = candidate.plusDays(offset.toLong())
                if (alarm.repeatDays.contains(day.dayOfWeek) && day.isAfter(start)) {
                    return day.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
            }
            return null
        }
    }
}
