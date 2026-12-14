package com.htcsense.blackgold.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.htcsense.blackgold.BuildConfig
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.City
import com.htcsense.blackgold.data.DayNightMode
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.data.WeatherRepository
import com.htcsense.blackgold.data.WeatherSource
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.data.WidgetForecast
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: Settings,
    repository: SettingsRepository,
    weatherRepository: WeatherRepository,
    onAutoLocationChanged: (Boolean) -> Unit,
    onSettingsApplied: () -> Unit,
    onWeatherSettingsChanged: () -> Unit,
    onLanguageChanged: (String) -> Unit,
    exactAlarmAllowed: Boolean,
    onRequestExactAlarm: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenThemePack: () -> Unit,
    onAddSearchWidget: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // The screen paints in the *stored* mode, not in the sun's answer: what is
    // picked here is what has to be seen here to be judged.
    val night = settings.dayNight == DayNightMode.NIGHT
    val m = remember(settings.theme, night) { materialFor(settings.theme, night) }

    var section by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var pick by rememberSaveable { mutableStateOf<Pick?>(null) }
    var cityOpen by remember { mutableStateOf(false) }

    fun repaint() = onSettingsApplied()
    fun setTheme(theme: WidgetTheme) = scope.launch { repository.setTheme(theme); repaint() }

    val languageOptions = listOf(
        stringResource(R.string.pref_language_system) to "",
        "English" to "en",
        "Русский" to "ru",
    )
    val changeFlag: (ShowFlag, Boolean) -> Unit = { flag, value ->
        scope.launch {
            flag.set(repository, value)
            repaint()
        }
    }

    val lockSection: @Composable () -> Unit = {
        SectionHead(m = m, label = stringResource(R.string.settings_section_lock_screen))
        Spacer(Modifier.height(8.dp))
        LockNotice(material = m)
    }

    val weatherRows: @Composable () -> Unit = {
        ValueRow(
            material = m,
            label = stringResource(R.string.pref_units),
            value = if (settings.useFahrenheit) "°F" else "°C",
        ) { pick = Pick.Units }
        ValueRow(
            material = m,
            label = stringResource(R.string.settings_row_city),
            value = settings.city?.shortName ?: stringResource(R.string.main_city_not_set),
        ) { cityOpen = true }
        ValueRow(
            material = m,
            label = stringResource(R.string.pref_provider),
            value = stringResource(settings.weatherSource.labelRes),
        ) { pick = Pick.WeatherSource }
        ValueRow(
            material = m,
            label = stringResource(R.string.pref_update_interval),
            value = stringResource(
                R.string.unit_minutes,
                (WeatherRepository.DEFAULT_INTERVAL_MS / 60_000L).toInt(),
            ),
            clickable = false,
            last = true,
        )
    }

    val appearance: @Composable () -> Unit = {
        SectionHead(m = m, label = stringResource(R.string.settings_section_theme))
        Spacer(Modifier.height(8.dp))
        ThemeSwatches(
            ui = m,
            night = night,
            selected = settings.theme,
            onSelect = { setTheme(it) },
        )

        Spacer(Modifier.height(14.dp))
        SectionHead(m = m, label = stringResource(R.string.settings_theme_extra))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LEGACY.forEach { theme ->
                Pill(
                    material = m,
                    text = stringResource(theme.labelRes),
                    selected = theme == settings.theme,
                    onClick = { setTheme(theme) },
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        SectionHead(m = m, label = stringResource(R.string.settings_section_clock_look))
        Spacer(Modifier.height(8.dp))
        Panel(m) {
            SwitchRow(
                material = m,
                label = stringResource(R.string.pref_flip_animation),
                hint = stringResource(R.string.pref_flip_animation_summary),
                checked = settings.flipAnimation,
                onChange = { scope.launch { repository.setFlipAnimation(it); repaint() } },
            )
            SliderRow(
                material = m,
                label = stringResource(R.string.pref_gold_intensity),
                value = settings.goldIntensity,
                range = 0.5f..1.5f,
                display = { "${(it * 100).roundToInt()}%" },
                onChange = { scope.launch { repository.setGoldIntensity(it); repaint() } },
            )
            SliderRow(
                material = m,
                label = stringResource(R.string.pref_brightness),
                value = settings.brightness,
                range = 0.4f..1.4f,
                display = { "${(it * 100).roundToInt()}%" },
                onChange = { scope.launch { repository.setBrightness(it); repaint() } },
            )
            SliderRow(
                material = m,
                label = stringResource(R.string.pref_background_alpha),
                value = settings.backgroundAlphaPct.toFloat(),
                range = 0f..100f,
                steps = 3,
                display = { "${it.toInt()}%" },
                onChange = { scope.launch { repository.setBackgroundAlpha(it.toInt()); repaint() } },
                last = true,
            )
        }
    }

    val homeScreenOptions: @Composable () -> Unit = {
        Panel(m) {
            NavigationRow(
                material = m,
                label = stringResource(R.string.settings_open_theme_pack),
                last = false,
                onClick = onOpenThemePack,
            )
            NavigationRow(
                material = m,
                label = stringResource(R.string.settings_add_search_widget),
                last = true,
                onClick = onAddSearchWidget,
            )
        }
    }

    val forecastRow: @Composable (Boolean) -> Unit = { last ->
        ValueRow(
            material = m,
            label = stringResource(R.string.pref_widget_forecast),
            value = stringResource(settings.widgetForecast.labelRes),
            last = last,
        ) { pick = Pick.Forecast }
    }

    val dayNightRow: @Composable (Boolean) -> Unit = { last ->
        SegmentedRow(
            material = m,
            label = stringResource(R.string.pref_day_night),
            options = DayNightMode.entries.map { stringResource(it.labelRes) to it },
            selected = settings.dayNight,
            last = last,
            onSelect = { scope.launch { repository.setDayNight(it); repaint() } },
        )
    }

    val timeRow: @Composable (Boolean) -> Unit = { last ->
        ValueRow(
            material = m,
            label = stringResource(R.string.pref_time_format),
            value = stringResource(
                if (settings.use24Hour) R.string.pref_time_24 else R.string.pref_time_12,
            ),
            last = last,
        ) { pick = Pick.TimeFormat }
    }

    val goBack: () -> Unit = {
        if (section == null) onBack() else section = null
    }
    BackHandler(enabled = section != null, onBack = goBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .dsScreen(m)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
    ) {
        SettingsTopBar(
            material = m,
            title = stringResource(section?.label ?: R.string.settings_title),
            onBack = goBack,
        )

        key(section) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                Spacer(Modifier.height(12.dp))
                when (section) {
                    null -> SettingsMenu(material = m, onSelect = { section = it })

                    SettingsSection.General -> {
                        Panel(m) { timeRow(true) }
                        Spacer(Modifier.height(16.dp))
                        lockSection()
                    }

                    SettingsSection.Widget -> {
                        homeScreenOptions()
                        Spacer(Modifier.height(16.dp))
                        Panel(m) { dayNightRow(true) }
                        Spacer(Modifier.height(16.dp))
                        appearance()
                        Spacer(Modifier.height(16.dp))
                        SectionHead(m = m, label = stringResource(R.string.settings_section_what_to_show))
                        Spacer(Modifier.height(8.dp))
                        Panel(m) { FlagRows(m, settings, CLOCK_FLAGS + BATTERY_FLAG, onChange = changeFlag) }
                    }

                    SettingsSection.Weather -> {
                        Panel(m) { weatherRows() }
                        Spacer(Modifier.height(16.dp))
                        SectionHead(m = m, label = stringResource(R.string.settings_section_what_to_show))
                        Spacer(Modifier.height(8.dp))
                        Panel(m) {
                            FlagRows(m, settings, WEATHER_FLAGS, withTrailingRow = true, onChange = changeFlag)
                            forecastRow(true)
                        }
                    }

                    SettingsSection.Calendar -> Panel(m) {
                        SwitchRow(
                            material = m,
                            label = stringResource(R.string.pref_national_holidays),
                            checked = settings.showNationalHolidays,
                            hint = stringResource(R.string.pref_national_holidays_hint),
                            last = true,
                            onChange = { scope.launch { repository.setShowNationalHolidays(it) } },
                        )
                    }

                    SettingsSection.Advanced -> {
                        homeScreenOptions()
                        Spacer(Modifier.height(14.dp))
                        Panel(m) {
                            dayNightRow(false)
                            ValueRow(
                                material = m,
                                label = stringResource(R.string.pref_language),
                                value = languageOptions.firstOrNull { it.second == settings.languageTag }?.first
                                    ?: settings.languageTag,
                            ) { pick = Pick.Language }
                            timeRow(false)
                            weatherRows()
                        }

                        Spacer(Modifier.height(14.dp))
                        appearance()

                        Spacer(Modifier.height(14.dp))
                        SectionHead(m = m, label = stringResource(R.string.settings_section_what_to_show))
                        Spacer(Modifier.height(8.dp))
                        Panel(m) {
                            FlagRows(
                                m, settings, CLOCK_FLAGS + WEATHER_FLAGS,
                                withTrailingRow = true,
                                onChange = changeFlag,
                            )
                            forecastRow(false)
                            FlagRows(m, settings, listOf(BATTERY_FLAG) + ALARM_FLAGS, onChange = changeFlag)
                        }

                        Spacer(Modifier.height(14.dp))
                        lockSection()
                        Spacer(Modifier.height(14.dp))
                        SectionHead(m = m, label = stringResource(R.string.settings_section_about))
                        Spacer(Modifier.height(8.dp))
                        AboutSection(material = m)
                    }

                    SettingsSection.Alarms -> Panel(m) {
                        FlagRows(m, settings, ALARM_FLAGS, withTrailingRow = true, onChange = changeFlag)
                        NavigationRow(
                            material = m,
                            label = stringResource(R.string.settings_open_alarms),
                            last = exactAlarmAllowed,
                            onClick = onOpenAlarms,
                        )
                        if (!exactAlarmAllowed) {
                            NavigationRow(
                                material = m,
                                label = stringResource(R.string.action_grant_exact_alarm),
                                last = true,
                                onClick = onRequestExactAlarm,
                            )
                        }
                    }

                    SettingsSection.Language -> {
                        Panel(m) {
                            ChoiceRows(
                                material = m,
                                options = languageOptions,
                                selected = settings.languageTag,
                                onSelect = onLanguageChanged,
                            )
                        }
                        Text(
                            text = stringResource(R.string.pref_language_summary),
                            style = Ds.secondary,
                            color = m.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    SettingsSection.Updates -> UpdateSection(material = m)

                    SettingsSection.About -> AboutSection(material = m)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    when (pick) {
        Pick.Language -> PickerDialog(
            material = m,
            title = stringResource(R.string.pref_language),
            summary = stringResource(R.string.pref_language_summary),
            options = languageOptions,
            selected = settings.languageTag,
            onDismiss = { pick = null },
            onSelect = {
                pick = null
                onLanguageChanged(it)
            },
        )

        Pick.TimeFormat -> PickerDialog(
            material = m,
            title = stringResource(R.string.pref_time_format),
            summary = null,
            options = listOf(
                stringResource(R.string.pref_time_24) to true,
                stringResource(R.string.pref_time_12) to false,
            ),
            selected = settings.use24Hour,
            onDismiss = { pick = null },
            onSelect = {
                pick = null
                scope.launch { repository.set24Hour(it); repaint() }
            },
        )

        Pick.Units -> PickerDialog(
            material = m,
            title = stringResource(R.string.pref_units),
            summary = null,
            options = listOf("°C" to false, "°F" to true),
            selected = settings.useFahrenheit,
            onDismiss = { pick = null },
            onSelect = { pick = null; scope.launch { repository.setFahrenheit(it); repaint() } },
        )

        Pick.Forecast -> PickerDialog(
            material = m,
            title = stringResource(R.string.pref_widget_forecast),
            summary = stringResource(R.string.pref_widget_forecast_summary),
            options = WidgetForecast.entries.map { stringResource(it.labelRes) to it },
            selected = settings.widgetForecast,
            onDismiss = { pick = null },
            onSelect = {
                pick = null
                scope.launch {
                    repository.setWidgetForecast(it)
                    repaint()
                }
            },
        )

        Pick.WeatherSource -> PickerDialog(
            material = m,
            title = stringResource(R.string.pref_provider),
            summary = stringResource(R.string.pref_provider_summary),
            options = WeatherSource.entries.map { stringResource(it.labelRes) to it },
            selected = settings.weatherSource,
            onDismiss = { pick = null },
            onSelect = { source ->
                pick = null
                if (source != settings.weatherSource) scope.launch {
                    repository.setWeatherSource(source)
                    onWeatherSettingsChanged()
                }
            },
        )

        null -> Unit
    }

    if (cityOpen) {
        CityDialog(
            material = m,
            settings = settings,
            repository = repository,
            weatherRepository = weatherRepository,
            onAutoLocationChanged = onAutoLocationChanged,
            onApplied = onWeatherSettingsChanged,
            onDismiss = { cityOpen = false },
        )
    }
}

private enum class Pick { Language, TimeFormat, Units, Forecast, WeatherSource }

private enum class SettingsSection(
    @androidx.annotation.StringRes val label: Int,
    @androidx.annotation.DrawableRes val icon: Int,
) {
    General(R.string.settings_menu_general, R.drawable.ic_gear),
    Widget(R.string.settings_menu_widget, R.drawable.ic_settings_widget),
    Weather(R.string.details_title, R.drawable.ic_nav_weather),
    Calendar(R.string.calendar_title, R.drawable.ic_nav_calendar),
    Alarms(R.string.alarm_title, R.drawable.ic_nav_alarm),
    Language(R.string.pref_language, R.drawable.ic_settings_language),
    Advanced(R.string.settings_menu_advanced, R.drawable.ic_settings_advanced),
    Updates(R.string.update_title, R.drawable.ic_settings_update),
    About(R.string.settings_section_about, R.drawable.ic_settings_about),
}

private val LEGACY = listOf(WidgetTheme.CLASSIC, WidgetTheme.AMOLED)

private class ShowFlag(
    val labelRes: Int,
    val get: (Settings) -> Boolean,
    val set: suspend (SettingsRepository, Boolean) -> Unit,
)

private val CLOCK_FLAGS = listOf(
    ShowFlag(R.string.pref_show_date, { it.showDate }, { r, v -> r.setShowDate(v) }),
    ShowFlag(R.string.pref_show_city, { it.showCity }, { r, v -> r.setShowCity(v) }),
)

private val BATTERY_FLAG =
    ShowFlag(R.string.pref_show_battery, { it.showBattery }, { r, v -> r.setShowBattery(v) })

private val WEATHER_FLAGS = listOf(
    ShowFlag(R.string.pref_show_high_low, { it.showHighLow }, { r, v -> r.setShowHighLow(v) }),
    ShowFlag(R.string.pref_show_weather_desc, { it.showWeatherDesc }, { r, v -> r.setShowWeatherDesc(v) }),
    ShowFlag(R.string.pref_show_sun, { it.showSunTimes }, { r, v -> r.setShowSunTimes(v) }),
)

private val ALARM_FLAGS = listOf(
    ShowFlag(R.string.pref_show_alarm, { it.showNextAlarm }, { r, v -> r.setShowNextAlarm(v) }),
)

@Composable
private fun FlagRows(
    material: Material,
    settings: Settings,
    flags: List<ShowFlag>,
    withTrailingRow: Boolean = false,
    onChange: (ShowFlag, Boolean) -> Unit,
) {
    flags.forEachIndexed { index, flag ->
        SwitchRow(
            material = material,
            label = stringResource(flag.labelRes),
            checked = flag.get(settings),
            last = !withTrailingRow && index == flags.lastIndex,
            onChange = { onChange(flag, it) },
        )
    }
}

@Composable
private fun SettingsTopBar(material: Material, title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = material.textPrimary,
            )
        }
        Text(
            text = title,
            style = Ds.title.copy(fontSize = 20.sp),
            color = material.textPrimary,
            modifier = Modifier.weight(1f).semantics { heading() },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun SettingsMenu(material: Material, onSelect: (SettingsSection) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSection.entries.forEach { section ->
            NavigationRow(
                material = material,
                label = stringResource(section.label),
                leadingIcon = section.icon,
                modifier = Modifier.clip(shape).dsPrimary(material, shape),
                last = true,
                onClick = { onSelect(section) },
            )
        }
    }
}

@Composable
private fun NavigationRow(
    material: Material,
    label: String,
    last: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    onClick: () -> Unit,
) {
    RowShell(
        material = material,
        label = label,
        last = last,
        modifier = modifier.heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick),
        leadingIcon = leadingIcon,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = material.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun Panel(m: Material, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().dsPrimary(m).padding(vertical = 2.dp), content = content)
}

@Composable
private fun SectionHead(m: Material, label: String) {
    Text(text = label, style = Ds.caption, color = m.textCaption)
}

/**
 * The three primary themes as material samples.
 *
 * Each swatch paints its digits in its own metal, not in the metal of the theme
 * currently on screen: a Platinum sample drawn in Carbon graphite proves nothing
 * about Platinum. The card around it stays in the interface's own panel, so the
 * row reads as three choices rather than as three competing screens.
 */
@Composable
private fun ThemeSwatches(
    ui: Material,
    night: Boolean,
    selected: WidgetTheme,
    onSelect: (WidgetTheme) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PRIMARY.forEach { theme ->
            val own = materialFor(theme, night)
            val isSelected = theme == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (isSelected) {
                            Modifier
                                .shadow(
                                    ui.glowRadius / 3f, Ds.radiusSunk, clip = false,
                                    ambientColor = ui.glow, spotColor = ui.glow,
                                )
                                .background(ui.panelLift, Ds.radiusSunk)
                                .border(1.dp, ui.hairline, Ds.radiusSunk)
                        } else {
                            Modifier
                                .background(Brush.verticalGradient(listOf(ui.panelLift, ui.panel)), Ds.radiusSunk)
                                .border(1.dp, ui.divider, Ds.radiusSunk)
                        },
                    )
                    .clickable { onSelect(theme) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(ui.panelSunk),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "12",
                        style = TextStyle(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            brush = own.heroMetal,
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(theme.labelRes),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = if (isSelected) ui.textPrimary else ui.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

private val PRIMARY = listOf(WidgetTheme.LUXURY, WidgetTheme.PLATINUM, WidgetTheme.CARBON)

@Composable
private fun Pill(material: Material, text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .then(
                if (selected) Modifier.dsControl(material, CircleShape)
                else Modifier.dsSunk(material, CircleShape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) material.onControl else material.textMuted,
            maxLines = 1,
        )
    }
}

/** Label at the left, control at the right, hairline under every row but the last. */
@Composable
private fun RowShell(
    material: Material,
    label: String,
    last: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (last) Modifier
                else Modifier.drawBehind {
                    drawLine(
                        material.divider,
                        Offset(0f, size.height),
                        Offset(size.width, size.height),
                        1.dp.toPx(),
                    )
                },
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                painter = painterResource(leadingIcon),
                contentDescription = null,
                tint = material.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = Ds.value.copy(fontWeight = FontWeight.Medium),
            color = material.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        content()
    }
}

@Composable
private fun ValueRow(
    material: Material,
    label: String,
    value: String,
    clickable: Boolean = true,
    last: Boolean = false,
    onClick: () -> Unit = {},
) {
    RowShell(
        material = material,
        label = label,
        last = last,
        modifier = if (clickable) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(
            text = value,
            style = Ds.value.copy(fontWeight = FontWeight.SemiBold),
            color = if (clickable) material.textSecondary else material.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 148.dp),
            textAlign = TextAlign.End,
        )
        if (clickable) Text("›", color = material.textCaption, fontSize = 15.sp)
    }
}

@Composable
private fun SwitchRow(
    material: Material,
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    hint: String? = null,
    last: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        RowShell(
            material = material,
            label = label,
            last = hint == null && last,
            modifier = Modifier.clickable { onChange(!checked) },
        ) {
            DsSwitch(m = material, checked = checked, onCheckedChange = onChange)
        }
        if (hint != null) {
            Text(
                text = hint,
                style = Ds.secondary,
                color = material.textMuted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

/** Day / Night / Auto as one control, not three rows that compete. */
@Composable
private fun <T> SegmentedRow(
    material: Material,
    label: String,
    options: List<Pair<String, T>>,
    selected: T,
    last: Boolean = false,
    onSelect: (T) -> Unit,
) {
    RowShell(material = material, label = label, last = last) {
        Row(
            modifier = Modifier
                .width(170.dp)
                .clip(CircleShape)
                .background(material.panelSunk)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (text, value) ->
                val isOn = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (isOn) Modifier.dsControl(material, CircleShape) else Modifier)
                        .clip(CircleShape)
                        .clickable { onSelect(value) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOn) material.onControl else material.textMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The theme's own slider.
 *
 * Material3's Slider paints its active track from `colorScheme.primary`, the
 * bright accent - the same failure the review caught on Carbon switches. Here
 * the track is the sunk layer, the filled part is control metal and the knob is
 * the ink that sits on metal, so a Carbon slider stays gunmetal.
 */
@Composable
private fun SliderRow(
    material: Material,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit,
    steps: Int = 0,
    last: Boolean = false,
) {
    var trackPx by remember { mutableFloatStateOf(1f) }
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)

    fun toValue(x: Float): Float {
        val raw = range.start + (x / trackPx).coerceIn(0f, 1f) * (range.endInclusive - range.start)
        return if (steps > 0) snap(raw, range, steps) else raw
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        RowShell(material = material, label = label, last = false) {
            Text(
                text = display(value),
                style = Ds.value.copy(fontWeight = FontWeight.SemiBold),
                color = material.textSecondary,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(28.dp)
                .onSizeChanged { trackPx = it.width.toFloat().coerceAtLeast(1f) }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(value, range, steps)
                }
                .pointerInput(range, steps, trackPx) {
                    detectTapGestures { offset -> onChange(toValue(offset.x)) }
                }
                .pointerInput(range, steps, trackPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { onChange(toValue(it.x)) },
                        onHorizontalDrag = { change, _ -> change.consume(); onChange(toValue(change.position.x)) },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(material.panelSunk),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(material.controlMetal),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((fraction * (trackPx - 20.dp.toPx())).roundToInt(), 0) }
                    .size(20.dp)
                    .shadow(2.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(material.onControl),
            )
        }
    }
}

/** Snap a continuous value onto one of `steps + 1` positions. */
private fun snap(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    val stepSize = (range.endInclusive - range.start) / (steps + 1)
    val index = ((value - range.start) / stepSize).roundToInt().coerceIn(0, steps + 1)
    return range.start + index * stepSize
}

@Composable
private fun <T> PickerDialog(
    material: Material,
    title: String,
    summary: String?,
    options: List<Pair<String, T>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .dsPrimary(material)
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = title,
                style = Ds.caption,
                color = material.textCaption,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = Ds.secondary,
                    color = material.textMuted,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                )
            }
            ChoiceRows(material, options, selected, onSelect)
        }
    }
}

@Composable
private fun <T> ChoiceRows(
    material: Material,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        options.forEach { (label, value) ->
            val isOn = value == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isOn, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, if (isOn) material.accent else material.divider, CircleShape)
                        .then(
                            if (isOn) Modifier.padding(3.5.dp).background(material.accent, CircleShape)
                            else Modifier,
                        ),
                )
                Text(
                    text = label,
                    style = Ds.value,
                    color = if (isOn) material.textPrimary else material.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * City choice in a dialog: the search used to sit inline in the middle of the
 * settings list, where it was the tallest thing on the screen and pushed eight
 * other settings below it.
 */
@Composable
private fun CityDialog(
    material: Material,
    settings: Settings,
    repository: SettingsRepository,
    weatherRepository: WeatherRepository,
    onAutoLocationChanged: (Boolean) -> Unit,
    onApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .dsPrimary(material)
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_row_city),
                style = Ds.caption,
                color = material.textCaption,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            SwitchRow(
                material = material,
                label = stringResource(R.string.pref_auto_location),
                hint = stringResource(R.string.pref_auto_location_desc),
                checked = settings.useAutoLocation,
                onChange = onAutoLocationChanged,
            )
            Text(
                text = settings.city?.let { "${it.name}, ${it.country}" }
                    ?: stringResource(R.string.main_city_not_set),
                style = Ds.secondary,
                color = material.textMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .dsSunk(material)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = material.textPrimary),
                    cursorBrush = SolidColor(material.accent),
                    decorationBox = { field ->
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.pref_city_search),
                                style = TextStyle(fontSize = 16.sp, color = material.textMuted),
                            )
                        }
                        field()
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Pill(
                    material = material,
                    text = stringResource(R.string.pref_city_search_action),
                    selected = true,
                    onClick = {
                        scope.launch {
                            searched = true
                            results = if (query.isBlank()) emptyList()
                            else weatherRepository.searchCity(query)
                        }
                    },
                )
                if (results.isNotEmpty()) {
                    Pill(
                        material = material,
                        text = stringResource(R.string.pref_city_clear),
                        selected = false,
                        onClick = { results = emptyList() },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // A ceiling, not a fixed height: before a search runs this
                    // column is empty, and an empty 260dp box inside a dialog is
                    // the same dead panel the review rejected on the calendar.
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                when {
                    !searched -> Unit
                    results.isEmpty() -> Text(
                        text = stringResource(R.string.pref_city_none),
                        style = Ds.secondary,
                        color = material.textMuted,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )

                    else -> results.forEach { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        repository.setCity(city)
                                        onApplied()
                                        onDismiss()
                                    }
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    style = Ds.value,
                                    color = material.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOf(city.admin, city.country).filter { it.isNotBlank() }.joinToString(", "),
                                    style = Ds.secondary,
                                    color = material.textMuted,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = "${city.latitude}, ${city.longitude}",
                                style = Ds.secondary,
                                color = material.textCaption,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lock screen status (spec sections 20 and 34).
 *
 * Never a faked keyguard: the panel says whether the platform reports a
 * lock-screen-capable host and, if it does not, says that instead.
 */
@Composable
private fun LockNotice(material: Material) {
    val context = LocalContext.current
    val supported = remember { LockScreenSupport.probe(context) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dsSunk(material)
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(
                if (supported) R.string.lock_detected else R.string.lock_not_available,
            ),
            style = Ds.value,
            color = material.accent,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (supported) R.string.lock_detected_full else R.string.lock_not_supported,
            ),
            style = Ds.secondary,
            color = material.textSecondary,
        )
    }
}

@Composable
private fun AboutSection(material: Material) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dsSunk(material)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.about_app_name),
            style = Ds.value,
            color = material.textPrimary,
        )
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = Ds.secondary,
            color = material.textSecondary,
        )
        Text(
            text = stringResource(R.string.about_build, BuildConfig.VERSION_CODE),
            style = Ds.secondary,
            color = material.textMuted,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.about_description),
            style = Ds.secondary,
            color = material.textSecondary,
        )
        Text(
            text = stringResource(R.string.about_weather_source),
            style = Ds.secondary,
            color = material.textSecondary,
        )
        Text(
            text = stringResource(R.string.about_theme_pack),
            style = Ds.secondary,
            color = material.textMuted,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.about_copyright),
            style = Ds.secondary,
            color = material.textCaption,
        )
    }
}
