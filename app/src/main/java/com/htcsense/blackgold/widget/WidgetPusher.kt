package com.htcsense.blackgold.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.util.DateTimeUtils
import kotlinx.coroutines.flow.first

/**
 * Pushes a resolved state to every placed widget instance.
 *
 * The provider itself stays thin; this is the shared path used by the provider,
 * the tick receiver and the boot receiver.
 */
object WidgetPusher {

    suspend fun pushAll(context: Context, settings: Settings) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = WidgetRenderer.widgetIds(appContext)
        if (ids.isEmpty()) return

        val weather = HTCApp.graph(appContext).weatherRepository.cached()
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val state = WidgetState(
                settings = settings,
                weather = weather,
                calendar = DateTimeUtils.now(),
                minWidthPx = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                minHeightPx = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
            )
            manager.updateAppWidget(id, WidgetRenderer.render(appContext, state))
        }
    }

    suspend fun pushAllWithLatestSettings(context: Context) {
        val graph = HTCApp.graph(context.applicationContext)
        pushAll(context, graph.settingsRepository.settings.first())
    }
}