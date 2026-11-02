package com.htcsense.blackgold.util

import android.content.Context
import android.content.Intent

/**
 * Small helpers for system interactions the app still needs.
 *
 * The clock/calendar/alarm launchers that used to live here are gone: the
 * widget's clock and date taps now open the app's own themed screens instead of
 * the system DeskClock/Calendar, so there is nothing left to launch out.
 */
object LaunchIntents {

    fun canRequestExactAlarms(context: Context): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }

    fun openPackageSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }

    @Suppress("unused")
    fun isInstalled(context: Context, pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrElse { _ -> false }
}
