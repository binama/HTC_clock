package com.htcsense.blackgold.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import android.os.Build
import com.htcsense.blackgold.data.Alarm
import com.htcsense.blackgold.data.AlarmRepository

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
     * Re-arm the whole set. [removed] carries the alarms that just disappeared,
     * and it is not cosmetic: `am.cancel` only matches the pending intents it is
     * handed, so a list without the deleted alarm leaves its wake-up armed. That
     * was measured on the POCO — deleting an alarm left its entry in
     * `dumpsys alarm`, and it still fired.
     */
    fun rescheduleAll(context: Context, alarms: List<Alarm>, removed: List<Alarm> = emptyList()) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        (removed + alarms).distinctBy { it.id }.forEach { am.cancel(pending(context, it, 0L)) }
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        alarms.filter { it.enabled }.forEach { alarm ->
            val at = AlarmRepository.nextFireMillis(alarm) ?: return@forEach
            val pi = pending(context, alarm, at)
            runCatching {
                if (canExact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            }.onFailure { Log.w(TAG, "could not arm alarm ${alarm.id} for $at", it) }
        }
    }

    /**
     * Re-arm a single alarm after a snooze, leaving the others untouched.
     * [snoozedFrom] is the instant the signal was armed for before it was put
     * off, and it rides along in the snapshot: the record of a one-shot is
     * already gone by now, so this is the only place that knowledge can live.
     */
    fun scheduleAt(context: Context, alarm: Alarm, at: Long, snoozedFrom: Long? = null) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(context, alarm, at, snoozedFrom)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }.onFailure { Log.w(TAG, "could not re-arm alarm ${alarm.id} for $at", it) }
    }

    private fun pending(context: Context, alarm: Alarm, at: Long, snoozedFrom: Long? = null): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            AlarmFirePayload.of(alarm, at).copy(snoozedFrom = snoozedFrom).writeInto(
                Intent(context, AlarmFiredReceiver::class.java).setAction(ACTION_FIRE)
            ).putExtra(EXTRA_ALARM_ID, alarm.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private const val TAG = "AlarmFire"

    const val ACTION_FIRE = "com.htcsense.blackgold.alarm.FIRE"
    const val EXTRA_ALARM_ID = "alarm_id"
}
