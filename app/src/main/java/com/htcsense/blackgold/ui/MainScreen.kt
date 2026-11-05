package com.htcsense.blackgold.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import com.htcsense.blackgold.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.data.DeviceInfo
import com.htcsense.blackgold.data.DeviceRepository
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.weather.WeatherCodeMapper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * How much of the available width the Home clock preview is drawn at.
 *
 * This is a presentation-only knob for the Compose screen. The widget keeps its
 * own measured geometry; only the picture of it inside the app is smaller, so
 * that the first viewport can show the hero, the clock, the forecast and the
 * start of the details row instead of the clock alone.
 */
private const val PREVIEW_PRESENTATION_SCALE = 0.75f

/**
 * Home / Weather — the reference screen of the Design System Pass. *
 * Seven layers in the approved order: brand zone, hero weather, the clock,
 * date / city / sun times, forecast, weather details, navigation. The hero is
 * the only surface allowed a metal edge and a glow; every other block is
 * separated by a lightness step instead of an outline, because the previous Home
 * put the same gold frame around each rectangle and nothing on it ranked higher
 * than anything else.
 *
 * Day/night is a state of the theme, not a fourth theme: [night] only selects a
 * different set of material tokens. No size or position depends on it.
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
    onNavigate: (RootTab) -> Unit,
    /** Debug builds only: renders a city name no real reading produces, to prove
     *  the one-line ellipsis holds. Release builds never pass it. */
    cityOverride: String? = null,
    /** Debug builds only: same idea for a temperature the feed is not showing. */
    tempOverride: Float? = null,
) {
    val context = LocalContext.current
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
    var device by remember { mutableStateOf<DeviceInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            device = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                DeviceRepository.read(context.applicationContext)
            }
            kotlinx.coroutines.delay(30_000)
        }
    }

    val night = settings.dayNight.isNight(
        nowMs = now.timeInMillis,
        sunriseAt = weather?.sunriseAt,
        sunsetAt = weather?.sunsetAt,
    )
    val m = remember(settings.theme, night) { materialFor(settings.theme, night) }
    val locale = Locale.getDefault()

    Column(modifier = Modifier.fillMaxSize().dsScreen(m)) {
        Column(
            modifier = Modifier
                .weight(1f)
                // The system draws over the status bar on this Android, and the
                // brand zone sat underneath it: the gear was untappable because
                // the status bar swallowed the touch.
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
        ) {
            BrandZone(m = m, settings = settings, onOpenSettings = onOpenSettings)

            Spacer(Modifier.height(14.dp))
            HeroWeather(
                m = m,
                settings = settings,
                weather = weather,
                cityOverride = cityOverride,
                tempOverride = tempOverride,
            )

            Spacer(Modifier.height(12.dp))
            ClockCard(
                m = m,
                settings = settings,
                weather = weather,
                now = now,
                device = device,
                cityOverride = cityOverride,
            )

            Spacer(Modifier.height(14.dp))
            ForecastStrip(m = m, settings = settings, weather = weather, locale = locale)

            Spacer(Modifier.height(12.dp))
            DetailsStrip(m = m, settings = settings, weather = weather)

            Spacer(Modifier.height(16.dp))
            HomeControls(
                m = m,
                settings = settings,
                exactAlarmAllowed = exactAlarmAllowed,
                onAddWidget = onAddWidget,
                onOpenSettings = onOpenSettings,
                onRefresh = onRefresh,
                onRequestLocation = onRequestLocation,
                onRequestExactAlarm = onRequestExactAlarm,
            )
            Spacer(Modifier.height(20.dp))
        }

        AppBottomBar(selected = RootTab.Home, material = m, onSelect = onNavigate)
    }
}

// ---------- 1. brand zone ----------

@Composable
private fun BrandZone(m: Material, settings: Settings, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.main_title).uppercase(Locale.getDefault()),
                style = Ds.wordmark.copy(brush = m.heroMetal),
            )
            Spacer(Modifier.height(3.dp))
            // The edition line names the theme actually on screen. It used to
            // read "Black & Gold Edition" under the silver and the graphite UI
            // too, which announced a theme the screen was not showing.
            Text(
                text = stringResource(settings.theme.labelRes).uppercase(Locale.getDefault()),
                style = Ds.caption,
                color = m.textCaption,
            )
        }
        Icon(
            painter = painterResource(id = R.drawable.ic_gear),
            contentDescription = stringResource(R.string.action_settings),
            tint = m.accent,
            modifier = Modifier
                .size(30.dp)
                .clickable(onClick = onOpenSettings),
        )
    }
}

// ---------- 2. hero weather ----------

@Composable
private fun HeroWeather(
    m: Material,
    settings: Settings,
    weather: Weather?,
    cityOverride: String?,
    tempOverride: Float?,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dsHero(m)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tempOverride?.let { "${settings.temperature(it.toDouble())}°" }
                    ?: weather?.let { "${settings.temperature(it.temperatureC)}°" }
                    ?: "—",
                style = Ds.hero.copy(brush = m.heroMetal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            // Hero-sized art: the same artwork the widget uses, rendered at
            // 512 px so this size downscales instead of upscaling.
            Image(
                painter = painterResource(
                    id = weather?.let {
                        WeatherHero.iconRes(it.weatherCode, it.isDay)
                    } ?: R.drawable.weather_hero_clear_night,
                ),
                contentDescription = null,
                modifier = Modifier.size(104.dp),
                contentScale = ContentScale.Fit,
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = weather?.highC?.let {
                        stringResource(R.string.high_value, "${settings.temperature(it)}°")
                    } ?: "—",
                    style = Ds.secondary,
                    color = m.textSecondary,
                )
                Text(
                    text = weather?.lowC?.let {
                        stringResource(R.string.low_value, "${settings.temperature(it)}°")
                    } ?: "—",
                    style = Ds.secondary,
                    color = m.textMuted,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // One line each, and each allowed only its share of the row. Two lines
        // for the condition meant a long city name pushed it onto a second line
        // and Russian broke it mid-word ("Моро / сь"); a condition that does not
        // fit is worth truncating, a city name broken in half is not.
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = weather?.let {
                    stringResource(WeatherCodeMapper.style(it.weatherCode, it.isDay).descriptionRes)
                } ?: stringResource(R.string.main_no_data_yet),
                style = Ds.value.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                color = m.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = weather?.let {
                    (cityOverride ?: it.cityName).uppercase(Locale.getDefault()) +
                        " · " + android.text.format.DateFormat.getTimeFormat(context).format(it.fetchedAt)
                } ?: "",
                style = Ds.caption,
                color = m.textCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

// ---------- 3 + 4. the clock, then date / city / sun times ----------

@Composable
private fun ClockCard(
    m: Material,
    settings: Settings,
    weather: Weather?,
    now: Calendar,
    device: DeviceInfo?,
    cityOverride: String?,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dsPrimary(m)
            .padding(14.dp),
    ) {
        // Presentation scale, Home only. The widget itself is untouched: this is
        // a picture of it, and at full width it ate the first viewport, leaving
        // the hero and the clock on screen and everything else below the fold.
        // The preview is laid out exactly as the widget would be and only drawn
        // smaller, so the digits, seam, frame and weather strip all survive;
        // narrowing the box instead clipped the cards.
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            WidgetPreview(
                settings = settings,
                weather = weather,
                calendar = now,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .dsPresentationScale(PREVIEW_PRESENTATION_SCALE),
                device = device,
            )
        }
        Spacer(Modifier.height(12.dp))
        val sunriseAt = weather?.sunriseAt
        val sunsetAt = weather?.sunsetAt
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now.time),
                    style = Ds.caption,
                    color = m.textCaption,
                )
                Spacer(Modifier.height(3.dp))
                // Same precedence the widget and the preview use: name the city
                // the reading belongs to. Reading it from the setting instead
                // made the card disagree with the hero whenever the two differ.
                // Home shows the short locality name by product rule — the full
                // city / region / country belongs to Settings, not to the hero.
                // The ellipsis stays only as a safety net for a long locality.
                Text(
                    text = cityOverride
                        ?: weather?.cityName?.takeIf { it.isNotBlank() }
                        ?: settings.city?.shortName
                        ?: stringResource(R.string.main_city_not_set),
                    style = Ds.secondary,
                    color = m.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (sunriseAt != null && sunsetAt != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.home_sun_times).uppercase(Locale.getDefault()),
                        style = Ds.caption,
                        color = m.textCaption,
                    )
                    Spacer(Modifier.height(3.dp))
                    val time = android.text.format.DateFormat.getTimeFormat(context)
                    Text(
                        text = "${time.format(Date(sunriseAt))} · ${time.format(Date(sunsetAt))}",
                        style = Ds.secondary,
                        color = m.textSecondary,
                    )
                }
            }
        }
    }
}

// ---------- 5. forecast ----------

@Composable
private fun ForecastStrip(
    m: Material,
    settings: Settings,
    weather: Weather?,
    locale: Locale,
) {
    val days = weather?.daily?.take(3).orEmpty()
    if (days.isEmpty()) return
    Text(
        text = stringResource(R.string.home_forecast).uppercase(locale),
        style = Ds.caption,
        color = m.textCaption,
    )
    Spacer(Modifier.height(8.dp))
    val dayFormat = SimpleDateFormat("EEE", locale)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        days.forEachIndexed { index, day ->
            val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .dsSecondary(m, Ds.radiusTile)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = (
                        if (index == 0) stringResource(R.string.home_today)
                        else dayFormat.format(Date(day.dateMillis))
                        ).uppercase(locale),
                    style = Ds.caption,
                    color = m.textCaption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Image(
                    painter = painterResource(id = style.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${settings.temperature(day.maxC)}°",
                    style = Ds.title.copy(fontSize = 21.sp),
                    color = m.textPrimary,
                )
                Text(
                    text = "${settings.temperature(day.minC)}°",
                    style = Ds.secondary,
                    color = m.textMuted,
                )
            }
        }
    }
}

// ---------- 6. weather details ----------

@Composable
private fun DetailsStrip(m: Material, settings: Settings, weather: Weather?) {
    val dash = "—"
    val items = listOf(
        stringResource(R.string.detail_feels_like) to
            (weather?.feelsLikeC?.let { "${settings.temperature(it)}°" } ?: dash),
        stringResource(R.string.detail_humidity) to
            (weather?.humidityPct?.let { stringResource(R.string.unit_percent, it) } ?: dash),
        stringResource(R.string.detail_wind) to
            (weather?.windKmh?.let {
                stringResource(R.string.unit_kmh, it.roundToInt().toString())
            } ?: dash),
        stringResource(R.string.detail_uv) to
            (weather?.uvIndex?.let { it.roundToInt().toString() } ?: dash),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .dsSunk(m)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, (label, value) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(m.divider),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label.uppercase(Locale.getDefault()),
                    style = Ds.caption.copy(fontSize = 9.sp, letterSpacing = 1.1.sp),
                    color = m.textCaption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = value,
                    style = Ds.value.copy(fontSize = 14.sp),
                    color = m.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------- 7. controls ----------

@Composable
private fun HomeControls(
    m: Material,
    settings: Settings,
    exactAlarmAllowed: Boolean,
    onAddWidget: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestExactAlarm: () -> Unit,
) {
    // The primary control carries the theme's control metal, which sits below
    // the hero metal in brightness: metal here is a highlight, not a wash over
    // the interface.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .dsControl(m, Ds.radiusSunk)
            .clickable(onClick = onAddWidget)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.action_add_widget).uppercase(Locale.getDefault()),
            style = Ds.value.copy(letterSpacing = 0.4.sp, fontWeight = FontWeight.Bold),
            color = m.onControl,
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ControlLink(stringResource(R.string.action_refresh), m.accent, onRefresh)
        ControlLink(stringResource(R.string.action_settings), m.textSecondary, onOpenSettings)
    }

    if (settings.useAutoLocation && settings.city == null) {
        Spacer(Modifier.height(12.dp))
        ControlLink(stringResource(R.string.action_grant_location), m.accent, onRequestLocation)
    }

    // Without the exact-alarm grant the minute tick degrades to an inexact one,
    // which Doze batches to roughly every 9-15 minutes. Say so and hand over the
    // settings page instead of letting the widget quietly drift.
    if (!exactAlarmAllowed) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.main_exact_alarm_warning),
            style = Ds.secondary.copy(fontSize = 12.sp),
            color = m.textMuted,
        )
        Spacer(Modifier.height(6.dp))
        ControlLink(stringResource(R.string.action_grant_exact_alarm), m.accent, onRequestExactAlarm)
    }

    Spacer(Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.main_hint_taps),
        style = Ds.secondary,
        color = m.textMuted,
    )
}

@Composable
private fun ControlLink(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        style = Ds.value,
        color = color,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
    )
}