package com.htcsense.blackgold.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.HTCApp

/**
 * DEBUG ONLY - compiled into debug builds, absent from the release APK.
 *
 * Puts one real alarm in the app's own store at a chosen minute. The ringing
 * path cannot be judged through the editor on a schedule: driving the steppers
 * from a test takes a minute of taps per alarm, and an alarm has to be armed
 * for a specific minute ahead of now or the window is missed. The alarm this
 * creates is not a mock — it goes through [com.htcsense.blackgold.data.AlarmRepository],
 * so it is scheduled by AlarmManager and consumed by the same one-shot logic
 * the user's own alarms are.
 *
 * Seeded alarms carry a label prefix so CLEAR can take them out without
 * touching the user's list.
 */
class SampleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val store = HTCApp.graph(context).alarmRepository
        if (intent.action == ACTION_CLEAR) {
            store.current().filter { it.label.startsWith(PREFIX) }.forEach { store.remove(it.id) }
            return
        }
        if (intent.action != ACTION_SEED) return
        val hour = intent.getIntExtra(EXTRA_HOUR, -1)
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1)
        if (hour !in 0..23 || minute !in 0..59) return
        store.add(
            hour = hour,
            minute = minute,
            label = "$PREFIX${intent.getStringExtra(EXTRA_LABEL).orEmpty()}",
            repeatDays = emptySet(),
            soundUri = null,
        )
    }

    private companion object {
        const val ACTION_SEED = "com.htcsense.blackgold.debug.SEED_ALARM"
        const val ACTION_CLEAR = "com.htcsense.blackgold.debug.CLEAR_SEED_ALARMS"
        const val EXTRA_HOUR = "hour"
        const val EXTRA_MINUTE = "minute"
        const val EXTRA_LABEL = "label"
        const val PREFIX = "seed: "
    }
}
