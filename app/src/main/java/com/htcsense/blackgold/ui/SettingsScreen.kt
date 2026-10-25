package com.htcsense.blackgold.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.htcsense.blackgold.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.data.City
import com.htcsense.blackgold.data.DayNightMode
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.data.WeatherRepository
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.design.GoldPalette
import kotlinx.coroutines.launch

/**
 * Settings (spec section 10). Every change is written to DataStore immediately
 * and the widgets are repainted, so nothing here needs an "apply" button.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    repository: SettingsRepository,
    weatherRepository: WeatherRepository,
    onAutoLocationChanged: (Boolean) -> Unit,
    onSettingsApplied: () -> Unit,
    onLanguageChanged: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var cityQuery by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    fun repaint() = scope.launch { onSettingsApplied() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(GoldPalette.AMOLED_BLACK))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
        }

        // ---------------- language ----------------
        // Kept first: changing it recreates the activity and repaints the widget.
        item { SectionLabel(stringResource(R.string.settings_section_language)) }
        item {
            ChoiceRow(
                title = stringResource(R.string.pref_language),
                options = listOf(
                    stringResource(R.string.pref_language_system) to "",
                    "English" to "en",
                    "Русский" to "ru",
                ),
                selected = settings.languageTag,
            ) { onLanguageChanged(it) }
        }
        item {
            Text(
                stringResource(R.string.pref_language_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------------- time & units ----------------
        item { SectionLabel(stringResource(R.string.settings_section_display)) }
        item {
            ChoiceRow(
                title = stringResource(R.string.pref_time_format),
                options = listOf(stringResource(R.string.pref_time_24) to true, stringResource(R.string.pref_time_12) to false),
                selected = settings.use24Hour,
            ) { scope.launch { repository.set24Hour(it); repaint() } }
        }
        item {
            ChoiceRow(
                title = stringResource(R.string.pref_units),
                options = listOf("°C" to false, "°F" to true),
                selected = settings.useFahrenheit,
            ) { scope.launch { repository.setFahrenheit(it); repaint() } }
        }

        // ---------------- theme ----------------
        item { SectionLabel(stringResource(R.string.settings_section_style)) }
        item {
            ChoiceRow(
                title = stringResource(R.string.pref_theme),
                options = WidgetTheme.entries.map { stringResource(it.labelRes) to it },
                selected = settings.theme,
            ) { scope.launch { repository.setTheme(it); repaint() } }
        }
        item {
            ChoiceRow(
                title = stringResource(R.string.pref_day_night),
                options = DayNightMode.entries.map { stringResource(it.labelRes) to it },
                selected = settings.dayNight,
            ) { scope.launch { repository.setDayNight(it); repaint() } }
        }
        item {
            Text(
                stringResource(R.string.pref_day_night_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_flip_animation),
                subtitle = stringResource(R.string.pref_flip_animation_summary),
                checked = settings.flipAnimation,
            ) { scope.launch { repository.setFlipAnimation(it); repaint() } }
        }
        item {
            SliderRow(
                title = stringResource(R.string.pref_gold_intensity),
                value = settings.goldIntensity,
                range = 0.5f..1.5f,
            ) { scope.launch { repository.setGoldIntensity(it); repaint() } }
        }
        item {
            SliderRow(
                title = stringResource(R.string.pref_brightness),
                value = settings.brightness,
                range = 0.4f..1.4f,
            ) { scope.launch { repository.setBrightness(it); repaint() } }
        }
        item {
            SliderRow(
                title = stringResource(R.string.pref_background_alpha),
                value = settings.backgroundAlphaPct.toFloat(),
                range = 0f..100f,
                steps = 3,
                display = { "${it.toInt()}%" },
            ) { scope.launch { repository.setBackgroundAlpha(it.toInt()); repaint() } }
        }

        // ---------------- city ----------------
        item { SectionLabel(stringResource(R.string.main_label_city)) }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_auto_location),
                subtitle = stringResource(R.string.pref_auto_location_desc),
                checked = settings.useAutoLocation,
            ) { onAutoLocationChanged(it) }
        }
        item {
            OutlinedTextField(
                value = cityQuery,
                onValueChange = { cityQuery = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.pref_city_search)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextChip(stringResource(R.string.pref_city_search_action)) {
                    scope.launch {
                        searching = true
                        results = if (cityQuery.isBlank()) emptyList()
                        else weatherRepository.searchCity(cityQuery)
                        searching = false
                    }
                }
                settings.city?.let { city ->
                    TextChip(stringResource(R.string.pref_city_clear)) {
                        results = emptyList()
                        scope.launch { repaint() }
                    }
                }
            }
        }
        if (searching) {
            item { Text(stringResource(R.string.pref_city_searching), color = Color(GoldPalette.TEXT_MUTED)) }
        }
        items(results) { city ->
            CityRow(city, selected = city.name == settings.city?.name) {
                scope.launch {
                    repository.setCity(city)
                    cityQuery = ""
                    results = emptyList()
                    repaint()
                }
            }
        }

        // ---------------- visibility ----------------
        item { SectionLabel(stringResource(R.string.settings_section_what_to_show)) }
        item {
            ToggleRow(stringResource(R.string.pref_show_date), null, settings.showDate) {
                scope.launch { repository.setShowDate(it); repaint() }
            }
        }
        item {
            ToggleRow(stringResource(R.string.pref_show_city), null, settings.showCity) {
                scope.launch { repository.setShowCity(it); repaint() }
            }
        }
        item {
            ToggleRow(stringResource(R.string.pref_show_high_low), null, settings.showHighLow) {
                scope.launch { repository.setShowHighLow(it); repaint() }
            }
        }
        item {
            ToggleRow(stringResource(R.string.pref_show_weather_desc), null, settings.showWeatherDesc) {
                scope.launch { repository.setShowWeatherDesc(it); repaint() }
            }
        }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_show_sun),
                subtitle = stringResource(R.string.pref_show_sun_summary),
                checked = settings.showSunTimes,
            ) { scope.launch { repository.setShowSunTimes(it); repaint() } }
        }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_show_hourly),
                subtitle = stringResource(R.string.pref_show_hourly_summary),
                checked = settings.showHourlyForecast,
            ) { scope.launch { repository.setShowHourlyForecast(it); repaint() } }
        }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_show_battery),
                subtitle = stringResource(R.string.pref_show_battery_summary),
                checked = settings.showBattery,
            ) { scope.launch { repository.setShowBattery(it); repaint() } }
        }
        item {
            ToggleRow(
                title = stringResource(R.string.pref_show_alarm),
                subtitle = stringResource(R.string.pref_show_alarm_summary),
                checked = settings.showNextAlarm,
            ) { scope.launch { repository.setShowNextAlarm(it); repaint() } }
        }

        // ---------------- lock screen ----------------
        item { SectionLabel(stringResource(R.string.settings_section_lock_screen)) }
        item { LockScreenNotice() }

        item { Spacer(Modifier.height(24.dp)) }
        item { TextChip(stringResource(R.string.lock_check)) { onBack() } }
    }
}

/**
 * Lock screen status (spec sections 20 and 34).
 *
 * We never fake a keyguard. This panel states plainly whether the platform
 * supports third-party lock screen widgets and, if not, says so instead of
 * pretending.
 */
@Composable
private fun LockScreenNotice() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val supported = remember {
        // AOSP gained lock screen widgets in Android 16 QPR1, and the trigger UI
        // is OEM-specific, so the version alone is not proof. We only claim
        // support when the platform actually reports a keyguard-capable host.
        com.htcsense.blackgold.ui.LockScreenSupport.probe(context)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(GoldPalette.BG_LEVEL_2))
            .border(1.dp, Color(GoldPalette.GOLD_BORDER).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        Text(
            if (supported) stringResource(R.string.lock_detected) else stringResource(R.string.lock_not_available),
            color = Color(GoldPalette.GOLD_LIGHT),
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (supported) stringResource(R.string.lock_detected_full)
            else stringResource(R.string.lock_not_supported),
            color = Color(GoldPalette.TEXT_SECONDARY),
            fontSize = 13.sp,
        )
    }
}

// ------------------------------------------------------------------ pieces ----

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(text, style = MaterialTheme.typography.labelSmall, color = Color(GoldPalette.GOLD_DIM))
    Spacer(Modifier.height(6.dp))
    Divider(color = Color(GoldPalette.GOLD_BORDER).copy(alpha = 0.35f))
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color(GoldPalette.TEXT_PRIMARY), fontSize = 15.sp)
            if (subtitle != null) {
                Text(subtitle, color = Color(GoldPalette.TEXT_MUTED), fontSize = 12.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(GoldPalette.AMOLED_BLACK),
                checkedTrackColor = Color(GoldPalette.GOLD),
                uncheckedThumbColor = Color(GoldPalette.TEXT_MUTED),
                uncheckedTrackColor = Color(GoldPalette.SURFACE_DARK),
                uncheckedBorderColor = Color(GoldPalette.GOLD_BORDER),
            ),
        )
    }
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Text(title, color = Color(GoldPalette.TEXT_PRIMARY), fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        // FlowRow, not Row. Three theme chips are wider than the screen, and a
        // plain Row does not wrap: it gives the last child what is left over,
        // which for "Black Gold Luxury" was a column one character wide.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (label, value) ->
                TextChip(label, selected = value == selected) { onSelect(value) }
            }
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    display: (Float) -> String = { String.format("%.2f", it) },
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, color = Color(GoldPalette.TEXT_PRIMARY), fontSize = 15.sp)
            Text(display(value), color = Color(GoldPalette.GOLD), fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun CityRow(city: City, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(city.name, color = Color(GoldPalette.TEXT_PRIMARY), fontSize = 15.sp)
            Text(
                listOf(city.admin, city.country).filter { it.isNotBlank() }.joinToString(", "),
                color = Color(GoldPalette.TEXT_MUTED),
                fontSize = 12.sp,
            )
        }
        if (selected) {
            Text("✓", color = Color(GoldPalette.GOLD), fontSize = 16.sp)
        }
    }
}

@Composable
fun TextChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(GoldPalette.GOLD) else Color(GoldPalette.BG_LEVEL_2))
            .border(
                1.dp,
                if (selected) Color(GoldPalette.GOLD) else Color(GoldPalette.GOLD_BORDER),
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            label,
            color = if (selected) Color(GoldPalette.AMOLED_BLACK) else Color(GoldPalette.GOLD_LIGHT),
            fontSize = 14.sp,
        )
    }
}