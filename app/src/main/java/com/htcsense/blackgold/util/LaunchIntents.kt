package com.htcsense.blackgold.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract

/**
 * External app launches (spec section 12).
 *
 * Every lookup is guarded: if nothing on the device can handle the action we
 * fall back to opening our own app rather than crashing the launcher.
 */
object LaunchIntents {

    private val CLOCK_PACKAGES = listOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.htc.android.clock",
        "com.miui.clock",
        "com.android.clock",
    )

    /** Best-effort "open the system clock". Returns false if nothing matched. */
    fun openClock(context: Context): Boolean {
        val candidates = buildList {
            add(Intent("android.intent.action.SHOW_ALARMS"))
            add(Intent(Intent.ACTION_MAIN).setClassName("com.google.android.deskclock", "com.google.android.deskclock.DeskClock"))
            add(Intent(Intent.ACTION_MAIN).setClassName("com.android.deskclock", "com.android.deskclock.DeskClock"))
        }
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (context.packageManager.resolveActivity(intent, 0) != null) {
                runCatching { context.startActivity(intent) }
                    .onSuccess { return true }
            }
        }
        for (pkg in CLOCK_PACKAGES) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                runCatching {
                    context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onSuccess { return true }
            }
        }
        return false
    }

    fun openCalendar(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context.packageManager.resolveActivity(intent, 0) != null) {
            runCatching { context.startActivity(intent) }.onSuccess { return true }
        }
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context.packageManager.resolveActivity(web, 0) != null) {
            runCatching { context.startActivity(web) }.onSuccess { return true }
        }
        return false
    }

    fun openPackageSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }

    fun canRequestExactAlarms(context: Context): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }

    @Suppress("unused")
    fun isInstalled(context: Context, pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrElse { _ -> false }
}