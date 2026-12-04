package com.htcsense.blackgold

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.htcsense.blackgold.data.WeatherSource
import com.htcsense.blackgold.widget.WidgetPusher
import kotlinx.coroutines.flow.first

/**
 * Periodic weather refresh (spec section 7).
 *
 * Runs only on a connected network, every 30 minutes. After a successful fetch
 * the widgets are repainted so the new reading appears without waiting for the
 * next minute tick.
 */
class WeatherRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as HTCApp
        val settings = app.settingsRepository.settings.first()
        if (settings.weatherSource == WeatherSource.MET_NORWAY) return Result.success()
        val before = app.weatherRepository.cached(settings)

        // refresh() keeps the old reading on failure, so compare timestamps to
        // decide whether the attempt actually reached the network.
        val after = app.weatherRepository.refresh(settings, force = true)
            ?: return Result.retry()

        return if (after.fetchedAt != before?.fetchedAt) {
            WidgetPusher.pushAllWithLatestSettings(applicationContext)
            Result.success()
        } else {
            Result.retry()
        }
    }
}
