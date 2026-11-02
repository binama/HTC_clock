package com.htcsense.blackgold.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
 */
object AlarmScheduler {

    fun rescheduleAll(context: Context, alarms: List<Alarm>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.forEach { am.cancel(pending(context, it)) }
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        alarms.filter { it.enabled }.forEach { alarm ->
            val at = AlarmRepository.nextFireMillis(alarm) ?: return@forEach
            val pi = pending(context, alarm)
            runCatching {
                if (canExact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            }
        }
    }

    /** Re-arm a single alarm after a snooze, leaving the others untouched. */
    fun scheduleAt(context: Context, alarm: Alarm, at: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(context, alarm)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
    }

    private fun pending(context: Context, alarm: Alarm): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            Intent(context, AlarmFiredReceiver::class.java)
                .setAction(ACTION_FIRE)
                .putExtra(EXTRA_ALARM_ID, alarm.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    const val ACTION_FIRE = "com.htcsense.blackgold.alarm.FIRE"
    const val EXTRA_ALARM_ID = "alarm_id"
}
