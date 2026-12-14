package com.htcsense.blackgold.widget

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.DeviceInfo
import com.htcsense.blackgold.data.DeviceRepository
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.util.LocaleUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Pushes a resolved state to every placed widget instance.
 *
 * The provider itself stays thin; this is the shared path used by the provider,
 * the tick receiver and the boot receiver.
 */
object WidgetPusher {

    internal enum class WeatherRefresh { IDLE, REFRESHING, FAILED }

    private var weatherRefresh = WeatherRefresh.IDLE
    private var refreshFailureExpiresAt = 0L

    @Synchronized
    internal fun setWeatherRefresh(status: WeatherRefresh) {
        weatherRefresh = status
        if (status == WeatherRefresh.FAILED) {
            refreshFailureExpiresAt = SystemClock.elapsedRealtime() + 60_000L
        }
    }

    /**
     * Last state we actually painted, kept in memory only.
     *
     * The provider's zero-IO first frame used to hardcode defaults, so every
     * host-driven update flashed the wrong theme, the wrong 12/24 format and a
     * placeholder weather icon for as long as the refined paint took. Reusing
     * what is already in RAM keeps that frame independent of the weather cache,
     * network and location. After a process death the snapshot is empty again.
     */
    private data class Snapshot(val settings: Settings, val weather: Weather?, val device: DeviceInfo?)

    @Volatile
    private var lastSnapshot: Snapshot? = null

    val lastWeather: Weather? get() = lastSnapshot?.weather

    fun pushInstant(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        paint(context.applicationContext, ids)
    }

    suspend fun pushAll(context: Context, settings: Settings, animateMinute: Boolean = false) {
        val appContext = context.applicationContext
        val ids = WidgetRenderer.widgetIds(appContext)
        if (ids.isEmpty()) return

        val weather = HTCApp.graph(appContext).weatherRepository.cached(settings)
        // A sticky-broadcast read and one call into AlarmManagerService. Both
        // are cheap, but this path also runs from the activity on Dispatchers.Main,
        // and a binder round trip does not belong there.
        val device = withContext(Dispatchers.Default) { DeviceRepository.read(appContext) }
        val animate = animateMinute && settings.flipAnimation && ValueAnimator.areAnimatorsEnabled() &&
            appContext.getSystemService(PowerManager::class.java)?.isInteractive == true &&
            appContext.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false
        paint(appContext, ids, Snapshot(settings, weather, device), animateDigits = animate)
        // Mark only a full push so an instant frame cannot hide a dead tick chain.
        WidgetUpdater.markTick(appContext)
        if (animate) {
            delay(320L)
            // Use the latest snapshot if a weather or settings update arrived in the meantime.
            paint(appContext, ids)
        }
    }

    // Keep the per-widget flipper state and its host update in the same order.
    @Synchronized
    private fun paint(
        appContext: Context,
        ids: IntArray,
        freshSnapshot: Snapshot? = null,
        animateDigits: Boolean = false,
    ) {
        if (freshSnapshot != null) lastSnapshot = freshSnapshot
        val snapshot = lastSnapshot ?: Snapshot(Settings(), null, null)
        if (weatherRefresh == WeatherRefresh.FAILED && SystemClock.elapsedRealtime() >= refreshFailureExpiresAt) {
            weatherRefresh = WeatherRefresh.IDLE
        }
        val manager = AppWidgetManager.getInstance(appContext)
        val renderContext = LocaleUtils.localized(appContext, snapshot.settings.languageTag)
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val state = WidgetState(
                settings = snapshot.settings,
                weather = snapshot.weather,
                calendar = DateTimeUtils.now(),
                minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                minHeightDp = heightDp,
                fontScale = renderContext.resources.configuration.fontScale,
                device = snapshot.device,
                isLuxury = ModeResolver.isLuxury(appContext, id, heightDp),
            )
            manager.updateAppWidget(id, WidgetRenderer.render(renderContext, state, id, weatherRefresh, animateDigits))
        }
    }

    suspend fun pushAllWithLatestSettings(context: Context) {
        val graph = HTCApp.graph(context.applicationContext)
        pushAll(context, graph.settingsRepository.settings.first())
    }
}
