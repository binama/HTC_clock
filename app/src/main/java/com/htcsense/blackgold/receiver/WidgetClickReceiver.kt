package com.htcsense.blackgold.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.widget.WidgetRenderer
import com.htcsense.blackgold.util.LaunchIntents

/**
 * Handles widget taps that need to launch something outside the widget
 * (spec section 12).
 *
 * A PendingIntent.getBroadcast is used rather than getActivity so we can try a
 * sequence of intents and degrade gracefully when no clock or calendar app is
 * installed, instead of crashing the launcher.
 */
class WidgetClickReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            WidgetRenderer.ACTION_OPEN_CLOCK ->
                if (!LaunchIntents.openClock(appContext)) openOurApp(appContext)

            WidgetRenderer.ACTION_OPEN_CALENDAR ->
                if (!LaunchIntents.openCalendar(appContext)) openOurApp(appContext)

            WidgetRenderer.ACTION_OPEN_APP -> openOurApp(appContext)
        }
    }

    private fun openOurApp(context: Context) {
        runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: return
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}