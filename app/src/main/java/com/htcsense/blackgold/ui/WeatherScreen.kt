package com.htcsense.blackgold.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.DailyPoint
import com.htcsense.blackgold.data.HourPoint
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.data.WeatherSource
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.weather.WeatherCodeMapper
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
    selectedDay: Long?,
    selectedHour: Long?,
    forecastLaunch: Int,
    onSelectDay: (Long?) -> Unit,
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.main_no_data_yet),
                        style = Ds.value,
                        color = m.textMuted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.main_weather_empty_hint),
                        style = Ds.secondary,
                        color = m.textCaption,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(14.dp))
                CurrentWeatherPanels(m, settings, weather)

                if (weather.hourly.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.detail_hourly), m)
                    Spacer(Modifier.height(8.dp))
                    HourlyStrip(m, settings, weather, selectedHour, forecastLaunch)
                }

                if (weather.daily.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.detail_daily), m)
                    Spacer(Modifier.height(8.dp))
                    DailyStrip(m = m, settings = settings, weather = weather) { day ->
                        onSelectDay(weather.forecastDate(day.dateMillis).toEpochDay())
                    }
                }

                if (settings.weatherSource == WeatherSource.MET_NORWAY) {
                    Spacer(Modifier.height(12.dp))
                    MetNorwayCredit(m)
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        AppBottomBar(selected = RootTab.Weather, material = m, onSelect = onNavigate)
    }

    if (weather != null && selectedDay != null) {
        val index = weather.daily.indexOfFirst { weather.forecastDate(it.dateMillis).toEpochDay() == selectedDay }
        if (index >= 0) {
            key(selectedDay, forecastLaunch) {
                DailyForecastDialog(
                    m = m,
                    settings = settings,
                    weather = weather,
                    initialPage = index,
                    onDismiss = { onSelectDay(null) },
                )
            }
        }
    }
}

@Composable
private fun MetNorwayCredit(material: Material) {
    val provider = stringResource(R.string.weather_met_norway_credit)
    val adapted = stringResource(R.string.weather_met_norway_adapted)
    val links = TextLinkStyles(style = SpanStyle(color = material.accent))
    Text(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://www.met.no/en", links)) { append(provider) }
            append(" · ")
            withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/", links)) { append("CC BY 4.0") }
            append(" · ")
            append(adapted)
        },
        style = Ds.secondary,
        color = material.textSecondary,
    )
}

// ---------- hero ----------

@Composable
private fun CurrentWeatherPanels(m: Material, settings: Settings, weather: Weather) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 335.dp && fontScale <= 1.15f) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrentWeatherTile(m, settings, weather, Modifier.weight(0.92f).fillMaxHeight())
                DetailPanel(m, settings, weather, Modifier.weight(1.08f).fillMaxHeight(), compact = true)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WeatherHero(m, settings, weather)
                DetailPanel(m, settings, weather)
            }
        }
    }
}

@Composable
private fun CurrentWeatherTile(m: Material, settings: Settings, weather: Weather, modifier: Modifier) {
    val style = WeatherCodeMapper.style(weather.weatherCode, weather.isDay)
    val format = android.text.format.DateFormat.getMediumDateFormat(androidx.compose.ui.platform.LocalContext.current)
    Column(modifier.fillMaxWidth().dsHero(m).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherArt(
                artwork = style.artwork,
                modifier = Modifier.size(68.dp),
                animate = true,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.temp_value, settings.temperature(weather.temperatureC)),
                style = Ds.hero.copy(fontSize = 38.sp, lineHeight = 42.sp, brush = m.heroMetal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(stringResource(style.descriptionRes), style = Ds.secondary, color = m.textSecondary)
        Spacer(Modifier.height(12.dp))
        Text(
            weather.cityName.uppercase(Locale.getDefault()),
            style = Ds.value,
            color = m.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(format.format(Date(weather.fetchedAt)), style = Ds.secondary, color = m.textSecondary)
        Spacer(Modifier.height(5.dp))
        Text(
            listOfNotNull(
                weather.highC?.let { stringResource(R.string.high_value, "${settings.temperature(it)}°") },
                weather.lowC?.let { stringResource(R.string.low_value, "${settings.temperature(it)}°") },
            ).joinToString("  "),
            style = Ds.secondary,
            color = m.textSecondary,
        )
    }
}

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
        WeatherArt(
            artwork = style.artwork,
            modifier = Modifier.size(94.dp),
            animate = true,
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
private fun DetailPanel(
    m: Material,
    settings: Settings,
    weather: Weather,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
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
    Column(modifier = modifier.fillMaxWidth().dsPrimary(m)) {
        rows.forEachIndexed { index, (label, value) ->
            DetailRow(
                m = m,
                label = label,
                value = value,
                last = index == rows.lastIndex,
                compact = compact,
            )
        }
    }
}

@Composable
private fun DetailRow(m: Material, label: String, value: String, last: Boolean, compact: Boolean) {
    val type = if (compact) Ds.secondary else Ds.value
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
            .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 9.dp else 13.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = type.copy(fontWeight = FontWeight.Medium),
            color = m.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = if (compact) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = type.copy(fontWeight = FontWeight.SemiBold),
            color = m.accent,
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
private fun HourlyStrip(
    m: Material,
    settings: Settings,
    weather: Weather,
    selectedHour: Long?,
    forecastLaunch: Int,
) {
    val zone = TimeZone.getTimeZone(weather.forecastZone)
    val requester = remember(selectedHour) { BringIntoViewRequester() }
    var selectedHourPlaced by remember(selectedHour) { mutableStateOf(false) }
    LaunchedEffect(selectedHourPlaced, forecastLaunch, requester) {
        if (selectedHourPlaced) requester.bringIntoView()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        weather.hourly.forEach { point ->
            val style = WeatherCodeMapper.style(point.weatherCode, point.isDay)
            val time = DateTimeUtils.timeLine(point.at, settings.use24Hour, zone = zone)
            val temperature = "${settings.temperature(point.temperatureC)}°"
            val highlight = if (point.at == selectedHour) {
                val description = stringResource(
                    R.string.detail_selected_hour,
                    time,
                    stringResource(style.descriptionRes),
                    temperature,
                )
                Modifier
                    .bringIntoViewRequester(requester)
                    .onGloballyPositioned { selectedHourPlaced = true }
                    .clearAndSetSemantics { contentDescription = description }
                    .border(1.dp, m.accent, Ds.radiusTile)
            } else Modifier
            Column(
                modifier = Modifier
                    .width(92.dp)
                    .heightIn(min = 146.dp)
                    .dsSecondary(m, Ds.radiusTile)
                    .then(highlight)
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = time,
                    style = Ds.value.copy(fontSize = 15.sp),
                    color = m.textCaption,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Image(
                    painter = painterResource(id = style.artwork.drawable()),
                    contentDescription = null,
                    modifier = Modifier.size(58.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = temperature,
                    style = Ds.value.copy(fontSize = 18.sp),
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
    onSelect: (DailyPoint) -> Unit,
) {
    val locale = Locale.getDefault()
    val dayFormat = DateTimeFormatter.ofPattern("EEE", locale)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        weather.daily.forEach { day ->
            val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
            Column(
                modifier = Modifier
                    .width(116.dp)
                    .heightIn(min = 166.dp)
                    .dsSecondary(m, Ds.radiusTile)
                    .clickable { onSelect(day) }
                    .padding(horizontal = 8.dp, vertical = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = dayFormat.format(weather.forecastDate(day.dateMillis)).uppercase(locale),
                    style = Ds.value.copy(fontSize = 15.sp),
                    color = m.textCaption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Image(
                    painter = painterResource(id = style.artwork.drawable()),
                    contentDescription = null,
                    modifier = Modifier.size(70.dp),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${settings.temperature(day.maxC)}°", style = Ds.value.copy(fontSize = 19.sp), color = m.accent, maxLines = 1)
                    Text("${settings.temperature(day.minC)}°", style = Ds.secondary.copy(fontSize = 15.sp), color = m.textSecondary, maxLines = 1)
                }
            }
        }
    }
}

// ---------- one day, hour by hour ----------

/**
 * The hour-by-hour forecast for the tapped day, as a swipeable pager.
 *
 * The dialog is the accepted Settings pattern: a [dsPrimary] panel, the theme's
 * own chevrons in sunk circles and a bounded list that scrolls inside the panel.
 */
@Composable
private fun DailyForecastDialog(
    m: Material,
    settings: Settings,
    weather: Weather,
    initialPage: Int,
    onDismiss: () -> Unit,
) {
    val days = weather.daily
    val locale = Locale.getDefault()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { days.size })
    val zone = TimeZone.getTimeZone(weather.forecastZone)
    val hourFormat = SimpleDateFormat("HH:mm", locale).apply { timeZone = zone }
    val weekdayFormat = DateTimeFormatter.ofPattern("EEEE", locale)
    val dateFormat = DateTimeFormatter.ofPattern("d MMMM", locale)
    val tempFormat = if (settings.useFahrenheit) R.string.temp_value_f else R.string.temp_value

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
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
                key = { days[it].dateMillis },
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { page ->
                val day = days[page]
                val dayDate = weather.forecastDate(day.dateMillis)
                val weekday = weekdayFormat.format(dayDate)
                val prettyDate = dateFormat.format(dayDate)
                val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
                Column(modifier = Modifier.fillMaxSize().padding(top = 10.dp)) {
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
                            painter = painterResource(id = style.artwork.drawable()),
                            contentDescription = null,
                            modifier = Modifier.size(68.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(tempFormat, settings.temperature(day.maxC)),
                                style = Ds.value.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                                color = m.textPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(tempFormat, settings.temperature(day.minC)),
                                style = Ds.secondary,
                                color = m.textMuted,
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    DayHourlyList(
                        m = m,
                        settings = settings,
                        day = day,
                        hourFormat = hourFormat,
                        zone = zone,
                        isCurrentPage = pagerState.currentPage == page,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * One day's hour-by-hour list. On the current calendar day it marks "now"
 * (date + hour, same zone as display) and, only on first open / return to
 * today's page, scrolls so 1–2 previous hours stay in view. Manual scrolling
 * is never overridden.
 */
@Composable
private fun DayHourlyList(
    m: Material,
    settings: Settings,
    day: DailyPoint,
    hourFormat: SimpleDateFormat,
    zone: TimeZone,
    isCurrentPage: Boolean,
    modifier: Modifier = Modifier,
) {
    if (day.hours.isEmpty()) {
        Text(
            stringResource(R.string.main_no_data_yet),
            style = Ds.value,
            color = m.textMuted,
        )
        return
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val nowMsState = rememberUpdatedState(nowMs)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) nowMs = System.currentTimeMillis()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance(zone).apply { timeInMillis = now }
            cal.add(Calendar.MINUTE, 1)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            delay((cal.timeInMillis - now).coerceAtLeast(1_000L))
            nowMs = System.currentTimeMillis()
        }
    }

    val today = forecastLocalDate(nowMsState.value, zone)
    val currentHour = forecastHourOfDay(nowMsState.value, zone)
    val isToday = forecastLocalDate(day.dateMillis, zone) == today
    val nowIndex = if (isToday) {
        day.hours.indexOfFirst { point ->
            forecastLocalDate(point.at, zone) == today &&
                forecastHourOfDay(point.at, zone) == currentHour
        }
    } else -1

    val listState = rememberLazyListState()

    // Auto-scroll only when the user lands on today's page (initial or swiped
    // back from another day). Never after manual scroll / hour change.
    // Index-based via LazyListState: taller NOW row still lands near center
    // with 1-2 previous hours in view (no pixel hacks).
    LaunchedEffect(isCurrentPage, isToday) {
        if (isCurrentPage && isToday && nowIndex >= 0) {
            listState.animateScrollToItem((nowIndex - 1).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(day.hours, key = { _, point -> point.at }) { index, point ->
            val pointStyle = WeatherCodeMapper.style(point.weatherCode, point.isDay)
            val isNow = index == nowIndex
            HourlyForecastRow(
                m = m,
                settings = settings,
                point = point,
                pointStyle = pointStyle,
                hourFormat = hourFormat,
                showDivider = index != 0,
                isNow = isNow,
            )
        }
    }
}

@Composable
private fun HourlyForecastRow(
    m: Material,
    settings: Settings,
    point: HourPoint,
    pointStyle: WeatherCodeMapper.Style,
    hourFormat: SimpleDateFormat,
    showDivider: Boolean,
    isNow: Boolean,
) {
    val spec = remember(settings.theme, m) { nowHighlightSpec(settings.theme, m) }
    val shape = RoundedCornerShape(14.dp)
    val rowModifier = Modifier
        .fillMaxWidth()
        .then(
            if (showDivider && !isNow) Modifier.drawBehind {
                drawLine(m.divider, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            } else Modifier,
        )
        .then(
            if (isNow) Modifier
                .padding(vertical = 4.dp)
                .shadow(8.dp, shape, clip = false, ambientColor = spec.glow, spotColor = spec.glow)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(spec.surfaceTop, spec.surfaceBottom)), shape)
                .border(BorderStroke(1.dp, spec.hairline), shape)
                .padding(horizontal = 12.dp, vertical = 12.dp)
            else Modifier.padding(vertical = 10.dp),
        )

    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.widthIn(min = 56.dp).padding(end = 8.dp)) {
            Text(
                text = hourFormat.format(Date(point.at)),
                style = Ds.value.copy(
                    fontSize = if (isNow) 19.sp else Ds.value.fontSize,
                    fontWeight = if (isNow) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (isNow) m.textPrimary else m.textSecondary,
                maxLines = 1,
            )
            if (isNow) {
                Text(
                    text = stringResource(R.string.detail_hourly_now).uppercase(Locale.getDefault()),
                    style = Ds.caption.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                    ),
                    color = spec.label,
                    maxLines = 1,
                )
            }
        }
        WeatherArt(
            artwork = pointStyle.artwork,
            modifier = Modifier.size(if (isNow) 54.dp else 44.dp),
            animate = isNow,
        )
        Spacer(Modifier.width(if (isNow) 14.dp else 12.dp))
        Text(
            text = stringResource(pointStyle.descriptionRes),
            style = Ds.secondary.copy(fontSize = if (isNow) 18.sp else 16.sp),
            color = if (isNow) m.textPrimary else m.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${settings.temperature(point.temperatureC)}°",
            style = Ds.value.copy(
                fontSize = if (isNow) 20.sp else Ds.value.fontSize,
                fontWeight = if (isNow) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = m.textPrimary,
            maxLines = 1,
        )
    }
}

private data class NowHighlightSpec(
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val hairline: Brush,
    val glow: Color,
    val label: Color,
)

/** Theme-specific "now" highlight: warm gold / cool silver / dark gunmetal. */
private fun nowHighlightSpec(theme: WidgetTheme, m: Material): NowHighlightSpec = when (theme) {
    WidgetTheme.PLATINUM, WidgetTheme.CLASSIC -> NowHighlightSpec(
        surfaceTop = m.panelLift.copy(alpha = 0.98f),
        surfaceBottom = m.panel.copy(alpha = 0.94f),
        hairline = Brush.horizontalGradient(
            listOf(
                Color(0x33E9EEF5),
                Color(0xCCE2E8F0),
                Color(0x66B8C4D4),
                Color(0x22E9EEF5),
            ),
        ),
        glow = Color(0x2EC8D4E4),
        label = Color(0xFFDCE4EE),
    )

    WidgetTheme.CARBON, WidgetTheme.AMOLED -> NowHighlightSpec(
        surfaceTop = Color(0xFF2C2E33).copy(alpha = 0.96f),
        surfaceBottom = Color(0xFF1C1E22).copy(alpha = 0.96f),
        hairline = Brush.horizontalGradient(
            listOf(
                Color(0x225C6470),
                Color(0xAA848C98),
                Color(0x4468707C),
                Color(0x225C6470),
            ),
        ),
        glow = Color(0x1C505864),
        label = Color(0xFFB4BCC8),
    )

    else -> NowHighlightSpec(
        surfaceTop = m.panelLift.copy(alpha = 0.98f),
        surfaceBottom = m.panel.copy(alpha = 0.94f),
        hairline = Brush.horizontalGradient(
            listOf(
                Color(0x33F5E2B8),
                Color(0xD9E8C46A),
                Color(0x66D4A84A),
                Color(0x22F5E2B8),
            ),
        ),
        glow = Color(0x2ED4A84A),
        label = m.accent,
    )
}

/** The forecast day and hour use the same zone as the weather feed. */
private fun forecastLocalDate(epochMs: Long, zone: TimeZone): java.time.LocalDate =
    java.time.Instant.ofEpochMilli(epochMs).atZone(zone.toZoneId()).toLocalDate()

private fun forecastHourOfDay(epochMs: Long, zone: TimeZone): Int =
    Calendar.getInstance(zone).apply { timeInMillis = epochMs }.get(Calendar.HOUR_OF_DAY)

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
