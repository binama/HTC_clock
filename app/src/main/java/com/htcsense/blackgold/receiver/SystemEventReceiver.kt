package com.htcsense.blackgold.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.first
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recovers after reboot and reacts to clock-domain changes (spec section 6).
 *
 * BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED and DATE_CHANGED all invalidate the
 * scheduled alarm and the rendered digits, so each one re-arms the tick and
 * redraws.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        WidgetUpdater.scheduleNextTick(appContext)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val graph = HTCApp.graph(appContext)
                val settings = graph.settingsRepository.settings.first()
                WidgetPusher.pushAll(appContext, settings)

                // A timezone move can invalidate the cached reading, so allow an
                // immediate refetch in that case only.
                if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    graph.weatherRepository.refresh(settings, force = true)
                    WidgetPusher.pushAll(appContext, settings)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}