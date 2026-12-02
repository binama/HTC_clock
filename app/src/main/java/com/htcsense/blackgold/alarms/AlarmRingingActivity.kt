package com.htcsense.blackgold.alarms

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.ui.AlarmRingingSurface
import com.htcsense.blackgold.ui.BlackGoldTheme
import com.htcsense.blackgold.ui.materialFor
import java.util.Calendar

/**
 * The alarm shown over the lock screen: scheduled time and Dismiss / Snooze.
 * It does not own the sound — [AlarmService] does, so the melody starts the
 * instant the alarm fires rather than only when this screen appears. The
 * activity is the control surface; its buttons stop the service.
 *
 * It reads nothing but the [AlarmFirePayload] it was handed. The record behind
 * a one-shot is normally gone by the time this runs, and the previous version
 * took that to mean there was nothing to show: no label, and the wall clock
 * where the scheduled time should have been.
 *
 * Android will not bring this up over an unlocked screen, and it should not try
 * to: that case is covered by the notification, and by the same surface drawn
 * inside [com.htcsense.blackgold.MainActivity].
 */
class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val payload = AlarmFirePayload.read(intent) ?: run {
            android.util.Log.w("AlarmFire", "ringing screen started without a snapshot")
            finish()
            return
        }
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = HTCApp.graph(this)

        // The service owns the sound; nudge it in case the receiver's foreground
        // start was refused and we are the only thing that can bring the alarm up.
        runCatching {
            startForegroundService(
                payload.writeInto(
                    Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_START),
                ),
            )
        }

        setContent {
            val settings by app.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = Settings())
            BlackGoldTheme(theme = settings.theme) {
                // The same day/night decision the four app screens make, so an
                // alarm at 06:30 in November is not lit like one at noon.
                val readings by app.weatherRepository.readings.collectAsStateWithLifecycle()
                val weather = readings[settings.weatherSource]?.takeIf { it.matchesLocation(settings) }
                val night = settings.dayNight.isNight(
                    nowMs = Calendar.getInstance().timeInMillis,
                    sunriseAt = weather?.sunriseAt,
                    sunsetAt = weather?.sunsetAt,
                )
                val m = remember(settings.theme, night) { materialFor(settings.theme, night) }

                AlarmRingingSurface(
                    material = m,
                    payload = payload,
                    showLabel = false,
                    use24Hour = settings.use24Hour,
                    onStop = { stop() },
                    onSnooze = { snooze(payload) },
                    modifier = Modifier,
                )
            }
        }
    }

    private fun stop() {
        runCatching {
            startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
        }
        finish()
    }

    private fun snooze(payload: AlarmFirePayload) {
        runCatching {
            startService(
                payload.writeInto(
                    Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_SNOOZE),
                ),
            )
        }
        finish()
    }

    companion object {
        const val ACTION_RING = "com.htcsense.blackgold.alarm.RING"
    }
}
