package com.htcsense.blackgold.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.htcsense.blackgold.MainActivity
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.design.ClockAssets
import com.htcsense.blackgold.receiver.WidgetClickReceiver
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.weather.WeatherCodeMapper

/**
 * Turns a [WidgetState] into a RemoteViews tree.
 *
 * Pure with respect to state: it reads no clock and performs no IO, so the
 * in-app preview and the real widget can share the same inputs.
 */
object WidgetRenderer {

    const val ACTION_OPEN_CLOCK = "com.htcsense.blackgold.action.OPEN_CLOCK"
    const val ACTION_OPEN_CALENDAR = "com.htcsense.blackgold.action.OPEN_CALENDAR"
    const val ACTION_REFRESH = "com.htcsense.blackgold.action.REFRESH_WEATHER"
    const val ACTION_OPEN_APP = "com.htcsense.blackgold.action.OPEN_APP"

    fun render(context: Context, state: WidgetState): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_clock)
        try {
            populate(context, views, state)
        } catch (t: Throwable) {
            // Never let one bad value (weather, settings, formatting) leave the
            // host with an unpopulated view tree: that is what makes HyperOS
            // report "unable to load widget".
            android.util.Log.e(TAG, "render failed, keeping default content", t)
            runCatching {
                views.setTextViewText(R.id.temp_text, context.getString(R.string.widget_no_weather))
                views.setTextViewText(R.id.updated_text, "")
            }
        }
        return views
    }

    private fun populate(context: Context, views: RemoteViews, state: WidgetState) {
        val s = state.settings

        // Background opacity: RemoteViews has no setAlpha, so swap drawable variants.
        val bg = when (s.backgroundVariant) {
            0 -> R.drawable.widget_bg_p0
            25 -> R.drawable.widget_bg_p25
            50 -> R.drawable.widget_bg_p50
            75 -> R.drawable.widget_bg_p75
            else -> R.drawable.widget_bg_p100
        }
        views.setImageViewResource(R.id.widget_bg, bg)

        val digits = DateTimeUtils.timeDigits(state.calendar, s.use24Hour)
        views.setImageViewResource(R.id.digit_h_tens, ClockAssets.digit(s.theme, digits.hourTens))
        views.setImageViewResource(R.id.digit_h_ones, ClockAssets.digit(s.theme, digits.hourOnes))
        views.setImageViewResource(R.id.digit_m_tens, ClockAssets.digit(s.theme, digits.minuteTens))
        views.setImageViewResource(R.id.digit_m_ones, ClockAssets.digit(s.theme, digits.minuteOnes))

        views.setTextViewText(R.id.date_text, DateTimeUtils.dateLine(state.calendar))
        views.setViewVisibility(R.id.date_text, if (state.showDate) View.VISIBLE else View.GONE)

        val city = state.weather?.cityName?.takeIf { it.isNotBlank() }
            ?: s.city?.shortName.orEmpty()
        views.setTextViewText(R.id.city_text, city)
        views.setViewVisibility(
            R.id.city_text,
            if (state.showCity && city.isNotBlank()) View.VISIBLE else View.GONE,
        )

        renderWeather(context, views, state)
        views.setTextViewText(R.id.updated_text, updatedLabel(context, state.weather))

        attachClicks(context, views)
    }

    private fun renderWeather(context: Context, views: RemoteViews, state: WidgetState) {
        val s = state.settings
        val w = state.weather
        if (w == null) {
            views.setImageViewResource(R.id.weather_icon, R.drawable.ic_partly)
            views.setTextViewText(R.id.temp_text, context.getString(R.string.widget_no_weather))
            views.setTextViewText(R.id.highlow_text, "")
            views.setTextViewText(R.id.desc_text, "")
            views.setViewVisibility(R.id.highlow_text, View.GONE)
            views.setViewVisibility(R.id.desc_text, View.GONE)
            return
        }

        val style = WeatherCodeMapper.style(w.weatherCode, w.isDay)
        views.setImageViewResource(R.id.weather_icon, style.iconRes)
        views.setTextViewText(
            R.id.temp_text,
            context.getString(R.string.temp_value, s.temperature(w.temperatureC)),
        )

        val highLow = buildList {
            w.highC?.let { add(context.getString(R.string.high_value, s.temperature(it))) }
            w.lowC?.let { add(context.getString(R.string.low_value, s.temperature(it))) }
        }.joinToString("   ")
        views.setTextViewText(R.id.highlow_text, highLow)
        views.setViewVisibility(R.id.highlow_text, if (state.showHighLow) View.VISIBLE else View.GONE)

        views.setTextViewText(R.id.desc_text, style.description)
        views.setViewVisibility(R.id.desc_text, if (state.showDescription) View.VISIBLE else View.GONE)
    }

    private fun attachClicks(context: Context, views: RemoteViews) {
        val clock = broadcast(context, ACTION_OPEN_CLOCK)
        views.setOnClickPendingIntent(R.id.card_hours, clock)
        views.setOnClickPendingIntent(R.id.card_minutes, clock)

        views.setOnClickPendingIntent(R.id.date_group, broadcast(context, ACTION_OPEN_CALENDAR))
        views.setOnClickPendingIntent(R.id.weather_icon, activityIntent(context))
        views.setOnClickPendingIntent(R.id.temp_text, activityIntent(context))
        views.setOnClickPendingIntent(R.id.updated_text, broadcast(context, ACTION_REFRESH))
    }

    private fun broadcast(context: Context, action: String): PendingIntent {
        val intent = Intent(context, WidgetClickReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun activityIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_APP)
        return PendingIntent.getActivity(
            context,
            ACTION_OPEN_APP.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** "Updated 14:32", an offline note, or "" which collapses the row. */
    private fun updatedLabel(context: Context, weather: Weather?): String {
        if (weather == null) return ""
        if (weather.isStale) return context.getString(R.string.widget_stale)
        val time = DateFormat.getTimeFormat(context).format(weather.fetchedAt)
        return context.getString(R.string.widget_updated_at, time)
    }

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))

    private const val TAG = "WidgetRenderer"
}