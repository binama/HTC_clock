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

    private fun repaint(context: Context, ids: IntArray) {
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

        private fun searchIntent(context: Context): PendingIntent {
            val intent = Intent(context, AppSearchActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 100, intent, flags)
        }

        private fun voiceIntent(context: Context): PendingIntent {
            val pkg = "com.google.android.googlequicksearchbox"
            val intent = Intent("android.speech.action.VOICE_SEARCH_HANDS_FREE").apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                val alt = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage(pkg)
                    putExtra("android.intent.extra.SPEECH_INPUT", true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (alt.resolveActivity(context.packageManager) != null) {
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    return PendingIntent.getActivity(context, 101, alt, flags)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 101, intent, flags)
        }

        private fun lensIntent(context: Context): PendingIntent {
            val pkg = "com.google.android.googlequicksearchbox"
            val lens = Intent(Intent.ACTION_MAIN).apply {
                setClassName(pkg, "com.google.android.apps.search.lens.LensLauncherActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (lens.resolveActivity(context.packageManager) != null) {
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                return PendingIntent.getActivity(context, 102, lens, flags)
            }
            val view = Intent(Intent.ACTION_VIEW, Uri.parse("googlelens://lens")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (view.resolveActivity(context.packageManager) != null) {
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                return PendingIntent.getActivity(context, 102, view, flags)
            }
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 102, fallback, flags)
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
            views.setInt(R.id.search_lens, "setColorFilter", tint)
            views.setInt(R.id.search_ai, "setColorFilter", tint)
            views.setOnClickPendingIntent(R.id.search_root, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_hint, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_icon, searchIntent(context))
            views.setOnClickPendingIntent(R.id.search_mic, voiceIntent(context))
            views.setOnClickPendingIntent(R.id.search_lens, lensIntent(context))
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
