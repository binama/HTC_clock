package com.htcsense.blackgold.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.htcsense.blackgold.R
import com.htcsense.blackgold.alarms.AlarmFirePayload
import com.htcsense.blackgold.data.Alarm
import com.htcsense.blackgold.data.AlarmRepository
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.SnoozedAlarm
import com.htcsense.blackgold.data.Weather
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

private val DAY_ORDER = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
)

/**
 * The app's own alarms, on the Design System Pass layout.
 *
 * The soonest scheduled alarm is the hero: one big time, how far off it is, what
 * it repeats on, and the switch that silences it. The rest are cards below, and
 * the hero alarm is not repeated among them — one alarm shown twice on the same
 * screen reads as two alarms.
 *
 * Alarms are stored and scheduled here rather than in the system clock app:
 * modern Android does not let an app read that list, so a themed list that also
 * rings has to own its data. Notifications permission is asked for because a
 * fired alarm reaches the user as a full-screen notification.
 */
@Composable
fun AlarmScreen(
    settings: Settings,
    repository: AlarmRepository,
    weather: Weather?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (RootTab) -> Unit,
) {
    val context = LocalContext.current
    val alarms by repository.alarms.collectAsState()
    val snoozes by repository.snoozes.collectAsState()
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var creating by remember { mutableStateOf(false) }

    val night = settings.dayNight.isNight(
        nowMs = Calendar.getInstance().timeInMillis,
        sunriseAt = weather?.sunriseAt,
        sunsetAt = weather?.sunsetAt,
    )
    val m = remember(settings.theme, night) { materialFor(settings.theme, night) }

    val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val nextAlarm = alarms.filter { it.enabled }
        .mapNotNull { alarm -> AlarmRepository.nextFireMillis(alarm)?.let { alarm to it } }
        .minByOrNull { it.second }
    val others = alarms.filterNot { it.id == nextAlarm?.first?.id }

    Column(modifier = Modifier.fillMaxSize().dsScreen(m)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
        ) {
            DsTopBar(
                m = m,
                title = stringResource(R.string.alarm_title),
                onBack = onBack,
                onOpenSettings = onOpenSettings,
            )

            if (!notificationsGranted) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dsSunk(m)
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.alarm_notification_permission),
                        style = Ds.secondary,
                        color = m.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    DsTextButton(
                        label = stringResource(R.string.alarm_allow),
                        color = m.accent,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                }
            }

            if (alarms.isEmpty() && snoozes.isEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dsHero(m)
                        .padding(horizontal = 20.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.alarm_none),
                        style = Ds.value,
                        color = m.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            snoozes.forEach { snooze ->
                Spacer(Modifier.height(12.dp))
                SnoozedAlarmCard(m, settings, snooze) {
                    repository.cancelSnooze(snooze.alarm.id)
                }
            }

            nextAlarm?.let { (alarm, firesAt) ->
                Spacer(Modifier.height(14.dp))
                NextAlarmHero(
                    m = m,
                    settings = settings,
                    alarm = alarm,
                    firesAt = firesAt,
                    onToggle = { repository.toggle(alarm.id, it) },
                    onEdit = { editing = alarm },
                )
            }

            if (others.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                others.forEach { alarm ->
                    AlarmCard(
                        m = m,
                        settings = settings,
                        alarm = alarm,
                        onToggle = { repository.toggle(alarm.id, it) },
                        onClick = { editing = alarm },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .dsControl(m, Ds.radiusSunk)
                    .clickable { creating = true }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.alarm_add).uppercase(Locale.getDefault()),
                    style = Ds.value.copy(letterSpacing = 0.4.sp, fontWeight = FontWeight.Bold),
                    color = m.onControl,
                )
            }

            // Read-only: the service snoozes this long and there is no control
            // to change it yet. A row that looks editable but is not is worse
            // than a row that plainly states the fact.
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .dsSunk(m)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.alarm_snooze_duration).uppercase(Locale.getDefault()),
                    style = Ds.caption,
                    color = m.textCaption,
                )
                Text(
                    stringResource(R.string.unit_minutes, (AlarmFirePayload.SNOOZE_MS / 60_000L).toInt()),
                    style = Ds.value,
                    color = m.textSecondary,
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        AppBottomBar(selected = RootTab.Alarm, material = m, onSelect = onNavigate)
    }

    if (creating) {
        AlarmEditor(
            m = m,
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
            m = m,
            initial = alarm,
            onDismiss = { editing = null },
            onSave = { hour, minute, label, days, sound ->
                repository.update(
                    alarm.copy(
                        hour = hour,
                        minute = minute,
                        label = label,
                        repeatDays = days,
                        soundUri = sound,
                    )
                )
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
private fun SnoozedAlarmCard(
    material: Material,
    settings: Settings,
    snooze: SnoozedAlarm,
    onCancel: () -> Unit,
) {
    val pattern = if (settings.use24Hour) "HH:mm" else "h:mm a"
    val time = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(snooze.resumeAt))
    Column(
        modifier = Modifier.fillMaxWidth().dsPrimary(material).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            stringResource(R.string.alarm_snoozed_until, time),
            color = material.accent,
            style = Ds.value,
        )
        Text(
            snooze.alarm.label.ifBlank { stringResource(R.string.alarm_notification_title) },
            color = material.textSecondary,
            style = Ds.secondary,
        )
        DsTextButton(
            label = stringResource(R.string.alarm_cancel_snooze),
            color = material.accent,
            onClick = onCancel,
        )
    }
}

// ---------- hero: the next signal ----------

@Composable
private fun NextAlarmHero(
    m: Material,
    settings: Settings,
    alarm: Alarm,
    firesAt: Long,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val locale = Locale.getDefault()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dsHero(m)
            .clickable(onClick = onEdit)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_next_alarm).uppercase(locale),
                    style = Ds.caption,
                    color = m.textCaption,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = alarm.timeLabel(settings.use24Hour),
                    style = Ds.hero.copy(brush = m.heroMetal),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The switch sits inside the tappable card, so its own click must
            // not also open the editor.
            DsSwitch(m = m, checked = alarm.enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = countdown(firesAt),
                style = Ds.value.copy(fontWeight = FontWeight.SemiBold),
                color = m.textPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = repeatLabel(alarm, locale),
                style = Ds.caption,
                color = m.textCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (alarm.label.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                alarm.label,
                style = Ds.secondary,
                color = m.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------- one alarm ----------

@Composable
private fun AlarmCard(
    m: Material,
    settings: Settings,
    alarm: Alarm,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (alarm.enabled) 1f else 0.45f)
            .dsPrimary(m)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = alarm.timeLabel(settings.use24Hour),
                    style = Ds.title.copy(fontSize = 30.sp, letterSpacing = (-0.8).sp),
                    color = m.textPrimary,
                    maxLines = 1,
                )
                if (alarm.label.isNotBlank()) {
                    Text(
                        alarm.label,
                        style = Ds.secondary,
                        color = m.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            DsSwitch(m = m, checked = alarm.enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DayChips(
                m = m,
                days = alarm.repeatDays,
                onToggle = null,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                soundTitle(context, alarm.soundUri).uppercase(Locale.getDefault()),
                style = Ds.caption,
                color = m.textCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Repeat days.
 *
 * Read-only in the list (tapping a day there must not silently edit the alarm),
 * interactive in the editor. The "Once" caption is only ever shown on its own:
 * seven chips plus a word did not fit one row and wrapped the label onto two
 * lines.
 */
@Composable
private fun DayChips(
    m: Material,
    days: Set<DayOfWeek>,
    onToggle: ((DayOfWeek) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    if (days.isEmpty() && onToggle == null) {
        Text(
            stringResource(R.string.alarm_once).uppercase(locale),
            style = Ds.caption,
            color = m.textCaption,
            modifier = modifier,
        )
        return
    }
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DAY_ORDER.forEach { dow ->
            val on = days.contains(dow)
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(if (on) Modifier.dsControl(m, CircleShape) else Modifier.dsSunk(m, CircleShape))
                    .then(if (onToggle != null) Modifier.clickable { onToggle(dow) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    dow.getDisplayName(TextStyle.NARROW, locale),
                    style = Ds.caption.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                    color = if (on) m.onControl else m.textCaption,
                )
            }
        }
    }
}

// ---------- editor ----------

@Composable
private fun AlarmEditor(
    m: Material,
    initial: Alarm?,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int, label: String, days: Set<DayOfWeek>, soundUri: String?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    var hour by remember { mutableStateOf(initial?.hour ?: 7) }
    var minute by remember { mutableStateOf(initial?.minute ?: 0) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var days by remember { mutableStateOf(initial?.repeatDays ?: emptySet<DayOfWeek>()) }
    // null => system default alarm sound; SOUND_SILENT => no sound; else a URI.
    var soundUri by remember { mutableStateOf(initial?.soundUri) }

    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            soundUri = picked?.toString() ?: Alarm.SOUND_SILENT
        }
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
                .dsPrimary(m)
                .padding(20.dp),
        ) {
            // Two stepper rows instead of one cramped line: the first version
            // pushed the minute arrows off the right edge of the dialog on a
            // narrow phone, where they were unreadable and hard to hit.
            StepperRow(
                m, stringResource(R.string.alarm_hours), "%02d".format(hour),
                onMinus = { hour = (hour + 23) % 24 }, onPlus = { hour = (hour + 1) % 24 },
            )
            Spacer(Modifier.height(8.dp))
            StepperRow(
                m, stringResource(R.string.alarm_minutes), "%02d".format(minute),
                onMinus = { minute = (minute + 59) % 60 }, onPlus = { minute = (minute + 1) % 60 },
            )

            Spacer(Modifier.height(16.dp))
            DsTextField(
                m = m,
                value = label,
                onValueChange = { label = it },
                placeholder = stringResource(R.string.alarm_label_hint),
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .dsSunk(m)
                    .clickable { openRingtonePicker() }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.alarm_sound).uppercase(Locale.getDefault()),
                    style = Ds.caption,
                    color = m.textCaption,
                )
                Text(
                    soundTitle(context, soundUri),
                    style = Ds.value,
                    color = m.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.alarm_repeat).uppercase(Locale.getDefault()),
                style = Ds.caption,
                color = m.textCaption,
            )
            Spacer(Modifier.height(8.dp))
            DayChips(m = m, days = days, onToggle = { dow ->
                days = if (days.contains(dow)) days - dow else days + dow
            })

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    DsTextButton(
                        label = stringResource(R.string.alarm_delete),
                        color = m.textMuted,
                        onClick = onDelete,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DsTextButton(
                        label = stringResource(R.string.alarm_cancel),
                        color = m.textSecondary,
                        onClick = onDismiss,
                    )
                    Box(
                        modifier = Modifier
                            .dsControl(m, Ds.radiusSunk)
                            .clickable { onSave(hour, minute, label.trim(), days, soundUri) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            stringResource(R.string.alarm_save),
                            style = Ds.value.copy(fontWeight = FontWeight.Bold),
                            color = m.onControl,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    m: Material,
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label.uppercase(Locale.getDefault()),
            style = Ds.caption,
            color = m.textCaption,
            modifier = Modifier.width(76.dp),
        )
        Spacer(Modifier.weight(1f))
        Stepper(m, "−", onMinus)
        Text(
            value,
            style = Ds.hero.copy(fontSize = 40.sp, lineHeight = 40.sp, brush = m.heroMetal),
            modifier = Modifier.padding(horizontal = 18.dp),
        )
        Stepper(m, "+", onPlus)
    }
}

@Composable
private fun Stepper(m: Material, symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .dsSunk(m, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = m.accent, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- shared labels ----------

@Composable
private fun soundTitle(context: Context, soundUri: String?): String = when {
    soundUri == null -> stringResource(R.string.alarm_sound_default)
    soundUri == Alarm.SOUND_SILENT -> stringResource(R.string.alarm_sound_silent)
    else -> runCatching {
        RingtoneManager.getRingtone(context, Uri.parse(soundUri))?.getTitle(context)
    }.getOrNull() ?: stringResource(R.string.alarm_sound_default)
}

@Composable
private fun repeatLabel(alarm: Alarm, locale: Locale): String =
    if (alarm.repeatDays.isEmpty()) {
        stringResource(R.string.alarm_once).uppercase(locale)
    } else {
        alarm.repeatDays.sorted().joinToString(" ") { it.getDisplayName(TextStyle.NARROW, locale) }
            .uppercase(locale)
    }

/**
 * How far off the next ring is. Under an hour names minutes only - "in 0 h 45
 * min" is noise - and under a minute says so rather than "in 0 min".
 */
@Composable
private fun countdown(firesAt: Long): String {
    val totalMin = max(0, ((firesAt - System.currentTimeMillis()) / 60_000L).toInt())
    val hours = totalMin / 60
    val minutes = totalMin % 60
    return when {
        totalMin < 1 -> stringResource(R.string.alarm_soon)
        hours == 0 -> stringResource(R.string.unit_minutes, minutes)
        else -> stringResource(R.string.alarm_in, hours, minutes)
    }
}
