package com.htcsense.blackgold.alarms

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.ui.BlackGoldTheme
import com.htcsense.blackgold.ui.LocalAppColors
import java.time.LocalTime

/**
 * The full-screen alarm UI: big time, label, and Dismiss / Snooze. It does not
 * own the sound — [AlarmService] does, so the melody starts the instant the
 * alarm fires rather than only when this screen appears. The activity is the
 * control surface; its buttons stop the service.
 */
class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = HTCApp.graph(this)
        val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val alarm = app.alarmRepository.current().firstOrNull { it.id == id }

        // The service owns the sound; nudge it in case the receiver's foreground
        // start was refused and we are the only thing that can bring the alarm up.
        runCatching {
            startForegroundService(
                Intent(this, AlarmService::class.java)
                    .setAction(AlarmService.ACTION_START)
                    .putExtra(AlarmService.EXTRA_ALARM_ID, id),
            )
        }

        setContent {
            val settings by app.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = Settings())
            BlackGoldTheme(theme = settings.theme) {
                val c = LocalAppColors.current
                val hour = alarm?.hour ?: LocalTime.now().hour
                val minute = alarm?.minute ?: LocalTime.now().minute
                val label = alarm?.label.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(c.background)
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        String.format("%02d:%02d", hour, minute),
                        fontSize = 84.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent,
                    )
                    if (label.isNotBlank()) {
                        Text(label, color = c.textSecondary, fontSize = 18.sp)
                    }
                    Spacer(Modifier.height(48.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(
                            onClick = { snooze(id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.surface,
                                contentColor = c.textPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(getString(R.string.alarm_snooze)) }
                        Button(
                            onClick = { dismiss() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.accent,
                                contentColor = c.onAccent,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(getString(R.string.alarm_dismiss), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    private fun dismiss() {
        runCatching {
            startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
        }
        finish()
    }

    private fun snooze(id: Long) {
        runCatching {
            startService(
                Intent(this, AlarmService::class.java)
                    .setAction(AlarmService.ACTION_SNOOZE)
                    .putExtra(AlarmService.EXTRA_ALARM_ID, id),
            )
        }
        finish()
    }

    companion object {
        const val ACTION_RING = "com.htcsense.blackgold.alarm.RING"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val SNOOZE_MS = 10 * 60 * 1000L
    }
}
