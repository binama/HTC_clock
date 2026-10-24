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
 * That chain is the only thing that moves the digits, so it must never be the
 * only thing that can restart it: [markTick] records when a tick actually
 * painted and [chainGapMs] lets every other wake-up source - reboot, an app
 * update, an unlock, a clock-domain change, a host update, opening the app -
 * notice that the chain died and re-arm it. Without that stamp a single lost
 * broadcast stops the clock permanently, which is what happened on the POCO X6
 * Pro: 7290 ticks over 19 days, then silence for six hours with no pending
 * alarm at all.
 *
 * If the exact-alarm permission has been revoked we degrade to an inexact alarm
 * rather than silently doing nothing.
 */
object WidgetUpdater {

    private const val TAG = "WidgetUpdater"
    private const val REQUEST_CODE = 1001
    private const val PREFS = "clock_tick"
    private const val KEY_LAST_PAINT = "last_painted_at"

    /** Past two minutes plus delivery slack the digits are lying to the user. */
    const val STALE_MS = 150_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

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
            // Both branches must be RTC_WAKEUP: a plain RTC alarm is deferred to
            // the next eligible wake-up, so the "privileged" path was the one
            // that could not fire while the screen was off.
            runCatching {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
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

        if (!exact) {
            // Inexact alarms are batched to one delivery per ~9-15 minutes while
            // the device idles, so this branch alone cannot keep the minutes
            // honest - the recovery path in SystemEventReceiver is what fixes
            // the digits as soon as the user looks at them.
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending(context, PendingIntent.FLAG_IMMUTABLE),
            )
        }

        val leadSeconds = ((triggerAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0L)
        Log.i(TAG, "tick armed exact=$exact in ${leadSeconds}s")
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        manager.cancel(pending(context, PendingIntent.FLAG_IMMUTABLE))
    }

    /** Records that the digits really were redrawn, so a dead chain is visible. */
    fun markTick(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_PAINT, System.currentTimeMillis()).apply()
    }

    fun lastPaintAt(context: Context): Long =
        prefs(context).getLong(KEY_LAST_PAINT, 0L)

    /** Milliseconds since the last successful paint; huge when there never was one. */
    fun chainGapMs(context: Context): Long =
        System.currentTimeMillis() - lastPaintAt(context)

    /** True when we can promise a once-a-minute exact wakeup. */
    fun hasExactAlarmPermission(context: Context): Boolean = LaunchIntents.canRequestExactAlarms(context)
}
