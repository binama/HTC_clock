package com.htcsense.blackgold.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.DailyPoint
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.weather.WeatherCodeMapper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Weather as a root tab, on the same primitives as Home, Alarm and Calendar.
 *
 * It used to be the one screen the Design System Pass never reached: its own
 * rounded corners, its own type scale, its own frames — and no root bar, so a
 * user who tapped the Weather tab had to go back to get anywhere else. Now it
 * sits in the same column as the other three: [dsScreen] field, [DsTopBar],
 * one [dsHero] surface, sunk rows, [AppBottomBar] with Weather lit.
 *
 * Nothing here is new design. Every block is the shape the accepted screens
 * already use, and the values the feed did not carry still render as a dash
 * rather than a confident zero.
 */
@Composable
fun WeatherScreen(
    settings: Settings,
    weather: Weather?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (RootTab) -> Unit,
) {
    val night = settings.dayNight.isNight(
        nowMs = Calendar.getInstance().timeInMillis,
        sunriseAt = weather?.sunriseAt,
        sunsetAt = weather?.sunsetAt,
    )
    val m = remember(settings.theme, night) { materialFor(settings.theme, night) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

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
                title = stringResource(R.string.details_title),
                onBack = onBack,
                onOpenSettings = onOpenSettings,
            )

            if (weather == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.main_no_data_yet),
                        style = Ds.value,
                        color = m.textMuted,
                    )
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(14.dp))
                WeatherHero(m = m, settings = settings, weather = weather)

                Spacer(Modifier.height(12.dp))
                DetailPanel(m = m, settings = settings, weather = weather)

                if (weather.hourly.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.detail_hourly), m)
                    Spacer(Modifier.height(8.dp))
                    HourlyStrip(m = m, settings = settings, weather = weather)
                }

                if (weather.daily.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.detail_daily), m)
                    Spacer(Modifier.height(8.dp))
                    DailyStrip(m = m, settings = settings, weather = weather) {
                        selectedDayIndex = it
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.detail_tap_day_hint),
                        style = Ds.secondary,
                        color = m.textMuted,
                    )
                }

                Spacer(Modifier.height(20.dp))
            }
        }

        AppBottomBar(selected = RootTab.Weather, material = m, onSelect = onNavigate)
    }

    selectedDayIndex?.let { index ->
        val days = weather?.daily.orEmpty()
        if (days.isNotEmpty()) {
            DailyForecastDialog(
                m = m,
                settings = settings,
                days = days,
                initialPage = index.coerceIn(0, days.lastIndex),
                onDismiss = { selectedDayIndex = null },
            )
        }
    }
}

// ---------- hero ----------

@Composable
private fun WeatherHero(m: Material, settings: Settings, weather: Weather) {
    val style = WeatherCodeMapper.style(weather.weatherCode, weather.isDay)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .dsHero(m)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(id = style.iconRes),
            contentDescription = null,
            modifier = Modifier.size(84.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${settings.temperature(weather.temperatureC)}°",
                style = Ds.hero.copy(brush = m.heroMetal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(style.descriptionRes),
                style = Ds.value.copy(letterSpacing = 0.8.sp),
                color = m.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = weather.cityName.uppercase(Locale.getDefault()),
                style = Ds.caption,
                color = m.textCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = weather.highC?.let {
                    stringResource(R.string.high_value, "${settings.temperature(it)}°")
                } ?: "—",
                style = Ds.secondary,
                color = m.textSecondary,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = weather.lowC?.let {
                    stringResource(R.string.low_value, "${settings.temperature(it)}°")
                } ?: "—",
                style = Ds.secondary,
                color = m.textMuted,
                maxLines = 1,
            )
        }
    }
}

// ---------- the six readings ----------

/** One sunk panel, six rows, a hairline under every row but the last. */
@Composable
private fun DetailPanel(m: Material, settings: Settings, weather: Weather) {
    val dash = "—"
    val rows = listOf(
        stringResource(R.string.detail_feels_like) to
            (weather.feelsLikeC?.let { "${settings.temperature(it)}°" } ?: dash),
        stringResource(R.string.detail_humidity) to
            (weather.humidityPct?.let { stringResource(R.string.unit_percent, it) } ?: dash),
        stringResource(R.string.detail_wind) to
            (weather.windKmh?.let {
                stringResource(R.string.unit_kmh, it.roundToInt().toString())
            } ?: dash),
        stringResource(R.string.detail_uv) to
            (weather.uvIndex?.let { it.roundToInt().toString() } ?: dash),
        stringResource(R.string.detail_pressure) to
            (weather.pressureHpa?.let {
                stringResource(R.string.unit_hpa, it.roundToInt().toString())
            } ?: dash),
        stringResource(R.string.detail_visibility) to
            (weather.visibilityM?.let {
                stringResource(R.string.unit_km, (it / 1000.0).roundToInt().toString())
            } ?: dash),
    )
    Column(modifier = Modifier.fillMaxWidth().dsSunk(m)) {
        rows.forEachIndexed { index, (label, value) ->
            DetailRow(
                m = m,
                label = label,
                value = value,
                last = index == rows.lastIndex,
            )
        }
    }
}

@Composable
private fun DetailRow(m: Material, label: String, value: String, last: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (last) Modifier
                else Modifier.drawBehind {
                    drawLine(
                        m.divider,
                        Offset(0f, size.height),
                        Offset(size.width, size.height),
                        1.dp.toPx(),
                    )
                },
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = Ds.value.copy(fontWeight = FontWeight.Medium),
            color = m.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = Ds.value.copy(fontWeight = FontWeight.SemiBold),
            color = m.textSecondary,
            maxLines = 1,
            textAlign = TextAlign.End,
        )
    }
}

// ---------- strips ----------

@Composable
private fun SectionLabel(text: String, m: Material) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = Ds.caption,
        color = m.textCaption,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun HourlyStrip(m: Material, settings: Settings, weather: Weather) {
    val hourFormat = SimpleDateFormat("HH", Locale.getDefault())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        weather.hourly.forEach { point ->
            val style = WeatherCodeMapper.style(point.weatherCode, point.isDay)
            Column(
                modifier = Modifier
                    .width(58.dp)
                    .dsSecondary(m, Ds.radiusTile)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = hourFormat.format(Date(point.at)),
                    style = Ds.caption,
                    color = m.textCaption,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Image(
                    painter = painterResource(id = style.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${settings.temperature(point.temperatureC)}°",
                    style = Ds.value.copy(fontSize = 14.sp),
                    color = m.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DailyStrip(
    m: Material,
    settings: Settings,
    weather: Weather,
    onSelect: (Int) -> Unit,
) {
    val locale = Locale.getDefault()
    val dayFormat = SimpleDateFormat("EEE", locale)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        weather.daily.forEachIndexed { index, day ->
            val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
            Column(
                modifier = Modifier
                    .width(62.dp)
                    .dsSecondary(m, Ds.radiusTile)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = dayFormat.format(Date(day.dateMillis)).uppercase(locale),
                    style = Ds.caption,
                    color = m.textCaption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Image(
                    painter = painterResource(id = style.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${settings.temperature(day.maxC)}°",
                    style = Ds.value,
                    color = m.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "${settings.temperature(day.minC)}°",
                    style = Ds.secondary,
                    color = m.textMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------- one day, hour by hour ----------

/**
 * The hour-by-hour forecast for the tapped day, as a swipeable pager.
 *
 * The dialog is the accepted Settings pattern: a [dsPrimary] panel, the theme's
 * own chevrons in sunk circles, and a height ceiling so a long list scrolls
 * instead of pushing the frame off screen at 1.3 font scale.
 */
@Composable
private fun DailyForecastDialog(
    m: Material,
    settings: Settings,
    days: List<DailyPoint>,
    initialPage: Int,
    onDismiss: () -> Unit,
) {
    if (days.isEmpty()) return
    val locale = Locale.getDefault()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { days.size })
    val hourFormat = SimpleDateFormat("HH", locale)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .dsPrimary(m)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PagerChevron(m, glyph = "‹", enabled = pagerState.currentPage > 0) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${days.size}",
                    style = Ds.value,
                    color = m.textSecondary,
                )
                PagerChevron(m, glyph = "›", enabled = pagerState.currentPage < days.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.detail_swipe_days_hint),
                style = Ds.secondary,
                color = m.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
            ) { page ->
                val day = days[page]
                val dayDate = Date(day.dateMillis)
                val weekday = SimpleDateFormat("EEEE", locale).format(dayDate)
                val prettyDate = SimpleDateFormat("d MMMM", locale).format(dayDate)
                val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
                Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = weekday.replaceFirstChar { it.uppercase(locale) },
                                style = Ds.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                color = m.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = prettyDate,
                                style = Ds.secondary,
                                color = m.textMuted,
                                maxLines = 1,
                            )
                        }
                        Image(
                            painter = painterResource(id = style.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${settings.temperature(day.maxC)}°",
                                style = Ds.value.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                                color = m.textPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = "${settings.temperature(day.minC)}°",
                                style = Ds.secondary,
                                color = m.textMuted,
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (day.hours.isEmpty()) {
                        Text(
                            stringResource(R.string.main_no_data_yet),
                            style = Ds.value,
                            color = m.textMuted,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            day.hours.forEachIndexed { index, point ->
                                val pointStyle = WeatherCodeMapper.style(point.weatherCode, point.isDay)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (index == 0) Modifier
                                            else Modifier.drawBehind {
                                                drawLine(
                                                    m.divider,
                                                    Offset(0f, 0f),
                                                    Offset(size.width, 0f),
                                                    1.dp.toPx(),
                                                )
                                            },
                                        )
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = hourFormat.format(Date(point.at)),
                                        style = Ds.value,
                                        color = m.textSecondary,
                                        modifier = Modifier.width(40.dp),
                                        maxLines = 1,
                                    )
                                    Image(
                                        painter = painterResource(id = pointStyle.iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(30.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(pointStyle.descriptionRes),
                                        style = Ds.secondary,
                                        color = m.textMuted,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${settings.temperature(point.temperatureC)}°",
                                        style = Ds.value,
                                        color = m.textPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PagerChevron(m: Material, glyph: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .then(if (enabled) Modifier.dsSunk(m, CircleShape) else Modifier)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            color = if (enabled) m.accent else m.textCaption,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
