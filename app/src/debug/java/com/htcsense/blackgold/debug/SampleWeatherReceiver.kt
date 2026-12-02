package com.htcsense.blackgold.debug

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.htcsense.blackgold.data.HourPoint
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.widget.ClockWidgetProvider
import com.htcsense.blackgold.widget.ModeResolver
import com.htcsense.blackgold.widget.WidgetRenderer
import com.htcsense.blackgold.widget.WidgetState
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
 * Three samples, because three states are unreachable from the live feed on
 * demand: the day weather, the night weather (the night icons only exist while
 * the sun is down) and 12-hour mode (the phone under test is set to 24-hour, so
 * the AM/PM marker would never be exercised otherwise).
 *
 * Nothing here changes production behaviour: the release build has no receiver
 * for these actions and the real widget keeps reading its own repository.
 */
class SampleWeatherReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val weather = when (action) {
            ACTION_SAMPLE, ACTION_SAMPLE_12H -> DAY_SAMPLE
            ACTION_SAMPLE_NIGHT -> NIGHT_SAMPLE
            ACTION_CLEAR -> null
            else -> return
        }
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        val settings = if (action == ACTION_SAMPLE_12H) TWELVE_HOUR_SETTINGS else Settings()

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val state = WidgetState(
                settings = settings,
                weather = weather,
                calendar = Calendar.getInstance(),
                minWidthDp = minWidth,
                minHeightDp = minHeight,
                fontScale = context.resources.configuration.fontScale,
                isLuxury = ModeResolver.isLuxury(context, id, minHeight),
            )
            manager.updateAppWidget(id, WidgetRenderer.render(context, state, id))
        }
    }

    private companion object {
        const val ACTION_CLEAR = "com.htcsense.blackgold.debug.CLEAR_SAMPLE"
        const val ACTION_SAMPLE = "com.htcsense.blackgold.debug.SAMPLE_WEATHER"
        const val ACTION_SAMPLE_NIGHT = "com.htcsense.blackgold.debug.SAMPLE_WEATHER_NIGHT"
        const val ACTION_SAMPLE_12H = "com.htcsense.blackgold.debug.SAMPLE_WEATHER_12H"

        /** WMO 0 = clear sky, WMO 2 = partly cloudy. */
        const val WMO_CLEAR = 0
        const val WMO_PARTLY_CLOUDY = 2

        val DAY_SAMPLE = Weather(
            temperatureC = 24.0,
            weatherCode = WMO_PARTLY_CLOUDY,
            isDay = true,
            highC = 29.0,
            lowC = 17.0,
            cityName = "БИШКЕК",
            fetchedAt = System.currentTimeMillis(),
            // Bishkek in mid-April, so the row is judged with real-looking times
            // rather than a placeholder the eye cannot measure against.
            sunriseAt = today(6, 12),
            sunsetAt = today(19, 45),
            hourly = hours(isDay = true),
        )

        /** Same numbers, sun down: the night icon is the only thing that should move. */
        val NIGHT_SAMPLE = DAY_SAMPLE.copy(
            weatherCode = WMO_CLEAR,
            isDay = false,
            hourly = hours(isDay = false),
        )

        val TWELVE_HOUR_SETTINGS = Settings(use24Hour = false)

        /** Today at a wall-clock time, in the zone the widget renders in. */
        private fun today(hour: Int, minute: Int): Long =
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        /**
         * The next [WidgetState.HOURLY_SLOTS] whole hours, cooling one degree an
         * hour: enough of the live shape to judge the row's width and type
         * without a response, and exactly the count the layout has slots for.
         */
        private fun hours(isDay: Boolean): List<HourPoint> {
            val hour = Calendar.getInstance().apply {
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.HOUR_OF_DAY, 1)
            }
            return (0 until WidgetState.HOURLY_SLOTS).map {
                hour.add(Calendar.HOUR_OF_DAY, if (it == 0) 0 else 1)
                HourPoint(
                    at = hour.timeInMillis,
                    temperatureC = 24.0 - it,
                    weatherCode = if (it < 2) WMO_PARTLY_CLOUDY else WMO_CLEAR,
                    isDay = isDay,
                )
            }
        }
    }
}