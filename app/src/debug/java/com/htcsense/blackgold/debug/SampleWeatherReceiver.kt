package com.htcsense.blackgold.debug

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.widget.ClockWidgetProvider
import com.htcsense.blackgold.widget.WidgetRenderer
import com.htcsense.blackgold.widget.WidgetState
import com.htcsense.blackgold.util.DateTimeUtils
import java.util.Calendar

/**
 * DEBUG ONLY - compiled into debug builds, absent from the release APK.
 *
 * Renders the widget with a filled weather sample so the layout of the weather
 * block can be judged on a real launcher: date, city, temperature, high/low and
 * a description all present simultaneously. That combination is exactly what the
 * offline fallback can never show, so without this the composition would only
 * ever be reviewed in its empty state.
 *
 * Nothing here changes production behaviour: the release build has no receiver
 * for these actions and the real widget keeps reading its own repository.
 */
class SampleWeatherReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val filled = intent.action == ACTION_SAMPLE
        val graph = context.applicationContext

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val state = WidgetState(
                settings = Settings(),
                weather = if (filled) SAMPLE else null,
                calendar = Calendar.getInstance(),
                minWidthPx = minWidth,
                minHeightPx = minHeight,
                isLuxury = minHeight >= 240,
            )
            manager.updateAppWidget(id, WidgetRenderer.render(context, state))
        }
    }

    private companion object {
        const val ACTION_SAMPLE = "com.htcsense.blackgold.debug.SAMPLE_WEATHER"

        /** WMO 2 = partly cloudy, day. */
        const val WMO_PARTLY_CLOUDY = 2

        val SAMPLE = Weather(
            temperatureC = 24.0,
            weatherCode = WMO_PARTLY_CLOUDY,
            isDay = true,
            highC = 29.0,
            lowC = 17.0,
            cityName = "БИШКЕК",
            fetchedAt = System.currentTimeMillis(),
        )
    }
}