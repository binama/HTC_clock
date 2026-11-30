package com.htcsense.blackgold.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.os.Build
import com.htcsense.blackgold.MainActivity
import com.htcsense.blackgold.data.Alarm
import com.htcsense.blackgold.data.AlarmRepository
import com.htcsense.blackgold.widget.WidgetRenderer

/**
 * Arms the app's own alarms with the real AlarmManager.
 *
 * Every enabled alarm gets one exact, doze-immune wake-up at its next fire
 * time; edits cancel and re-arm the whole set (cheap at a handful of alarms,
 * and it removes any chance of a stale schedule surviving a change). When the
 * exact-alarm permission is absent we fall back to an inexact window rather
 * than dropping the alarm entirely — a slightly late alarm beats a silent one.
 *
 * The wake-up intent carries an [AlarmFirePayload] snapshot of the alarm as it
 * is at schedule time, not just an id. A one-shot deletes itself when it fires,
 * so by the time the ringing UI runs the record is gone; and a snoozed one-shot
 * has to ring again from a record that no longer exists. Editing an alarm
 * re-arms it through this same path, so the snapshot in the pending intent is
 * never older than the schedule it belongs to.
 */
object AlarmScheduler {

    /**
     * Re-arm the regular schedule. [replaced] includes edited and deleted
     * records so their old wake-ups and snoozes can be cancelled by identity.
     */
    fun rescheduleAll(context: Context, alarms: List<Alarm>, replaced: List<Alarm> = emptyList()) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        (replaced + alarms).distinctBy { it.id }.forEach { am.cancel(pending(context, it, 0L)) }
        (replaced + alarms.filterNot { it.enabled }).distinctBy { it.id }.forEach {
            cancelSnooze(context, it)
        }
        alarms.filter { it.enabled }.forEach { alarm ->
            val at = AlarmRepository.nextFireMillis(alarm) ?: return@forEach
            scheduleAt(context, alarm, at)
        }
    }

    /**
     * Schedule one occurrence. Android can show it as the next alarm clock.
     * A snooze uses its own wake-up so it can coexist with the regular repeat.
     */
    fun scheduleAt(context: Context, alarm: Alarm, at: Long, snoozedFrom: Long? = null) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(context, alarm, at, snoozedFrom)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                val show = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).setAction(WidgetRenderer.ACTION_OPEN_ALARM),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            }
        }.onFailure { Log.w(TAG, "could not re-arm alarm ${alarm.id} for $at", it) }
    }

    fun cancelSnooze(context: Context, alarm: Alarm) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(context, alarm, 0L, snoozedFrom = 0L))
    }

    private fun pending(context: Context, alarm: Alarm, at: Long, snoozedFrom: Long? = null): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            AlarmFirePayload.of(alarm, at).copy(snoozedFrom = snoozedFrom).writeInto(
                Intent(context, AlarmFiredReceiver::class.java).setAction(ACTION_FIRE).apply {
                    if (snoozedFrom != null) {
                        data = Uri.parse("htc-clock://alarm/snooze/${alarm.id}")
                        putExtra(EXTRA_STORED_SNOOZE, true)
                    }
                }
            ).putExtra(EXTRA_ALARM_ID, alarm.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private const val TAG = "AlarmFire"

    const val ACTION_FIRE = "com.htcsense.blackgold.alarm.FIRE"
    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_STORED_SNOOZE = "stored_snooze"
}
