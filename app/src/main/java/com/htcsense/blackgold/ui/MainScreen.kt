package com.htcsense.blackgold.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.htcsense.blackgold.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.data.DeviceInfo
import com.htcsense.blackgold.data.DeviceRepository
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.design.GoldPalette
import com.htcsense.blackgold.weather.WeatherCodeMapper
import java.util.Calendar

/**
 * Home screen of the app (spec section 13): a live preview of the widget, the
 * active theme, the current city and weather, and the way to add the widget.
 */
@Composable
fun MainScreen(
    settings: Settings,
    weather: Weather?,
    exactAlarmAllowed: Boolean,
    onOpenSettings: () -> Unit,
    onAddWidget: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRefresh: () -> Unit,
) {
    // Only for the preview: the real widget redraws once a minute from AlarmManager.
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            kotlinx.coroutines.delay(1_000)
        }
    }
    // The same reading the widget takes on every paint, at a rate that matches
    // how often it actually changes rather than the clock's one second.
    val context = LocalContext.current
    var device by remember { mutableStateOf<DeviceInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            device = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                DeviceRepository.read(context.applicationContext)
            }
            kotlinx.coroutines.delay(30_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(GoldPalette.AMOLED_BLACK))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Text(stringResource(R.string.main_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.main_subtitle),
            color = Color(GoldPalette.GOLD),
            fontSize = 13.sp,
            letterSpacing = 2.sp,
        )

        Spacer(Modifier.height(24.dp))

        // ---------- live widget preview ----------
        // The frame follows the tall shape the widget was measured in, not a
        // 4x2 rectangle. With the sun row and the next-hours row on, a 2.1-wide
        // frame gave the weather strip more intrinsic height than the column
        // had left, and the cards - the clock itself - were flattened to a
        // sliver. The tall layout is 1042x817 px, which is 1.27; 1.3 keeps that
        // proportion and still leaves the preview inside one screen.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.3f),
        ) {
            WidgetPreview(
                settings = settings,
                weather = weather,
                calendar = now,
                modifier = Modifier.fillMaxSize(),
                device = device,
            )
        }

        Spacer(Modifier.height(20.dp))

        InfoRow(stringResource(R.string.pref_theme), stringResource(settings.theme.labelRes))
        InfoRow(stringResource(R.string.main_label_city),
                    settings.city?.displayName
                        ?: if (settings.useAutoLocation) stringResource(R.string.main_city_automatic)
                        else stringResource(R.string.main_city_not_set))
        InfoRow(
            stringResource(R.string.main_label_weather),
            weather?.let {
                val style = WeatherCodeMapper.style(it.weatherCode, it.isDay)
                "${settings.temperature(it.temperatureC)}° · ${stringResource(style.descriptionRes)}"
            } ?: stringResource(R.string.main_no_data_yet),
        )
        InfoRow(
            stringResource(R.string.main_label_last_update),
            weather?.let { android.text.format.DateFormat.getTimeFormat(androidx.compose.ui.platform.LocalContext.current).format(it.fetchedAt) } ?: "—",
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onAddWidget,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(GoldPalette.GOLD),
                contentColor = Color(GoldPalette.AMOLED_BLACK),
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(stringResource(R.string.action_add_widget), fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
            ) { Text(stringResource(R.string.action_settings)) }

            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
            ) { Text(stringResource(R.string.action_refresh)) }
        }

        if (settings.useAutoLocation && settings.city == null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRequestLocation,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) { Text(stringResource(R.string.action_grant_location)) }
        }

        // Without the exact-alarm grant the minute tick degrades to an inexact
        // one, which Doze batches to roughly every 9-15 minutes. Say so and hand
        // over the settings page instead of letting the widget quietly drift.
        if (!exactAlarmAllowed) {
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.main_exact_alarm_warning),
                style = MaterialTheme.typography.bodySmall,
                color = Color(GoldPalette.GOLD_DIM),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRequestExactAlarm,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) { Text(stringResource(R.string.action_grant_exact_alarm)) }
        }

        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(R.string.main_hint_taps),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(GoldPalette.TEXT_MUTED),
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(GoldPalette.BG_LEVEL_2))
            .border(1.dp, Color(GoldPalette.GOLD_BORDER).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(GoldPalette.GOLD_DIM),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(GoldPalette.TEXT_PRIMARY),
        )
    }
}