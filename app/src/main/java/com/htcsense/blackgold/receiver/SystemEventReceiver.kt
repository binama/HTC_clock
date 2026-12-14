package com.htcsense.blackgold.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.flow.first
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recovers after reboot and reacts to clock-domain changes (spec section 6).
 *
 * It doubles as the watchdog for the minute chain. The tick alarm is the only
 * thing that moves the digits, and the device drops it: a force-stop, a swipe
 * out of recents, or a Doze-deferred delivery can end the chain for good. Every
 * wake-up source that can actually reach a manifest receiver - boot, an app
 * update, an unlock, a clock-domain change, a host update - therefore checks
 * [WidgetUpdater.chainGapMs] and re-arms plus repaints when the digits have
 * been lying for longer than a minute and a half.
 *
 * SCREEN_ON is registered by the live application. It and USER_PRESENT send
 * a complete cached frame even if the minute chain is healthy.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        // A synchronous read on the main thread, before goAsync(): the tick stamp
        // lives in its own one-key file, so this is a few hundred bytes and it is
        // the only way to decide whether the wake-up is worth any work at all.
        val gapMs = WidgetUpdater.chainGapMs(appContext)
        // INFO, not DEBUG: this line is the only field evidence of which wake-up
        // sources the device actually delivers, and a debug build's D-level output
        // was not reachable through this launcher's log at all.
        Log.i(TAG, "wake action=${intent.action} gap=${gapMs / 1000}s")

        // The alarm is rescheduled on every entry point: a time or timezone jump
        // moves the next boundary, and a boot or an update dropped the old one.
        WidgetUpdater.scheduleNextTick(appContext)

        val screenWake = intent.action == Intent.ACTION_SCREEN_ON || intent.action == Intent.ACTION_USER_PRESENT
        if (!screenWake) {
            runCatching {
                HTCApp.graph(appContext).alarmRepository.restoreSchedule(
                    dropOverdueSnoozes = intent.action == Intent.ACTION_BOOT_COMPLETED ||
                        intent.action == Intent.ACTION_MY_PACKAGE_REPLACED,
                )
            }.onFailure { Log.w(TAG, "alarm reschedule failed", it) }
            CalendarReminders.refresh(appContext)
        }

        val digitsAreWrong = when (intent.action) {
            // ACTION_TIME_CHANGED is the constant for the "android.intent.action.TIME_SET"
            // broadcast: the user moved the clock by hand, so the digits are wrong
            // from this instant whatever the last paint stamp says.
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_BOOT_COMPLETED,
            -> true

            else -> screenWake || gapMs > WidgetUpdater.STALE_MS
        }
        if (!digitsAreWrong) return

        if (gapMs > WidgetUpdater.STALE_MS) {
            Log.i(TAG, "healing a dead tick chain after ${gapMs / 1000}s via ${intent.action}")
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val graph = HTCApp.graph(appContext)
                val settings = graph.settingsRepository.settings.first()
                WidgetPusher.pushAll(appContext, settings)

                // A timezone move can invalidate the cached reading, so allow an
                // immediate refetch in that case only.
                if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    graph.weatherRepository.refresh(settings, force = true)
                    WidgetPusher.pushAllWithLatestSettings(appContext)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "recovery paint failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "SystemEventReceiver"
    }
}
