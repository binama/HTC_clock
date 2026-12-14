package com.htcsense.blackgold.data

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import com.htcsense.blackgold.alarms.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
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
    private val _snoozes = MutableStateFlow(readSnoozes())
    val snoozes: StateFlow<List<SnoozedAlarm>> = _snoozes.asStateFlow()
    private val _recentSounds = MutableStateFlow(readRecentSounds())
    val recentSounds: StateFlow<List<String>> = _recentSounds.asStateFlow()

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
        write(_alarms.value + alarm, soundUri)
        return alarm
    }

    fun update(alarm: Alarm) {
        if (_alarms.value.none { it.id == alarm.id }) return
        write(_alarms.value.map { if (it.id == alarm.id) alarm else it }, alarm.soundUri)
    }

    fun toggle(id: Long, enabled: Boolean) =
        write(_alarms.value.map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun remove(id: Long) = write(_alarms.value.filterNot { it.id == id })

    /** Finish the regular occurrence while keeping the alarm editable and reusable. */
    fun disableIfOneShot(id: Long) {
        val alarm = _alarms.value.firstOrNull { it.id == id } ?: return
        if (alarm.enabled && alarm.repeatDays.isEmpty()) toggle(id, false)
    }

    fun addSnooze(alarm: Alarm, resumeAt: Long, previousAt: Long) {
        val snooze = SnoozedAlarm(alarm, resumeAt, previousAt)
        writeSnoozes(_snoozes.value.filterNot { it.alarm.id == alarm.id } + snooze)
        AlarmScheduler.scheduleAt(appContext, alarm, resumeAt, snoozedFrom = previousAt)
    }

    fun cancelSnooze(id: Long) {
        val snooze = _snoozes.value.firstOrNull { it.alarm.id == id } ?: return
        writeSnoozes(_snoozes.value - snooze)
        AlarmScheduler.cancelSnooze(appContext, snooze.alarm)
    }

    /** Ignore stale deliveries after the user cancels or replaces a stored snooze. */
    fun consumeSnooze(id: Long, resumeAt: Long): Boolean {
        val snooze = _snoozes.value.firstOrNull {
            it.alarm.id == id && it.resumeAt == resumeAt
        } ?: return false
        writeSnoozes(_snoozes.value - snooze)
        return true
    }

    fun restoreSchedule(dropOverdueSnoozes: Boolean = false) {
        AlarmScheduler.rescheduleAll(appContext, current())
        val now = System.currentTimeMillis()
        for (snooze in _snoozes.value) {
            if (snooze.resumeAt > now) {
                AlarmScheduler.scheduleAt(appContext, snooze.alarm, snooze.resumeAt, snooze.previousAt)
            } else if (dropOverdueSnoozes) {
                cancelSnooze(snooze.alarm.id)
            }
        }
    }

    private fun write(list: List<Alarm>, usedSound: String? = null) {
        val incoming = list.associateBy { it.id }
        val replaced = _alarms.value.filter { old -> incoming[old.id] != old }
        val replacedIds = replaced.map { it.id }.toSet()
        val remainingSnoozes = _snoozes.value.filterNot { it.alarm.id in replacedIds }
        val records = JSONArray().apply { list.forEach { put(encode(it)) } }
        // Editing an alarm and removing its old snooze must survive together.
        val edit = prefs.edit().putString(KEY, records.toString())
        val currentSounds = _recentSounds.value
        val recentSounds = if (usedSound.isCustomSound()) {
            (listOfNotNull(usedSound) + currentSounds).distinct().take(RECENT_SOUND_LIMIT)
        } else currentSounds
        if (recentSounds != currentSounds || !prefs.contains(RECENT_SOUND_KEY)) {
            edit.putString(RECENT_SOUND_KEY, JSONArray(recentSounds).toString())
        }
        if (remainingSnoozes != _snoozes.value) {
            edit.putString(SNOOZE_KEY, encodeSnoozes(remainingSnoozes))
        }
        edit.apply()
        _alarms.value = list
        _snoozes.value = remainingSnoozes
        _recentSounds.value = recentSounds
        AlarmScheduler.rescheduleAll(appContext, list, replaced)
    }

    private fun readRecentSounds(): List<String> {
        val raw = prefs.getString(RECENT_SOUND_KEY, null)
        val saved = raw?.let { runCatching { JSONArray(it) }.getOrNull() }
        val sounds = if (saved != null) {
            (0 until saved.length()).map { saved.optString(it) }
        } else {
            _alarms.value.sortedByDescending(Alarm::id).mapNotNull(Alarm::soundUri)
        }
        return sounds.filter { it.isCustomSound() }.distinct().take(RECENT_SOUND_LIMIT)
    }

    private fun String?.isCustomSound(): Boolean =
        !isNullOrBlank() && this != Alarm.SOUND_SILENT && !RingtoneManager.isDefault(Uri.parse(this))

    private fun writeSnoozes(list: List<SnoozedAlarm>) {
        val sorted = list.sortedBy { it.resumeAt }
        prefs.edit().putString(SNOOZE_KEY, encodeSnoozes(sorted)).apply()
        _snoozes.value = sorted
    }

    private fun encodeSnoozes(list: List<SnoozedAlarm>): String = JSONArray().apply {
        list.forEach { snooze ->
            put(encode(snooze.alarm).put("at", snooze.resumeAt).put("from", snooze.previousAt))
        }
    }.toString()

    private fun read(): List<Alarm> = readRecords(KEY).mapIndexed { i, record ->
        decode(record, record.optLong("id", System.currentTimeMillis() + i))
    }

    private fun readSnoozes(): List<SnoozedAlarm> = readRecords(SNOOZE_KEY).mapNotNull { record ->
        val id = record.optLong("id", -1L)
        val at = record.optLong("at", -1L)
        val from = record.optLong("from", -1L)
        if (id < 0 || at <= 0 || from < 0) null else SnoozedAlarm(decode(record, id), at, from)
    }.sortedBy { it.resumeAt }

    private fun readRecords(key: String): List<JSONObject> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private fun encode(alarm: Alarm): JSONObject = JSONObject()
        .put("id", alarm.id)
        .put("h", alarm.hour)
        .put("m", alarm.minute)
        .put("on", if (alarm.enabled) 1 else 0)
        .put("lb", alarm.label)
        .put("su", alarm.soundUri.orEmpty())
        .put("rd", JSONArray().apply { alarm.repeatDays.forEach { put(it.value) } })

    private fun decode(record: JSONObject, id: Long): Alarm {
        val repeatDays = record.optJSONArray("rd")?.let { days ->
            (0 until days.length()).mapNotNull { i ->
                days.optInt(i).takeIf { it in 1..7 }?.let(DayOfWeek::of)
            }.toSet()
        }.orEmpty()
        return Alarm(
            id = id,
            hour = record.optInt("h"),
            minute = record.optInt("m"),
            enabled = record.optInt("on", 1) == 1,
            label = record.optString("lb"),
            repeatDays = repeatDays,
            soundUri = record.optString("su").takeIf { it.isNotBlank() },
        )
    }

    companion object {
        private const val PREFS = "alarms"
        private const val KEY = "list"
        private const val SNOOZE_KEY = "snoozes"
        private const val RECENT_SOUND_KEY = "recent_sounds"
        private const val RECENT_SOUND_LIMIT = 5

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
