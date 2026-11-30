package com.htcsense.blackgold.data

import java.time.DayOfWeek

/**
 * A user alarm owned by the app (not the system clock).
 *
 * The reference sheet's alarm lives inside the flip-clock identity, and the
 * system DeskClock's alarm list is not readable on modern Android, so the only
 * way to show a themed alarm list that also actually rings is to keep our own.
 *
 * `repeatDays` empty means a single-shot alarm that disarms after firing; a
 * non-empty set re-arms on those weekdays.
 */
data class Alarm(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val label: String = "",
    val repeatDays: Set<DayOfWeek> = emptySet(),
    /** Ringtone to play; null means the system default alarm sound. */
    val soundUri: String? = null,
) {
    fun timeLabel(use24Hour: Boolean): String {
        val h24 = hour.coerceIn(0, 23)
        return if (use24Hour) {
            String.format("%02d:%02d", h24, minute)
        } else {
            val suffix = if (h24 < 12) "AM" else "PM"
            val h12 = when (h24 % 12) { 0 -> 12; else -> h24 % 12 }
            String.format("%d:%02d %s", h12, minute, suffix)
        }
    }

    companion object {
        /** Sentinel stored when the user picks "no sound", distinct from unset (default). */
        const val SOUND_SILENT = "silent"
    }
}

data class SnoozedAlarm(val alarm: Alarm, val resumeAt: Long, val previousAt: Long)
