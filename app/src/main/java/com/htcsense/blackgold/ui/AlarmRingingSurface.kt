package com.htcsense.blackgold.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.alarms.AlarmFirePayload
import java.util.Locale

/**
 * The alarm the user has to answer, on the same primitives as the rest of the
 * app.
 *
 * One implementation, two places: [AlarmRingingActivity] shows it over the
 * lock screen, and [MainActivity] shows it over its own screens when the app is
 * already in front — the case where Android will not bring a full-screen intent
 * up and the alarm would otherwise be sound without picture. Both get the same
 * theme, the same metal and the same two answers, so a ringing alarm looks like
 * this app wherever it lands.
 *
 * The time and the label come from the fire snapshot, never from the wall clock
 * and never from the alarm list, which a one-shot has already left.
 */
@Composable
fun AlarmRingingSurface(
    material: Material,
    payload: AlarmFirePayload,
    use24Hour: Boolean,
    onStop: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val m = material
    val locale = Locale.getDefault()
    Column(
        modifier = modifier
            .fillMaxSize()
            .dsScreen(m)
            .padding(horizontal = 28.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.alarm_notification_title).uppercase(locale),
            style = Ds.caption,
            color = m.textCaption,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = payload.timeLabel(use24Hour),
            style = Ds.hero.copy(brush = m.heroMetal),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showLabel && payload.label.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = payload.label,
                style = Ds.value,
                color = m.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(48.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .dsSunk(m)
                    .clickable(onClick = onSnooze)
                    .padding(horizontal = 24.dp, vertical = 15.dp),
            ) {
                Text(
                    text = stringResource(R.string.alarm_snooze).uppercase(locale),
                    style = Ds.value.copy(fontWeight = FontWeight.SemiBold),
                    color = m.accent,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .dsControl(m)
                    .clickable(onClick = onStop)
                    .padding(horizontal = 24.dp, vertical = 15.dp),
            ) {
                Text(
                    text = stringResource(R.string.alarm_dismiss).uppercase(locale),
                    style = Ds.value.copy(fontWeight = FontWeight.Bold),
                    color = m.onControl,
                    maxLines = 1,
                )
            }
        }
    }
}
