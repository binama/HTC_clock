package com.htcsense.blackgold.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.R

/**
 * The four root tabs of the app.
 *
 * Four, not six: the review fixed the rule that Weather, Forecast and Details are
 * pages inside one section, while Alarm and Calendar are their own. A bar that
 * offers six equal destinations is a bar that has no hierarchy.
 */
enum class RootTab(val labelRes: Int, val iconRes: Int) {
    Home(R.string.nav_home, R.drawable.ic_nav_home),
    Weather(R.string.nav_weather, R.drawable.ic_nav_weather),
    Alarm(R.string.nav_alarm, R.drawable.ic_nav_alarm),
    Calendar(R.string.nav_calendar, R.drawable.ic_nav_calendar),
}

@Composable
fun AppBottomBar(
    selected: RootTab,
    material: Material,
    onSelect: (RootTab) -> Unit,
    modifier: Modifier = Modifier,
    labelFontSize: TextUnit = 9.5.sp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(
                Brush.verticalGradient(listOf(material.panelSunk, material.background))
            )
            .height(66.dp),
    ) {
        // One hairline at the top edge of the bar; the tabs themselves stay unframed.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(material.divider),
        )
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 10.dp),
        ) {
            RootTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) }),
                ) {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = null,
                        tint = if (active) material.accent else material.textCaption,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        style = Ds.caption.copy(fontSize = labelFontSize, letterSpacing = 0.6.sp),
                        color = if (active) material.accent else material.textCaption,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    // Active indicator: a short metal pill, never a full-width bar.
                    if (active) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(3.dp)
                                .background(material.hairline),
                        )
                    } else {
                        Spacer(Modifier.height(7.dp))
                    }
                }
            }
        }
    }
}
