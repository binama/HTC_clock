package com.htcsense.blackgold

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.htcsense.blackgold.data.AlarmRepository
import com.htcsense.blackgold.data.EventRepository
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.data.WeatherRepository
import com.htcsense.blackgold.receiver.SystemEventReceiver
import com.htcsense.blackgold.util.NetworkModule
import java.util.concurrent.TimeUnit

/**
 * Tiny manual dependency graph.
 *
 * Deliberately not Hilt: the app has three long-lived collaborators, and adding
 * a DI framework here would cost more than it returns.
 */
class HTCApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var weatherRepository: WeatherRepository
        private set

    lateinit var alarmRepository: AlarmRepository
        private set

    lateinit var eventRepository: EventRepository
        private set

    override fun onCreate() {
        super.onCreate()
        graph = this
        // An unguarded throw here used to take the whole process down, which is
        // worse than a broken weather feed: no receiver in this process runs, so
        // the clock stops rather than just going stale.
        runCatching { NetworkModule.init(this) }
            .onFailure { Log.e(TAG, "network init failed; the clock paints from cache", it) }
        settingsRepository = SettingsRepository(this)
        weatherRepository = WeatherRepository(this)
        alarmRepository = AlarmRepository(this)
        eventRepository = EventRepository(this)
        ContextCompat.registerReceiver(
            this, SystemEventReceiver(), IntentFilter(Intent.ACTION_SCREEN_ON),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        runCatching { scheduleWeatherWorker() }
            .onFailure { Log.w(TAG, "weather worker not scheduled", it) }
    }

    /**
     * WorkManager handles only the 30-minute weather refresh - the one job that
     * is genuinely periodic and tolerant of being delayed. Minute ticks stay on
     * AlarmManager, which is exact; WorkManager's minimum period is 15 minutes
     * and it explicitly is not meant for precise timing.
     */
    private fun scheduleWeatherWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<WeatherRefreshWorker>(
            WeatherRepository.DEFAULT_INTERVAL_MS, TimeUnit.MILLISECONDS,
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        private const val TAG = "HTCApp"
        private const val WORK_NAME = "weather_refresh"

        @Volatile
        private var graph: HTCApp? = null

        /** Receivers get the Application instance through this accessor. */
        fun graph(context: Context): HTCApp =
            graph ?: (context.applicationContext as HTCApp).also { graph = it }
    }
}
