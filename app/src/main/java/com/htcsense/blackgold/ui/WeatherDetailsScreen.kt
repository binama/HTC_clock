package com.htcsense.blackgold.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The weather details behind the widget's weather tap (reference sheet §3
 * "DETAILS (CURRENT)"). One screen, no navigation of its own: it is opened with
 * the current reading already in hand and closed with the system back gesture.
 *
 * Values the feed did not carry render as a dash rather than a zero: a missing
 * humidity is not "0 %", and inventing one would be the kind of confident wrong
 * number the rest of this app refuses to show.
 *
 * The chrome follows [LocalAppColors], so a Platinum/Carbon widget opens a
 * silver details screen, matching the reference's per-theme UI.
 */
@Composable
fun WeatherDetailsScreen(
    settings: Settings,
    weather: Weather?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = LocalAppColors.current
    val dash = "—"
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        AppTopBar(stringResource(R.string.details_title), onBack, onOpenSettings)

        Spacer(Modifier.height(16.dp))

        if (weather == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.main_no_data_yet), color = c.textMuted)
            }
            return@Column
        }

        // ---------- hero: icon, temperature, place, condition ----------
        val style = WeatherCodeMapper.style(weather.weatherCode, weather.isDay)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = style.iconRes),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
            )
            Spacer(Modifier.width(18.dp))
            Column {
                Text(
                    "${settings.temperature(weather.temperatureC)}°",
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                )
                Text(
                    stringResource(style.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textPrimary,
                )
                Text(
                    weather.cityName,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    letterSpacing = 1.5.sp,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------- the six detail rows from the reference ----------
        DetailRow(
            stringResource(R.string.detail_feels_like),
            weather.feelsLikeC?.let { "${settings.temperature(it)}°" } ?: dash,
        )
        DetailRow(
            stringResource(R.string.detail_humidity),
            weather.humidityPct?.let { stringResource(R.string.unit_percent, it) } ?: dash,
        )
        DetailRow(
            stringResource(R.string.detail_wind),
            weather.windKmh?.let { stringResource(R.string.unit_kmh, it.roundToInt().toString()) } ?: dash,
        )
        DetailRow(
            stringResource(R.string.detail_uv),
            weather.uvIndex?.let { it.roundToInt().toString() } ?: dash,
        )
        DetailRow(
            stringResource(R.string.detail_pressure),
            weather.pressureHpa?.let { stringResource(R.string.unit_hpa, it.roundToInt().toString()) } ?: dash,
        )
        DetailRow(
            stringResource(R.string.detail_visibility),
            weather.visibilityM?.let { stringResource(R.string.unit_km, (it / 1000.0).roundToInt().toString()) } ?: dash,
        )

        // ---------- hourly strip ----------
        if (weather.hourly.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.detail_hourly).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                color = c.accentDim,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(10.dp))
            val hourFormat = SimpleDateFormat("HH", Locale.getDefault())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                weather.hourly.forEach { point ->
                    val pointStyle = WeatherCodeMapper.style(point.weatherCode, point.isDay)
                    Column(
                        modifier = Modifier
                            .width(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface)
                            .border(1.dp, c.border.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            hourFormat.format(Date(point.at)),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                        Spacer(Modifier.height(6.dp))
                        Image(
                            painter = painterResource(id = pointStyle.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${settings.temperature(point.temperatureC)}°",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary,
                        )
                    }
                }
            }
        }

        // ---------- 10-day forecast strip ----------
        if (weather.daily.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.detail_daily).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                color = c.accentDim,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(10.dp))
            val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                weather.daily.forEachIndexed { index, day ->
                    val dayStyle = WeatherCodeMapper.style(day.weatherCode, isDay = true)
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface)
                            .border(1.dp, c.border.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .clickable { selectedDayIndex = index }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            dayFormat.format(Date(day.dateMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                        Spacer(Modifier.height(6.dp))
                        Image(
                            painter = painterResource(id = dayStyle.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${settings.temperature(day.maxC)}°",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                        )
                        Text(
                            "${settings.temperature(day.minC)}°",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.detail_tap_day_hint),
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
            )
        }

        Spacer(Modifier.height(28.dp))
    }

    selectedDayIndex?.let { index ->
        val daily = weather?.daily.orEmpty()
        if (daily.isNotEmpty()) {
            DailyForecastDialog(
                days = daily,
                initialPage = index.coerceIn(0, daily.lastIndex),
                settings = settings,
                onDismiss = { selectedDayIndex = null },
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface)
            .border(1.dp, c.border.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 17.sp,
            color = c.accentDim,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
        )
    }
}

/**
 * The hour-by-hour forecast for the tapped day, as a swipeable pager: a left/right
 * swipe (or the ‹ › buttons) slides to the previous/next day. Each page carries
 * that day's header (weekday, date, icon, range) plus its hourly list.
 */
@Composable
private fun DailyForecastDialog(
    days: List<DailyPoint>,
    initialPage: Int,
    settings: Settings,
    onDismiss: () -> Unit,
) {
    if (days.isEmpty()) return
    val c = LocalAppColors.current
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
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(28.dp))
                .background(c.surface)
                .border(1.dp, c.border.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            // day slider: ‹  N / M  ›  + swipe hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                ) {
                    Text("‹", color = c.accent, fontSize = 30.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "${pagerState.currentPage + 1} / ${days.size}",
                    color = c.textSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        if (pagerState.currentPage < days.size - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    enabled = pagerState.currentPage < days.size - 1,
                ) {
                    Text("›", color = c.accent, fontSize = 30.sp)
                }
            }
            Text(
                stringResource(R.string.detail_swipe_days_hint),
                color = c.textMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                val day = days[page]
                val dayDate = Date(day.dateMillis)
                val weekday = SimpleDateFormat("EEEE", locale).format(dayDate)
                val prettyDate = SimpleDateFormat("d MMMM", locale).format(dayDate)
                val hourStyle = WeatherCodeMapper.style(day.weatherCode, isDay = true)
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                weekday.replaceFirstChar { it.uppercase(locale) },
                                color = c.textPrimary,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(prettyDate, color = c.textMuted, fontSize = 17.sp)
                        }
                        Image(
                            painter = painterResource(id = hourStyle.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(60.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${settings.temperature(day.maxC)}°", color = c.accent, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            Text("${settings.temperature(day.minC)}°", color = c.textMuted, fontSize = 20.sp)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    if (day.hours.isEmpty()) {
                        Text(stringResource(R.string.main_no_data_yet), color = c.textMuted, fontSize = 17.sp)
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            day.hours.forEach { point ->
                                val pointStyle = WeatherCodeMapper.style(point.weatherCode, point.isDay)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        hourFormat.format(Date(point.at)),
                                        color = c.textSecondary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.width(46.dp),
                                    )
                                    Image(
                                        painter = painterResource(id = pointStyle.iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        stringResource(pointStyle.descriptionRes),
                                        color = c.textMuted,
                                        fontSize = 16.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "${settings.temperature(point.temperatureC)}°",
                                        color = c.textPrimary,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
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
