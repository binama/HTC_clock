package com.htcsense.blackgold.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.htcsense.blackgold.data.DayNightMode
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.searchwidget.AppSearchActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SearchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            repaint(context, null)
        } else {
            super.onReceive(context, intent)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        repaint(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) = repaint(context, intArrayOf(appWidgetId))

    private fun repaint(context: Context, ids: IntArray?) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(context.applicationContext, ids)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        private val refreshLock = Mutex()

        private fun searchIntent(context: Context, voice: Boolean = false): PendingIntent {
            val intent = Intent(context, AppSearchActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (voice) {
                // An action distinguishes this from the text search, including cached widget intents.
                intent.action = AppSearchActivity.ACTION_VOICE_SEARCH
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, if (voice) 104 else 100, intent, flags)
        }

        private fun aiIntent(context: Context): PendingIntent {
            val pkg = "com.google.android.googlequicksearchbox"
            val ai = Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://ai_mode")).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (ai.resolveActivity(context.packageManager) != null) {
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                return PendingIntent.getActivity(context, 103, ai, flags)
            }
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/ai")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 103, web, flags)
        }

        private fun pillFor(theme: WidgetTheme, night: Boolean): Int = when (theme) {
            WidgetTheme.PLATINUM -> if (night) R.drawable.search_pill_platinum_night else R.drawable.search_pill_platinum
            WidgetTheme.CARBON, WidgetTheme.AMOLED -> if (night) R.drawable.search_pill_carbon_night else R.drawable.search_pill_carbon
            WidgetTheme.LUXURY, WidgetTheme.CLASSIC -> if (night) R.drawable.search_pill_gold_night else R.drawable.search_pill_gold
        }

        private fun iconTintFor(theme: WidgetTheme): Int = when (theme) {
            WidgetTheme.PLATINUM -> 0xFFB8C4D4.toInt()
            WidgetTheme.CARBON, WidgetTheme.AMOLED -> 0xFFB4BCC8.toInt()
            WidgetTheme.LUXURY, WidgetTheme.CLASSIC -> 0xFFE8C46A.toInt()
        }

        private fun buildViews(context: Context, theme: WidgetTheme, night: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_search)
            views.setInt(R.id.search_root, "setBackgroundResource", pillFor(theme, night))
            val tint = iconTintFor(theme)
            views.setInt(R.id.search_icon, "setColorFilter", tint)
            views.setInt(R.id.search_mic, "setColorFilter", tint)
            views.setInt(R.id.search_ai, "setColorFilter", tint)
            views.setOnClickPendingIntent(R.id.search_root, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_hint, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_icon, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_mic, searchIntent(context, voice = true))
            views.setOnClickPendingIntent(R.id.search_ai, aiIntent(context))
            return views
        }

        suspend fun refresh(context: Context, widgetIds: IntArray? = null): Unit = withContext(Dispatchers.IO) {
            refreshLock.withLock {
                val manager = AppWidgetManager.getInstance(context)
                val ids = widgetIds ?: manager.getAppWidgetIds(ComponentName(context, SearchWidgetProvider::class.java))
                if (ids.isEmpty()) return@withLock

                try {
                    val settings = SettingsRepository(context).settings.first()
                    manager.updateAppWidget(ids, buildViews(context, settings.theme, settings.dayNight == DayNightMode.NIGHT))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SearchWidgetProvider", "Could not refresh the search widget", e)
                }
            }
        }
    }
}
