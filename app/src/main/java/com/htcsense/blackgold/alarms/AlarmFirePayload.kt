package com.htcsense.blackgold.alarms

import android.content.Intent
import androidx.compose.runtime.Immutable
import com.htcsense.blackgold.data.Alarm
import java.time.DayOfWeek

/**
 * Everything one firing of one alarm needs, captured before the record moves.
 *
 * A one-shot alarm disarms when it fires, and the UI that shows it is started
 * asynchronously: the receiver used to delete the record first and the ringing
 * screen then looked the alarm up and found nothing, so it printed the wall
 * clock instead of the scheduled time and no label at all. The snapshot is taken
 * while the alarm is still known and travels with the intent, so nothing down
 * the chain — service, notification, full-screen activity, in-app overlay — has
 * to read the repository to say what is ringing.
 *
 * The same snapshot is what a snooze re-arms from, which is how a one-shot that
 * has already been consumed can still ring again ten minutes later.
 */
@Immutable
data class AlarmFirePayload(
    val alarmId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val repeatDays: Set<DayOfWeek>,
    val soundUri: String?,
    /** The instant this signal was scheduled for, in epoch millis. */
    val scheduledAt: Long,
    val snoozeMs: Long = SNOOZE_MS,
    /**
     * Set when this fire is the answer to a snooze: the instant the signal was
     * armed for before it was put off. The alarm's own time stays in hour and
     * minute, so the notification can show both — "07:30" and "snoozed until
     * 07:40" — instead of leaving a past minute on screen.
     */
    val snoozedFrom: Long? = null,
) {
    /** A signal with no repeat days disarms after it has been answered. */
    val isOneShot: Boolean get() = repeatDays.isEmpty()

    /** The record as it was at fire time — the scheduler and the label format work on it. */
    fun asAlarm(): Alarm = Alarm(
        id = alarmId,
        hour = hour,
        minute = minute,
        enabled = true,
        label = label,
        repeatDays = repeatDays,
        soundUri = soundUri,
    )

    fun timeLabel(use24Hour: Boolean): String = asAlarm().timeLabel(use24Hour)

    /** Writes the snapshot into [intent]; every hand-off uses the same fields. */
    fun writeInto(intent: Intent): Intent = intent
        .putExtra(EXTRA_ID, alarmId)
        .putExtra(EXTRA_HOUR, hour)
        .putExtra(EXTRA_MINUTE, minute)
        .putExtra(EXTRA_LABEL, label)
        .putExtra(EXTRA_DAYS, repeatDays.map { it.value }.toIntArray())
        .putExtra(EXTRA_SOUND, soundUri)
        .putExtra(EXTRA_AT, scheduledAt)
        .putExtra(EXTRA_SNOOZED, snoozedFrom ?: -1L)

    companion object {
        /** How long "Snooze" buys. Read-only in the UI; the service schedules it. */
        const val SNOOZE_MS = 10 * 60 * 1000L

        private const val EXTRA_ID = "fire_alarm_id"
        private const val EXTRA_HOUR = "fire_hour"
        private const val EXTRA_MINUTE = "fire_minute"
        private const val EXTRA_LABEL = "fire_label"
        private const val EXTRA_DAYS = "fire_days"
        private const val EXTRA_SOUND = "fire_sound"
        private const val EXTRA_AT = "fire_scheduled_at"
        private const val EXTRA_SNOOZED = "fire_snoozed_from"

        fun of(alarm: Alarm, scheduledAt: Long): AlarmFirePayload = AlarmFirePayload(
            alarmId = alarm.id,
            hour = alarm.hour,
            minute = alarm.minute,
            label = alarm.label,
            repeatDays = alarm.repeatDays,
            soundUri = alarm.soundUri,
            scheduledAt = scheduledAt,
        )

        /** Null when the intent carries no snapshot; callers must not guess one. */
        fun read(intent: Intent?): AlarmFirePayload? {
            if (intent == null) return null
            val id = intent.getLongExtra(EXTRA_ID, -1L)
            if (id < 0) return null
            val days = intent.getIntArrayExtra(EXTRA_DAYS)?.toList().orEmpty()
            return AlarmFirePayload(
                alarmId = id,
                hour = intent.getIntExtra(EXTRA_HOUR, 0),
                minute = intent.getIntExtra(EXTRA_MINUTE, 0),
                label = intent.getStringExtra(EXTRA_LABEL).orEmpty(),
                repeatDays = days.mapNotNull { DayOfWeek.of(it) }.toSet(),
                soundUri = intent.getStringExtra(EXTRA_SOUND),
                scheduledAt = intent.getLongExtra(EXTRA_AT, System.currentTimeMillis()),
                snoozedFrom = intent.getLongExtra(EXTRA_SNOOZED, -1L).takeIf { it >= 0 },
            )
        }
    }
}
