package com.htcsense.blackgold.data

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * What the phone itself reports: charge and the next alarm the user set.
 *
 * Unlike [Weather] this never goes to the network or to the cache. Both numbers
 * are already in the system server, and the widget repaints every minute, so
 * reading them at paint time is fresher than storing them would be.
 */
data class DeviceInfo(
    /** 0..100, or -1 when the battery is not reporting. */
    val batteryLevel: Int,
    val charging: Boolean,
    /** Epoch millis of the next alarm, null when none is set. */
    val nextAlarmAt: Long?,
) {
    companion object {
        val UNKNOWN = DeviceInfo(-1, false, null)
    }
}

/**
 * Reads [DeviceInfo] from the system.
 *
 * [android.content.Context.registerReceiver] with a null receiver is the
 * documented way to read a sticky broadcast: `ACTION_BATTERY_CHANGED` is one, it
 * needs no permission, and since API 26 it cannot be received any other way.
 *
 * `nextAlarmClock` is the framework's own notion of the next alarm - the earliest
 * scheduled alarm that carries a show intent. A calendar reminder registers one
 * too, which is what every launcher on Android shows; there is no way to ask for
 * "only the clock app", and pretending otherwise would need a permission this
 * app does not hold.
 */
object DeviceRepository {

    fun read(context: Context): DeviceInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 0) ?: 0
        val status = intent?.getIntExtra(
            BatteryManager.EXTRA_STATUS,
            BatteryManager.BATTERY_STATUS_UNKNOWN,
        ) ?: BatteryManager.BATTERY_STATUS_UNKNOWN

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        return DeviceInfo(
            batteryLevel = if (level < 0 || scale <= 0) -1 else level * 100 / scale,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL,
            nextAlarmAt = runCatching { alarmManager?.nextAlarmClock?.triggerTime }.getOrNull(),
        )
    }
}
