package com.htcsense.blackgold.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.AlarmRepository

/**
 * Fires when an AlarmManager wake-up lands. It does not play sound or post the
 * notification itself — it starts [AlarmService], which does both.
 *
 * The sound has to live in a foreground service, not the ringing activity: an
 * activity only exists once something brings it to the front, and on this device
 * the full-screen intent is suppressed while the app is already visible, so the
 * melody only started after the user tapped the notification. A service started
 * here begins looping the alarm immediately, before any UI is shown.
 *
 * The alarm's snapshot travels with the hand-off before a one-shot is disabled.
 */
class AlarmFiredReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE) return

        val app = HTCApp.graph(context)
        val payload = AlarmFirePayload.read(intent) ?: run {
            // A wake-up armed by an older build carries only an id.
            val id = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
            if (id < 0) return
            val alarm = app.alarmRepository.current().firstOrNull { it.id == id } ?: return
            AlarmFirePayload.of(alarm, System.currentTimeMillis())
        }
        val storedSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_STORED_SNOOZE, false)
        if (storedSnooze) {
            if (!app.alarmRepository.consumeSnooze(payload.alarmId, payload.scheduledAt)) return
        } else if (app.alarmRepository.current().none { it.id == payload.alarmId && it.enabled }) {
            return
        }

        Log.i(TAG, "signal ${payload.alarmId} due ${payload.timeLabel(true)} " +
            "reached the receiver (snooze=${payload.snoozedFrom != null}, " +
            "oneShot=${payload.isOneShot})")

        val service = Intent(context, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START)
        payload.writeInto(service)
        runCatching { context.startForegroundService(service) }
            .onFailure {
                // If the platform refuses a background FGS start, fall back to the
                // activity directly (works while the app is visible).
                Log.w(TAG, "foreground start refused; opening the ringing screen", it)
                runCatching {
                    context.startActivity(
                        payload.writeInto(
                            Intent(context, AlarmRingingActivity::class.java)
                                .setAction(AlarmRingingActivity.ACTION_RING)
                        ).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
                        ),
                    )
                }.onFailure { Log.w(TAG, "the ringing screen was refused too", it) }
            }

        if (payload.snoozedFrom == null) {
            val alarm = app.alarmRepository.current().firstOrNull { it.id == payload.alarmId }
            if (alarm?.repeatDays?.isNotEmpty() == true) {
                AlarmRepository.nextFireMillis(alarm)?.let { AlarmScheduler.scheduleAt(context, alarm, it) }
            } else {
                app.alarmRepository.disableIfOneShot(payload.alarmId)
            }
        }
    }

    private companion object {
        const val TAG = "AlarmFire"
    }
}
