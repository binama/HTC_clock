package com.htcsense.blackgold.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetPusher.WeatherRefresh
import com.htcsense.blackgold.widget.WidgetUpdater
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fires once per minute from AlarmManager (see WidgetUpdater).
 *
 * Each fire re-arms the next tick and redraws every placed widget. No service,
 * no wakelock: the process runs for a few milliseconds and then stops.
 *
 * The digits are painted before the weather is touched. The previous order put
 * a full network round-trip in front of the clock - with an empty weather cache
 * that is connect 8 s + read 8 s + callTimeout 15 s, plus a geocoder lookup and a
 * second request when automatic location is on - so every minute the numbers
 * landed seconds late, and a process killed mid-broadcast lost that minute.
 */
class TimeTickReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val manualRefresh = intent.action == ACTION_REFRESH_WEATHER

        // Re-arm first so a failure below can never stop the clock.
        WidgetUpdater.scheduleNextTick(appContext)
        if (manualRefresh && !manualRefreshInFlight.compareAndSet(false, true)) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            var manualRefreshSucceeded = false
            // Resolving the graph used to sit outside this block, where a throw
            // skipped pendingResult.finish() and leaked the broadcast.
            try {
                val graph = HTCApp.graph(appContext)
                val settings = graph.settingsRepository.settings.first()
                val repository = graph.weatherRepository
                val previous = if (manualRefresh) repository.cached(settings) else null
                if (manualRefresh) WidgetPusher.setWeatherRefresh(WeatherRefresh.REFRESHING)

                // 1. the clock, from the cached weather reading only - no network.
                WidgetPusher.pushAll(appContext, settings, animateMinute = !manualRefresh)

                // 2. then, and only then, an opportunistic refresh. Bounded, so a
                //    hanging request cannot hold the broadcast past the window in
                //    which HyperOS is willing to keep us alive.
                val budgetMs = if (manualRefresh) MANUAL_REFRESH_BUDGET_MS else TICK_REFRESH_BUDGET_MS
                val fresh = withTimeoutOrNull(budgetMs) {
                    if (manualRefresh) {
                        repository.refresh(settings, force = true, userActive = true)
                    } else {
                        repository.refreshIfStale(settings)
                    }
                }
                if (manualRefresh) {
                    // On failure the repository returns the cached reading, if one exists.
                    manualRefreshSucceeded = fresh != null && fresh !== previous
                } else if (fresh != null && fresh.fetchedAt != WidgetPusher.lastWeather?.fetchedAt) {
                    WidgetPusher.pushAllWithLatestSettings(appContext)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "tick failed, keeping the last painted frame", t)
            } finally {
                try {
                    if (manualRefresh) {
                        WidgetPusher.setWeatherRefresh(
                            if (manualRefreshSucceeded) WeatherRefresh.IDLE else WeatherRefresh.FAILED,
                        )
                        WidgetPusher.pushAllWithLatestSettings(appContext)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "could not repaint after manual weather refresh", e)
                } finally {
                    if (manualRefresh) manualRefreshInFlight.set(false)
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.htcsense.blackgold.action.TICK"
        const val ACTION_REFRESH_WEATHER = "com.htcsense.blackgold.action.REFRESH_WEATHER"

        private const val TAG = "TimeTickReceiver"
        private val manualRefreshInFlight = AtomicBoolean()

        /** A minute tick may not spend long on the network; the user is waiting on digits. */
        private const val TICK_REFRESH_BUDGET_MS = 3_000L

        /** A tap on the footer is an explicit request, so it may wait longer. */
        private const val MANUAL_REFRESH_BUDGET_MS = 12_000L
    }
}
