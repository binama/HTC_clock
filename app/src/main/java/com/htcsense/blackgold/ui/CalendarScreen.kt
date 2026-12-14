package com.htcsense.blackgold.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.CalendarEvent
import com.htcsense.blackgold.data.CalendarReminder
import com.htcsense.blackgold.data.EventRepository
import com.htcsense.blackgold.data.NationalHolidays
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.data.WeatherLocation
import com.htcsense.blackgold.receiver.CalendarReminders
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.util.LocationUtils
import com.htcsense.blackgold.weather.WeatherCodeMapper
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

/** Monday-first, the order the widget's date row already implies. */
private val WEEK = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
)

/** The selected disc's light, from the mockups' `0 0 14px`. */
private val SELECTED_GLOW = 14.dp
private val WEEKEND_RED = Color(0xFFFF8885)
private val WEEKEND_SELECTED_RED = Color(0xFF72151D)
private val WEEKEND_SELECTED_DISC = Color(0xFFFFCECC)
private val HOLIDAY_GOLD = Color(0xFFE6B951)

private fun DayOfWeek.isWeekend() = this == DayOfWeek.SATURDAY || this == DayOfWeek.SUNDAY

/**
 * The month calendar, on the Design System Pass layout.
 *
 * The approved blocks in order: header, month with its steppers, weekday row,
 * the month grid, the selected-day card, that day's events, Upcoming, root bar.
 * The screen scrolls on purpose — a six-row month plus a card plus events does
 * not fit above the fold on any phone, and the alternative was to shrink the
 * grid. What the first viewport has to hold is the month, the grid, the
 * selection and the beginning of the day's entries, so a dot in the grid can be
 * tied to a line below it without scrolling.
 *
 * TODAY and SELECTED are two marks, not one: today is a ring, selection is the
 * filled control metal. When a day is both, the disc keeps the priority and the
 * ring moves outside it, so neither fact is lost. The card names only the
 * selected date, which is the date the grid marks, which is the date the events
 * belong to — one day, stated three times consistently.
 *
 * Events come from [EventRepository], the app's local calendar.
 *
 * [month] and [selected] come from outside. They used to be `remember`ed here,
 * which meant the selection was thrown away every time the user switched to
 * another tab and back — the screen was rebuilt, and with it the day they had
 * just tapped. The activity owns them now, for as long as the process lives.
 */
@Composable
fun CalendarScreen(
    settings: Settings,
    weather: Weather?,
    eventRepository: EventRepository,
    month: YearMonth,
    selected: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (RootTab) -> Unit,
) {
    val locale = Locale.getDefault()
    val today = LocalDate.now()
    val events by eventRepository.events.collectAsState()
    val context = LocalContext.current
    val eventList = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) CalendarReminders.refresh(context)
    }

    val goTo: (YearMonth) -> Unit = { target ->
        onMonthChange(target)
        scope.launch { eventList.scrollToItem(0) }
    }

    val night = settings.dayNight.isNight(
        nowMs = Calendar.getInstance().timeInMillis,
        sunriseAt = weather?.sunriseAt,
        sunsetAt = weather?.sunsetAt,
    )
    val m = remember(settings.theme, night) { materialFor(settings.theme, night) }
    val needsCountryLookup = settings.showNationalHolidays && settings.useAutoLocation &&
        (weather?.location != WeatherLocation.Automatic || weather.countryCode == null)
    val detectedCountry = if (needsCountryLookup) {
        val country by produceState<String?>(null, context, locale) {
            val fix = LocationUtils.lastKnownLocation(context)
            value = fix?.let { LocationUtils.addressAt(context, it, locale)?.countryCode }
        }
        country
    } else null
    val holidays = NationalHolidays.forLocation(settings, weather, detectedCountry)
    val selectedHoliday = holidays?.nameOn(selected)?.let { stringResource(it) }

    val eventDays = remember(events, month) {
        val start = month.atDay(1).minusDays(6)
        val end = month.atEndOfMonth().plusDays(14)
        events.mapNotNull { it.nextOccurrence(start)?.takeUnless { date -> date.isAfter(end) } }.toSet()
    }
    val selectedEvents = remember(events, selected) {
        CalendarEvent.sorted(events.filter { it.nextOccurrence(selected) == selected })
    }
    val selectFromCalendar: (LocalDate) -> Unit = { date ->
        onSelect(date)
        onMonthChange(YearMonth.from(date))
        scope.launch { eventList.scrollToItem(0) }
    }

    val upcoming = remember(events, today) {
        CalendarEvent.sorted(events.mapNotNull { event -> event.nextOccurrence(today)?.let { event.copy(date = it) } })
    }

    Column(modifier = Modifier.fillMaxSize().dsScreen(m)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .statusBarsPadding()
                .padding(horizontal = 18.dp),
        ) {
            DsTopBar(
                m = m,
                title = stringResource(R.string.calendar_title),
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                titleStyle = Ds.title.copy(fontSize = 24.sp),
            )

            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val calendarMaxHeight = maxHeight * 0.68f
                Column {
                    // Give the event list room even in landscape or at a large font scale.
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = calendarMaxHeight)
                            .dsHero(m).verticalScroll(rememberScrollState()),
                    ) {
                        MonthHeader(
                            material = m,
                            month = month,
                            locale = locale,
                            onPrevious = { goTo(month.minusMonths(1)) },
                            onNext = { goTo(month.plusMonths(1)) },
                        )
                        MonthPanel(m, month, today, selected, eventDays, holidays, locale, selectFromCalendar)
                    }

                    Spacer(Modifier.height(12.dp))
                    LazyColumn(state = eventList, modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (YearMonth.from(selected) == month) item {
                            SelectedDayCard(
                                material = m,
                                settings = settings,
                                weather = weather,
                                date = selected,
                                today = today,
                                events = selectedEvents,
                                holidayName = selectedHoliday,
                                locale = locale,
                                onAdd = { editingId = 0L },
                                onEdit = { editingId = it.id },
                            )
                        } else item {
                            Text(
                                stringResource(R.string.calendar_pick_date),
                                style = Ds.value,
                                color = m.textSecondary,
                                modifier = Modifier.fillMaxWidth().dsPrimary(m).padding(16.dp),
                            )
                        }
                        if (upcoming.isNotEmpty()) {
                            upcomingEvents(m, settings, upcoming, locale, selectFromCalendar)
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }

        AppBottomBar(selected = RootTab.Calendar, material = m, onSelect = onNavigate, labelFontSize = 11.sp)
    }

    val eventToEdit = events.firstOrNull { it.id == editingId }
    if (editingId == 0L || eventToEdit != null) {
        EventEditor(
            event = eventToEdit,
            selected = selected,
            onDismiss = { editingId = null },
            onSave = { date, title, reminder ->
                eventRepository.save(eventToEdit, date, title, reminder)
                editingId = null
                selectFromCalendar(date)
                CalendarReminders.refresh(context)
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDelete = eventToEdit?.let { event ->
                {
                    eventRepository.remove(event.id)
                    CalendarReminders.refresh(context)
                    editingId = null
                }
            },
        )
    }
}

@Composable
private fun EventEditor(
    event: CalendarEvent?,
    selected: LocalDate,
    onDismiss: () -> Unit,
    onSave: (LocalDate, String, CalendarReminder) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    var title by rememberSaveable(event?.id) { mutableStateOf(event?.title.orEmpty()) }
    var birthday by rememberSaveable(event?.id) { mutableStateOf(event?.reminder == CalendarReminder.BIRTHDAY) }
    var dateValue by rememberSaveable(event?.id) { mutableStateOf((event?.date ?: selected).toEpochDay()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(dateValue)
    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.calendar_delete_confirm), fontSize = 26.sp) },
            confirmButton = {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.calendar_delete), fontSize = 16.sp) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(android.R.string.cancel), fontSize = 16.sp)
                }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(if (event == null) R.string.calendar_add_event else R.string.calendar_edit_event),
                fontSize = 26.sp,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = {
                        Text(
                            stringResource(if (birthday) R.string.calendar_person_name else R.string.calendar_event_name),
                            fontSize = 16.sp,
                        )
                    },
                    textStyle = Ds.value.copy(fontSize = 18.sp),
                    singleLine = true,
                )
                TextButton(onClick = {
                    android.app.DatePickerDialog(context, { _, year, month, day ->
                        dateValue = LocalDate.of(year, month + 1, day).toEpochDay()
                    }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                }) {
                    Text(
                        date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)),
                        fontSize = 16.sp,
                    )
                }
                Column(Modifier.selectableGroup()) {
                    listOf(false to R.string.calendar_regular_event, true to R.string.calendar_repeat_birthday)
                        .forEach { (isBirthday, label) ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                    selected = birthday == isBirthday,
                                    role = Role.RadioButton,
                                    onClick = { birthday = isBirthday },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = birthday == isBirthday, onClick = null)
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(label), fontSize = 17.sp)
                            }
                        }
                }
                if (onDelete != null) TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.calendar_delete), fontSize = 16.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onSave(date, title.trim(), if (birthday) CalendarReminder.BIRTHDAY else CalendarReminder.EVENT)
            }) { Text(stringResource(R.string.calendar_save), fontSize = 16.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel), fontSize = 16.sp) }
        },
    )
}

/** `‹  NOVEMBER 2026  ›` — the month in the theme's hero metal, not the accent. */
@Composable
private fun MonthHeader(
    material: Material,
    month: YearMonth,
    locale: Locale,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonthChevron(material, glyph = "‹", description = stringResource(R.string.calendar_prev_month), onClick = onPrevious)
        BasicText(
            text = monthTitle(month, locale) + " ${month.year}",
            style = Ds.title.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                brush = material.heroMetal,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 23.sp, stepSize = 0.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MonthChevron(material, glyph = "›", description = stringResource(R.string.calendar_next_month), onClick = onNext)
    }
}

@Composable
private fun MonthChevron(material: Material, glyph: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(material.panel)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = material.accent, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Weekday row plus the whole month grid, on one elevated panel. */
@Composable
private fun MonthPanel(
    material: Material,
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    eventDays: Set<LocalDate>,
    holidays: NationalHolidays?,
    locale: Locale,
    onSelect: (LocalDate) -> Unit,
) {
    val firstOfMonth = month.atDay(1)
    val leading = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val rows = (leading + month.lengthOfMonth() + 6) / 7

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            WEEK.forEach { day ->
                val fullName = day.getDisplayName(TextStyle.FULL, locale)
                BasicText(
                    text = day.getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                        .semantics { contentDescription = fullName },
                    style = Ds.value.copy(
                        color = if (day.isWeekend()) WEEKEND_RED else material.textPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        textAlign = TextAlign.Center,
                    ),
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 18.sp, stepSize = 0.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            repeat(rows) { r ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    repeat(7) { col ->
                        val date = firstOfMonth.plusDays((r * 7 + col - leading).toLong())
                        DayCell(
                            modifier = Modifier.weight(1f),
                            material = material,
                            date = date,
                            inMonth = YearMonth.from(date) == month,
                            isToday = date == today && YearMonth.from(date) == month,
                            isSelected = date == selected && YearMonth.from(date) == month,
                            hasEvent = date in eventDays,
                            holidayName = holidays?.nameOn(date)?.let { stringResource(it) },
                            onClick = { onSelect(date) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    modifier: Modifier,
    material: Material,
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    hasEvent: Boolean,
    holidayName: String?,
    onClick: () -> Unit,
) {
    val weekend = date.dayOfWeek.isWeekend()
    // Keep a bounded cell so the selected disc resolves to the grid size.
    Box(
        modifier = modifier
            .height(44.dp)
            .padding(1.dp)
            .drawBehind {
                if (holidayName != null) {
                    val width = 2.dp.toPx()
                    drawCircle(
                        color = HOLIDAY_GOLD,
                        radius = ((size.minDimension - width) / 2f).coerceAtLeast(0f),
                        style = Stroke(width),
                    )
                }
            }
            .semantics { contentDescription = if (holidayName == null) date.toString() else "$date, $holidayName" }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .shadow(
                        SELECTED_GLOW, CircleShape, clip = false,
                        ambientColor = material.glow, spotColor = material.glow,
                    )
                    .clip(CircleShape)
                    .then(
                        if (weekend) Modifier.background(WEEKEND_SELECTED_DISC)
                        else Modifier.background(material.controlMetal),
                    ),
            )
            if (isToday) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .border(1.5.dp, material.accent, CircleShape),
                )
            }
        } else if (isToday) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .border(1.5.dp, material.accent.copy(alpha = 0.75f), CircleShape),
            )
        }

        Text(
            text = "${date.dayOfMonth}",
            fontSize = 18.sp,
            fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = when {
                weekend && isSelected -> WEEKEND_SELECTED_RED
                weekend -> WEEKEND_RED.copy(alpha = if (inMonth) 1f else 0.78f)
                isSelected -> material.onControl
                isToday -> material.accent
                inMonth -> material.textPrimary
                else -> material.textCaption
            },
            maxLines = 1,
            textAlign = TextAlign.Center,
        )

        if (hasEvent) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) material.onControl else material.accent),
            )
        }
    }
}

/**
 * The selected day: its date, its weather where the forecast reaches, and either
 * its events or the empty state.
 */
@Composable
private fun SelectedDayCard(
    material: Material,
    settings: Settings,
    weather: Weather?,
    date: LocalDate,
    today: LocalDate,
    events: List<CalendarEvent>,
    holidayName: String?,
    locale: Locale,
    onAdd: () -> Unit,
    onEdit: (CalendarEvent) -> Unit,
) {
    val day = weather?.let { forecast ->
        forecast.daily.firstOrNull { forecast.forecastDate(it.dateMillis) == date }
    }

    Column(modifier = Modifier.fillMaxWidth().dsPrimary(material).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = (prettyDate(date, locale) + " · " +
                        stringResource(
                            if (date == today) R.string.calendar_today else R.string.calendar_selected,
                        )).uppercase(locale),
                    style = Ds.value.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    color = material.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (day != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = stringResource(WeatherCodeMapper.style(day.weatherCode, isDay = true).descriptionRes),
                        style = Ds.value.copy(fontSize = 18.sp),
                        color = material.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (day != null) {
                Spacer(Modifier.width(6.dp))
                Image(
                    painter = painterResource(WeatherCodeMapper.style(day.weatherCode, isDay = true).artwork.drawable()),
                    contentDescription = null,
                    modifier = Modifier.size(width = 56.dp, height = 52.dp),
                )
                Text(
                    text = "${day.maxC.toInt()}°",
                    style = Ds.hero.copy(
                        fontSize = 44.sp,
                        letterSpacing = (-1).sp,
                        lineHeight = 46.sp,
                        brush = material.heroMetal,
                    ),
                    modifier = Modifier.padding(start = 12.dp),
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (holidayName != null) {
            Column(
                modifier = Modifier.fillMaxWidth().dsSunk(material).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(R.string.calendar_national_holiday), style = Ds.secondary, color = material.textSecondary)
                Text(holidayName, style = Ds.title, color = material.textPrimary)
            }
            if (events.isNotEmpty()) Spacer(Modifier.height(8.dp))
        }
        if (events.isEmpty() && holidayName == null) {
            Box(
                modifier = Modifier.fillMaxWidth().dsSunk(material).padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.calendar_no_events),
                    style = Ds.secondary.copy(fontSize = 16.sp),
                    color = material.textSecondary,
                )
            }
        } else if (events.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().dsSunk(material)) {
                events.forEachIndexed { index, event ->
                    EventRow(
                        material = material,
                        time = eventTime(event, settings, locale, withDay = false),
                        title = event.title,
                        first = index == 0,
                        expanded = true,
                        modifier = Modifier.clickable { onEdit(event) },
                    )
                }
            }
        }
        TextButton(onClick = onAdd) {
            Text(stringResource(R.string.calendar_add_event), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Upcoming entries from today on. Tapping one opens its day in the same list. */
private fun LazyListScope.upcomingEvents(
    material: Material,
    settings: Settings,
    events: List<CalendarEvent>,
    locale: Locale,
    onSelect: (LocalDate) -> Unit,
) {
    item {
        Text(
            text = stringResource(R.string.calendar_upcoming).uppercase(locale),
            style = Ds.value.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = material.textPrimary,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp, start = 4.dp),
        )
    }
    itemsIndexed(events, key = { _, event -> event.id }) { index, event ->
        EventRow(
            material = material,
            time = eventTime(event, settings, locale, withDay = true),
            title = event.title,
            first = index == 0,
            modifier = Modifier.background(material.panelSunk).clickable { onSelect(event.date) },
        )
    }
}

/**
 * One event: a hairline metal bar, the time in accent, the title under it.
 *
 * The divider is drawn on the row rather than between rows so a list of one and
 * a list of five start and end at the same inset.
 */
@Composable
private fun EventRow(
    material: Material,
    time: String,
    title: String,
    first: Boolean,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (first) Modifier
                else Modifier.drawBehind {
                    drawLine(material.divider, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                },
            )
            .padding(horizontal = 14.dp, vertical = if (expanded) 16.dp else 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (expanded) 44.dp else 30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(material.hairline),
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = time,
                style = Ds.secondary.copy(
                    fontSize = if (expanded) 17.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = material.accent,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
            )
            Spacer(Modifier.height(if (expanded) 6.dp else 2.dp))
            Text(
                text = title,
                style = if (expanded) Ds.value.copy(
                    fontSize = 23.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                ) else Ds.value.copy(fontSize = 17.sp, lineHeight = 22.sp),
                color = material.textPrimary,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** `Thu 12 · 14:30` in Upcoming; `14:30` or `All day` inside the day card. */
@Composable
private fun eventTime(event: CalendarEvent, settings: Settings, locale: Locale, withDay: Boolean): String {
    val start = event.startMinutes
    val clock = if (event.reminder == CalendarReminder.BIRTHDAY) {
        stringResource(R.string.calendar_birthday)
    } else if (start == null) {
        stringResource(R.string.calendar_all_day)
    } else {
        DateTimeUtils.timeLine(
            millis = event.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() +
                start * 60_000L,
            use24Hour = settings.use24Hour,
            locale = locale,
        )
    }
    return if (withDay) "${event.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} " +
        "${event.date.dayOfMonth} · $clock"
    else clock
}

/** `Tue, 3 Nov` — every word comes from the locale, never from a literal table. */
private fun prettyDate(date: LocalDate, locale: Locale): String =
    "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)}, " +
        "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, locale)}"

/**
 * The month as a heading, so it reads in the nominative.
 *
 * `FULL` is the CLDR *format* form, which Russian and several other languages
 * give in the genitive: "ноября", correct inside "5 ноября" and wrong standing
 * alone above a grid. The standalone form is the nominative ("ноябрь"); not every
 * locale supplies it, so the format form is the fallback rather than a crash.
 */
private fun monthTitle(month: YearMonth, locale: Locale): String {
    val name = runCatching {
        month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    }.getOrNull() ?: month.month.getDisplayName(TextStyle.FULL, locale)
    return name.uppercase(locale)
}
