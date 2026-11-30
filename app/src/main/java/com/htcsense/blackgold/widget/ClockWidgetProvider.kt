package com.htcsense.blackgold.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Log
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
 *  1. [paintInstant] - synchronous: the last in-memory reading (or defaults)
 *     with each widget's current host size and flipper state.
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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach(WidgetRenderer::forgetWidget)
    }

    private fun paintInstant(context: Context, ids: IntArray) {
        runCatching {
            WidgetPusher.pushInstant(context, ids)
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
