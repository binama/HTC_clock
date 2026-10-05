package com.htcsense.blackgold.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.htcsense.blackgold.receiver.TimeTickReceiver
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.util.LaunchIntents

/**
 * Clock tick scheduling (spec section 6).
 *
 * Why not updatePeriodMillis: the minimum is 30 minutes, it drifts, and it is
 * throttled in Doze. Instead we set an alarm for the next exact minute boundary,
 * which re-arms itself on every fire. No service, no wakelock, no 60 fps loop.
 *
 * If the exact-alarm permission has been revoked we degrade to an inexact alarm
 * rather than silently doing nothing.
 */
object WidgetUpdater {

    private const val TAG = "WidgetUpdater"
    private const val REQUEST_CODE = 1001
    private const val INEXACT_WINDOW_MS = 60_000L

    private fun tickIntent(context: Context) =
        Intent(context, TimeTickReceiver::class.java)
            .setAction(TimeTickReceiver.ACTION_TICK)

    private fun pending(context: Context, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            tickIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or flags,
        )

    /** Arm the next minute boundary. Safe to call repeatedly. */
    fun scheduleNextTick(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = DateTimeUtils.nextMinuteBoundary()

        val exact = if (LaunchIntents.canRequestExactAlarms(context)) {
            // Exact alarms are the only reliable wakeup inside Doze.
            runCatching {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC,
                    triggerAt,
                    pending(context, PendingIntent.FLAG_IMMUTABLE),
                )
                true
            }.getOrElse {
                Log.w(TAG, "exact alarm rejected, falling back to inexact", it)
                false
            }
        } else {
            false
        }

        val operation = exact

        if (!operation) {
            // Inexact still keeps the clock honest to within a minute or so and
            // needs no special permission.
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending(context, PendingIntent.FLAG_IMMUTABLE),
            )
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        manager.cancel(pending(context, PendingIntent.FLAG_IMMUTABLE))
    }

    /** True when we can promise a once-a-minute exact wakeup. */
    fun hasExactAlarmPermission(context: Context): Boolean = LaunchIntents.canRequestExactAlarms(context)
}