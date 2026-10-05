package com.htcsense.blackgold.theme.searchwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.htcsense.blackgold.theme.R

/**
 * Black & Gold search widget.
 *
 * Deliberately a launcher entry point, not a search engine. Tapping opens the
 * system search: choosing a provider, keeping history and handling the privacy
 * consequences are a separate product decision, and quietly shipping one engine
 * would be worse than not shipping search at all.
 *
 * The RemoteViews subset is the same one the frozen clock widget had to settle:
 * only FrameLayout / LinearLayout / ImageView / TextView. HyperOS refuses to
 * inflate a widget containing a bare `<View>`, which cost a full iteration on
 * the clock side, so it is not repeated here.
 */
class SearchWidgetProvider : AppWidgetProvider() {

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
        /**
         * Resolves the system's own search activity.
         *
         * `ACTION_WEB_SEARCH` is the documented way for an app to hand off to
         * whatever the user has configured, so no search provider is hard-coded.
         * Verified on the target device: it resolves to the installed search
         * app, and - importantly - it must NOT carry a data URI, because adding
         * one makes the intent unresolvable there.
         *
         * FLAG_IMMUTABLE is required from API 31 and harmless below it.
         */
        private fun searchIntent(context: Context): PendingIntent {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).addCategory(Intent.CATEGORY_DEFAULT)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 0, intent, flags)
        }

        /**
         * The widget is static, so every instance gets the same three views.
         * Built in one place: an earlier draft had [onUpdate] and [refresh] each
         * wire their own click handlers, which is how the two drift apart.
         */
        private fun buildViewsOnce(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_search)
            val pending = searchIntent(context)
            views.setOnClickPendingIntent(R.id.search_root, pending)
            views.setOnClickPendingIntent(R.id.search_hint, pending)
            views.setOnClickPendingIntent(R.id.search_icon, pending)
            return views
        }

        /** Push the current look to every placed instance. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, SearchWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return

            ids.forEach { manager.updateAppWidget(it, buildViewsOnce(context)) }
        }
    }
}
