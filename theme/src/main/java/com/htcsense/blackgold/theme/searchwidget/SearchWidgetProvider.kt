package com.htcsense.blackgold.theme.searchwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.Toast
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.LauncherSupport
import org.json.JSONObject

import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Build

class SearchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == LauncherSupport.ACTION_ICON_PACK) {
            refresh(context)
            super.onReceive(context, intent)
            return
        }
        if (intent.action == ACTION_CLOCK_PROFILE_CHANGED) {
            refresh(context)
            super.onReceive(context, intent)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    private fun buildViews(context: Context): RemoteViews = buildViewsOnce(context)

    companion object {
        private const val ACTION_CLOCK_PROFILE_CHANGED = "com.htcsense.blackgold.action.CLOCK_PROFILE_CHANGED"
        private const val ACTION_VOICE = "com.htcsense.blackgold.theme.ACTION_SEARCH_VOICE"
        private const val ACTION_LENS = "com.htcsense.blackgold.theme.ACTION_SEARCH_LENS"
        private const val ACTION_AI = "com.htcsense.blackgold.theme.ACTION_SEARCH_AI"

        private fun searchIntent(context: Context): PendingIntent {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).addCategory(Intent.CATEGORY_DEFAULT)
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

        private fun readClockTheme(context: Context): Pair<String?, Boolean> {
            return try {
                val uri = Uri.parse("content://com.htcsense.blackgold.profile/settings")
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (!it.moveToFirst()) return Pair(null, false)
                    val idx = it.getColumnIndex("json")
                    if (idx < 0 || idx >= it.columnCount) return Pair(null, false)
                    val jsonStr = it.getString(idx) ?: return Pair(null, false)
                    val json = JSONObject(jsonStr)
                    val theme = if (json.isNull("digitSet")) null else json.optString("digitSet", null)
                    val dayNight = json.optString("dayNight", "day")
                    Pair(theme, dayNight == "night")
                } ?: Pair(null, false)
            } catch (_: Exception) {
                Pair(null, false)
            }
        }

        private fun pillFor(theme: String?, night: Boolean): Int = when (theme) {
            "platinum" -> if (night) R.drawable.search_pill_platinum_night else R.drawable.search_pill_platinum
            "carbon", "amoled" -> if (night) R.drawable.search_pill_carbon_night else R.drawable.search_pill_carbon
            "luxury", "classic" -> if (night) R.drawable.search_pill_gold_night else R.drawable.search_pill_gold
            else -> if (night) R.drawable.search_pill_gold_night else R.drawable.search_pill_gold
        }

        private fun iconTintFor(theme: String?): Int = when (theme) {
            "platinum" -> 0xFFB8C4D4.toInt()
            "carbon", "amoled" -> 0xFFB4BCC8.toInt()
            "luxury", "classic" -> 0xFFE8C46A.toInt()
            else -> 0xFFE8C46A.toInt()
        }

        private fun buildViewsOnce(context: Context): RemoteViews {
            val (theme, night) = readClockTheme(context)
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

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SearchWidgetProvider::class.java))
            if (ids.isEmpty()) return
            ids.forEach { manager.updateAppWidget(it, buildViewsOnce(context)) }
        }
    }
}
