package com.htcsense.blackgold.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Alarm
import com.htcsense.blackgold.data.AlarmRepository
import com.htcsense.blackgold.data.Settings
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * The app's own alarms (reference §3 clock identity). List, toggle, add/edit,
 * delete; each row shows the time, an optional label, repeat days and when it
 * will next ring.
 *
 * Alarms are stored and scheduled by the app, not the system clock — the system
 * list is unreadable on modern Android, so a themed list that also rings has to
 * be our own. Notifications permission is requested because the fired alarm
 * reaches the user as a full-screen notification.
 */
@Composable
fun AlarmScreen(
    settings: Settings,
    repository: AlarmRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val alarms by repository.alarms.collectAsState()
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var creating by remember { mutableStateOf(false) }

    val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(20.dp),
    ) {
        AppTopBar(stringResource(R.string.alarm_title), onBack, onOpenSettings)
        Spacer(Modifier.height(8.dp))

        if (!notificationsGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface)
                    .border(1.dp, c.border.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.alarm_notification_permission),
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) { Text(stringResource(R.string.alarm_allow), color = c.accent) }
            }
        }

        if (alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.alarm_none), color = c.textMuted, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmRow(
                        alarm = alarm,
                        use24Hour = settings.use24Hour,
                        onToggle = { repository.toggle(alarm.id, it) },
                        onClick = { editing = alarm },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(stringResource(R.string.alarm_add), fontWeight = FontWeight.Bold)
        }
    }

    if (creating) {
        AlarmEditor(
            initial = null,
            onDismiss = { creating = false },
            onSave = { hour, minute, label, days, sound ->
                repository.add(hour, minute, label, days, sound)
                creating = false
            },
            onDelete = null,
        )
    }
    editing?.let { alarm ->
        AlarmEditor(
            initial = alarm,
            onDismiss = { editing = null },
            onSave = { hour, minute, label, days, sound ->
                repository.update(alarm.copy(hour = hour, minute = minute, label = label, repeatDays = days, soundUri = sound))
                editing = null
            },
            onDelete = {
                repository.remove(alarm.id)
                editing = null
            },
        )
    }
}

@Composable
private fun AlarmRow(
    alarm: Alarm,
    use24Hour: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val locale = Locale.getDefault()
    val next = AlarmRepository.nextFireMillis(alarm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                alarm.timeLabel(use24Hour),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = if (alarm.enabled) c.textPrimary else c.textMuted,
            )
            if (alarm.label.isNotBlank()) {
                Text(alarm.label, color = c.textSecondary, fontSize = 13.sp)
            }
            val repeat = if (alarm.repeatDays.isEmpty()) {
                stringResource(R.string.alarm_once)
            } else {
                alarm.repeatDays.sorted().joinToString(" ") {
                    it.getDisplayName(TextStyle.NARROW, locale)
                }
            }
            Text(
                if (alarm.enabled && next != null) {
                    stringResource(R.string.alarm_next_fire, formatNext(next, locale))
                } else {
                    repeat
                },
                color = c.textMuted,
                fontSize = 11.sp,
            )
        }
        Switch(
            checked = alarm.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.surfaceDark,
                uncheckedBorderColor = c.border,
            ),
        )
    }
}

private fun formatNext(millis: Long, locale: Locale): String {
    val zdt = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    val day = zdt.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    return "$day ${String.format("%02d:%02d", zdt.hour, zdt.minute)}"
}

@Composable
private fun AlarmEditor(
    initial: Alarm?,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int, label: String, days: Set<DayOfWeek>, soundUri: String?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var hour by remember { mutableStateOf(initial?.hour ?: 7) }
    var minute by remember { mutableStateOf(initial?.minute ?: 0) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var days by remember { mutableStateOf(initial?.repeatDays ?: emptySet<DayOfWeek>()) }
    // null => system default alarm sound; SOUND_SILENT => no sound; else a URI.
    var soundUri by remember { mutableStateOf(initial?.soundUri) }
    val locale = Locale.getDefault()

    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val picked = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        // The picker returns a null URI when the user chooses "None" (silent).
        soundUri = picked?.toString() ?: Alarm.SOUND_SILENT
    }
    fun openRingtonePicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            )
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                when (soundUri) {
                    null, Alarm.SOUND_SILENT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    else -> Uri.parse(soundUri)
                },
            )
        }
        runCatching { ringtonePicker.launch(intent) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.border.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .padding(24.dp),
        ) {
            // Two stepper rows instead of one cramped line: the first version
            // pushed the minute arrows off the right edge of the dialog on a
            // narrow phone, where they were unreadable and hard to hit.
            StepperRow(stringResource(R.string.alarm_hours), "%02d".format(hour), onMinus = { hour = (hour + 23) % 24 }, onPlus = { hour = (hour + 1) % 24 })
            Spacer(Modifier.height(8.dp))
            StepperRow(stringResource(R.string.alarm_minutes), "%02d".format(minute), onMinus = { minute = (minute + 55) % 60 }, onPlus = { minute = (minute + 5) % 60 })

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.alarm_label_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )

            Spacer(Modifier.height(12.dp))
            val soundTitle = when {
                soundUri == null -> stringResource(R.string.alarm_sound_default)
                soundUri == Alarm.SOUND_SILENT -> stringResource(R.string.alarm_sound_silent)
                else -> runCatching {
                    RingtoneManager.getRingtone(context, Uri.parse(soundUri))?.getTitle(context)
                }.getOrNull() ?: stringResource(R.string.alarm_sound_default)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.background)
                    .border(1.dp, c.border.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable { openRingtonePicker() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.alarm_sound), color = c.textMuted, fontSize = 13.sp)
                Text(soundTitle, color = c.textPrimary, fontSize = 14.sp, maxLines = 1)
            }

            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.alarm_repeat), color = c.textMuted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val order = listOf(
                    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
                )
                order.forEach { dow ->
                    val on = days.contains(dow)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (on) c.accent else c.background)
                            .border(1.dp, c.border.copy(alpha = 0.4f), CircleShape)
                            .clickable {
                                days = if (on) days - dow else days + dow
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            dow.getDisplayName(TextStyle.NARROW, locale),
                            color = if (on) c.onAccent else c.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.alarm_delete), color = c.textMuted)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.alarm_cancel), color = c.textSecondary)
                    }
                    Button(
                        onClick = { onSave(hour, minute, label.trim(), days, soundUri) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(stringResource(R.string.alarm_save)) }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.textMuted, fontSize = 13.sp, modifier = Modifier.width(72.dp))
        Spacer(Modifier.weight(1f))
        Stepper("−", onMinus)
        Text(
            value,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = c.textPrimary,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Stepper("+", onPlus)
    }
}

@Composable
private fun Stepper(symbol: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.background)
            .border(1.dp, c.border.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = c.accent, fontSize = 22.sp)
    }
}
