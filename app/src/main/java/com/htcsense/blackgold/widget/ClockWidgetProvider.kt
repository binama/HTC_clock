package com.htcsense.blackgold.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home screen widget provider (spec section 14).
 *
 * The order of operations matters here. An earlier version rendered only from a
 * coroutine that read DataStore off the disk, so the host inflated the layout,
 * saw a widget with empty text, and eventually reported "unable to load widget".
 *
 * Now every path paints twice:
 *
 *  1. [paintInstant] - synchronous, zero IO: default settings, no weather, no
 *     network, no location. The host always gets real content immediately.
 *  2. [paintRefined] - asynchronous: real settings plus the cached weather
 *     reading. Any failure is swallowed so step 1 always stands.
 */
class ClockWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        paintInstant(context, appWidgetIds)
        paintRefined(context)
        WidgetUpdater.scheduleNextTick(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        paintInstant(context, intArrayOf(appWidgetId))
        paintRefined(context)
        // Resizing repaints but used not to re-arm, which left a healthy-looking
        // widget with no pending tick at all.
        WidgetUpdater.scheduleNextTick(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdater.scheduleNextTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdater.cancel(context)
        scope.coroutineContext[Job]?.cancel()
    }

    /**
     * Step 1. Pure CPU work: read the calendar and assemble RemoteViews.
     *
     * Deliberately touches no disk, no network and no location, so the first
     * frame the host receives is always a working clock (spec: the widget must
     * be usable before any weather exists). It paints from the last state this
     * process already pushed when there is one, and from defaults only when
     * there is nothing in memory yet.
     *
     * It does not call [WidgetUpdater.markTick] on purpose: the stamp means "a
     * full push landed", and step 2 follows immediately. Marking here would hide
     * a dead tick chain behind a paint that used in-memory settings.
     */
    private fun paintInstant(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        runCatching {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val state = WidgetState(
                settings = WidgetPusher.lastSettings ?: Settings(),
                weather = WidgetPusher.lastWeather,
                calendar = DateTimeUtils.now(),
            )
            val views = WidgetRenderer.render(appContext, state)
            manager.updateAppWidget(ids, views)
        }.onFailure { Log.e(TAG, "instant paint failed", it) }
    }

    /** Step 2. Applies real settings and the last cached weather reading. */
    private fun paintRefined(context: Context) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                WidgetPusher.pushAllWithLatestSettings(appContext)
            } catch (t: Throwable) {
                // Settings or weather must never be able to break the widget:
                // the instant paint from step 1 is already on screen.
                Log.w(TAG, "refined paint failed, keeping instant paint", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "ClockWidgetProvider"
    }
}