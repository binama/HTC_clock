package com.htcsense.blackgold.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.HTCApp

/**
 * Fires when an AlarmManager wake-up lands. It does not play sound or post the
 * notification itself — it starts [AlarmService], which does both.
 *
 * The sound has to live in a foreground service, not the ringing activity: an
 * activity only exists once something brings it to the front, and on this device
 * the full-screen intent is suppressed while the app is already visible, so the
 * melody only started after the user tapped the notification. A service started
 * here begins looping the alarm immediately, before any UI is shown.
 */
class AlarmFiredReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE) return
        val id = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (id < 0) return

        val app = HTCApp.graph(context)
        val alarm = app.alarmRepository.current().firstOrNull { it.id == id } ?: return

        val service = Intent(context, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START)
            .putExtra(AlarmService.EXTRA_ALARM_ID, alarm.id)
        runCatching { context.startForegroundService(service) }
            .onFailure {
                // If the platform refuses a background FGS start, fall back to the
                // activity directly (works while the app is visible).
                runCatching {
                    context.startActivity(
                        Intent(context, AlarmRingingActivity::class.java)
                            .setAction(AlarmRingingActivity.ACTION_RING)
                            .putExtra(AlarmRingingActivity.EXTRA_ALARM_ID, alarm.id)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    )
                }
            }

        // One-shot alarms disarm after firing; repeating ones stay and re-arm.
        app.alarmRepository.consumeIfOneShot(id)
    }
}
