package com.htcsense.blackgold.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.DeviceRepository
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.util.LocaleUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Pushes a resolved state to every placed widget instance.
 *
 * The provider itself stays thin; this is the shared path used by the provider,
 * the tick receiver and the boot receiver.
 */
object WidgetPusher {

    /**
     * Last state we actually painted, kept in memory only.
     *
     * The provider's zero-IO first frame used to hardcode defaults, so every
     * host-driven update flashed the wrong theme, the wrong 12/24 format and a
     * placeholder weather icon for as long as the refined paint took. Reusing
     * what is already in RAM keeps that frame free of disk, network and
     * location, and after a process death it is simply empty again - which is
     * exactly when defaults are the right answer.
     */
    @Volatile
    var lastSettings: Settings? = null
        private set

    @Volatile
    var lastWeather: Weather? = null
        private set

    suspend fun pushAll(context: Context, settings: Settings) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = WidgetRenderer.widgetIds(appContext)
        if (ids.isEmpty()) return

        // A placed widget is inflated by the launcher, outside any activity, so
        // the App Languages API never reaches it. Render through a Context that
        // already carries the chosen language, otherwise the widget would keep
        // showing the system locale after a language change.
        val renderContext = LocaleUtils.localized(appContext, settings.languageTag)

        val weather = HTCApp.graph(appContext).weatherRepository.cached()
        // A sticky-broadcast read and one call into AlarmManagerService. Both
        // are cheap, but this path also runs from the activity on Dispatchers.Main,
        // and a binder round trip does not belong there.
        val device = withContext(Dispatchers.Default) { DeviceRepository.read(appContext) }
        lastSettings = settings
        lastWeather = weather
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val state = WidgetState(
                settings = settings,
                weather = weather,
                calendar = DateTimeUtils.now(),
                minWidthPx = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                minHeightPx = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                // OPTION_APPWIDGET_MIN_HEIGHT is already in dp, which is what
                // ModeResolver expects.
                device = device,
                isLuxury = ModeResolver.isLuxury(
                    appContext,
                    id,
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                ),
            )
            manager.updateAppWidget(id, WidgetRenderer.render(renderContext, state, id))
        }
        // Single shared paint path, so this is the one honest place to record
        // that the digits really were redrawn (WidgetUpdater uses it to tell a
        // fresh tick from a dead chain).
        WidgetUpdater.markTick(appContext)
    }

    suspend fun pushAllWithLatestSettings(context: Context) {
        val graph = HTCApp.graph(context.applicationContext)
        pushAll(context, graph.settingsRepository.settings.first())
    }
}