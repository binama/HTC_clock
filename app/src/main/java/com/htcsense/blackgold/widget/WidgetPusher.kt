package com.htcsense.blackgold.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.util.LocaleUtils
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

        // A placed widget is inflated by the launcher, outside any activity, so
        // the App Languages API never reaches it. Render through a Context that
        // already carries the chosen language, otherwise the widget would keep
        // showing the system locale after a language change.
        val renderContext = LocaleUtils.localized(appContext, settings.languageTag)

        val weather = HTCApp.graph(appContext).weatherRepository.cached()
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
                isLuxury = ModeResolver.isLuxury(
                    appContext,
                    id,
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                ),
            )
            manager.updateAppWidget(id, WidgetRenderer.render(renderContext, state))
        }
    }

    suspend fun pushAllWithLatestSettings(context: Context) {
        val graph = HTCApp.graph(context.applicationContext)
        pushAll(context, graph.settingsRepository.settings.first())
    }
}