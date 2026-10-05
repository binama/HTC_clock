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
 * Fires once per minute from AlarmManager (see WidgetUpdater).
 *
 * Each fire re-arms the next tick and redraws every placed widget. No service,
 * no wakelock: the process runs for a few milliseconds and then stops.
 *
 * Tapping the widget footer sends REFRESH_WEATHER, which forces an immediate
 * fetch instead of waiting for the 30-minute cadence.
 */
class TimeTickReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val manualRefresh = intent.action == ACTION_REFRESH_WEATHER

        // Re-arm first so a failure below can never stop the clock.
        WidgetUpdater.scheduleNextTick(appContext)

        val pendingResult = goAsync()
        val graph = HTCApp.graph(appContext)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val settings = graph.settingsRepository.settings.first()
                if (manualRefresh) {
                    graph.weatherRepository.refresh(settings, force = true)
                } else {
                    // Opportunistic: no network at all unless the cache is old.
                    graph.weatherRepository.refreshIfStale(settings)
                }
                WidgetPusher.pushAll(appContext, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.htcsense.blackgold.action.TICK"
        const val ACTION_REFRESH_WEATHER = "com.htcsense.blackgold.action.REFRESH_WEATHER"
    }
}