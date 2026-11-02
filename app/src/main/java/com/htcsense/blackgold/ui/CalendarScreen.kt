package com.htcsense.blackgold.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Settings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * A month-grid calendar in the widget's style (reference §3 language), opened
 * by the widget's date tap in place of the system calendar. It shows the month,
 * highlights today, and lets the user move between months and select a day.
 *
 * Deliberately no events: reading the system calendar needs a runtime
 * permission and a ContentResolver query, and the request was for a calendar
 * that matches the widget, not a clone of the system one.
 */
@Composable
fun CalendarScreen(
    settings: Settings,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = LocalAppColors.current
    val locale = Locale.getDefault()
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(20.dp),
    ) {
        AppTopBar(stringResource(R.string.calendar_title), onBack, onOpenSettings)
        Spacer(Modifier.height(12.dp))

        // month stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { month = month.minusMonths(1) }) {
                Text("‹", color = c.accent, fontSize = 24.sp)
            }
            Text(
                java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(month.atDay(1))
                    .replaceFirstChar { it.uppercase(locale) },
                color = c.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = { month = month.plusMonths(1) }) {
                Text("›", color = c.accent, fontSize = 24.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        // weekday header, Monday-first to match the widget's European locale
        val firstDay = DayOfWeek.MONDAY
        Row(modifier = Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val dow = firstDay.plus(i.toLong())
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        dow.getDisplayName(TextStyle.SHORT, locale),
                        color = c.textMuted,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        // grid
        val firstOfMonth = month.atDay(1)
        val leading = (firstOfMonth.dayOfWeek.value - firstDay.value + 7) % 7
        val daysInMonth = month.lengthOfMonth()
        val cells = leading + daysInMonth
        val rows = (cells + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0..6) {
                        val index = r * 7 + col
                        val dayNumber = index - leading + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (dayNumber in 1..daysInMonth) {
                                val date = month.atDay(dayNumber)
                                val isToday = date == today
                                val isSelected = date == selected
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> c.accent
                                                isToday -> c.surface
                                                else -> c.background
                                            },
                                        )
                                        .border(
                                            width = if (isToday && !isSelected) 1.dp else 0.dp,
                                            color = if (isToday && !isSelected) c.border else c.background,
                                            shape = CircleShape,
                                        )
                                        .clickable { selected = date },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "$dayNumber",
                                        color = when {
                                            isSelected -> c.onAccent
                                            isToday -> c.textPrimary
                                            else -> c.textSecondary
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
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
