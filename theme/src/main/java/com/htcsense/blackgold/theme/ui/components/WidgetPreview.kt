package com.htcsense.blackgold.theme.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.ui.CardFace
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldBorder
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.TextSecondary
import com.htcsense.blackgold.theme.R

/**
 * A mock of the frozen clock widget, drawn over a wallpaper preview.
 *
 * This is a **picture of the widget, not the widget**. The real one lives in the
 * separate `:app` APK, which is frozen at `v2-widget-functional-stable` and
 * must not be re-signed by anything in `:theme`; a `ComponentActivity` in this
 * process cannot inflate the other package's RemoteViews, and copying its
 * layout here would create a second source of truth that could drift from the
 * one the user actually sees.
 *
 * What it does buy is the thing the user cannot otherwise judge from a
 * thumbnail: whether the gold digits have enough black behind them. So it
 * reproduces the proportions and the palette - two flip cards over a weather
 * strip, both in the widget's own colours - and stops there. Any visual change
 * must happen in the widget, not in this mock.
 */
@Composable
fun WidgetMock(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xCC000000))
            .border(1.dp, GoldBorder.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlipCard("12", Modifier.weight(1f))
            FlipCard("47", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.mock_date),
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.mock_city), color = GoldDim, fontSize = 11.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text("18°", color = GoldLight, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("14°", color = TextMuted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.mock_disclaimer),
            color = TextMuted,
            fontSize = 8.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FlipCard(digits: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CardFace)
            .border(1.dp, GoldBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = digits,
            color = Gold,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
        )
        // The seam. The real widget paints it across the full card width at the
        // exact vertical centre, on top of the digits, because that is where the
        // hinge is.
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(GoldBorder),
        )
    }
}

/** Secondary text under a section, sized like the widget's muted rows. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, color = TextSecondary, fontSize = 12.sp, modifier = modifier)
}