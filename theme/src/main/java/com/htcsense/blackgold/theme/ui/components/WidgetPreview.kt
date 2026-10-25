package com.htcsense.blackgold.theme.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.preview.ClockLook
import com.htcsense.blackgold.theme.preview.ClockPackAssets
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldBorder
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.HousingBottom
import com.htcsense.blackgold.theme.ui.HousingMid
import com.htcsense.blackgold.theme.ui.HousingTop
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary

private const val WIDGET_ASPECT = 1042f / 817f

/**
 * A mock of the frozen clock widget, assembled from the installed widget's files.
 *
 * This is a **picture of the widget, not the widget**. The real one lives in the
 * separate `:app` APK at a frozen revision; a `ComponentActivity` in this process
 * cannot inflate its RemoteViews, so the preview resolves that package's drawables
 * by name and lays them out at the widget's measured pixel proportions. Nothing
 * is copied into `:theme`: the digits, card face, hinge, seam, housing and weather
 * icon are the same files the launcher is drawing one screen away, so there is no
 * second source of truth to drift.
 *
 * What is re-created here is only the arrangement: two flip cards over the weather
 * strip, the 62/38 split, and the text that RemoteViews would fill in. The time is
 * fixed at [ClockPackAssets.MOCK_TIME], the weather is a sample reading, and no
 * setting or live data is read from the other app. A missing clock app yields a
 * labelled placeholder rather than a fake face.
 */
@Composable
fun WidgetMock(
    modifier: Modifier = Modifier,
    look: ClockLook = ClockLook.LUXURY,
) {
    val context = LocalContext.current.applicationContext
    var base by remember { mutableStateOf<ClockPackAssets.Base?>(null) }
    // Only the digits differ per look, so the heavy shared layers are decoded
    // once. Keeping the other looks' digits makes switching presets instant and
    // still bounds the whole tab at a few megabytes.
    val digitsByLook = remember { mutableStateMapOf<ClockLook, Map<Int, ImageBitmap>>() }
    LaunchedEffect(Unit) {
        if (base == null) base = ClockPackAssets.loadBase(context)
    }
    LaunchedEffect(look) {
        if (digitsByLook[look] == null) {
            ClockPackAssets.loadDigits(context, look)?.let { digitsByLook[look] = it }
        }
    }

    val loadedBase = base
    val digits = digitsByLook[look]
    Box(modifier.aspectRatio(WIDGET_ASPECT)) {
        if (loadedBase != null && digits != null) {
            MockContent(loadedBase, digits)
        } else {
            MockPlaceholder(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun MockContent(
    base: ClockPackAssets.Base,
    digits: Map<Int, ImageBitmap>,
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            base.housing,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        // Nothing is added to this column that the real layout does not have:
        // a disclaimer inside it would take height from the weather strip and
        // stop the mock being the widget's real proportions. The screens that
        // show it carry the "a drawing, not a screenshot" note instead.
        Column(Modifier.fillMaxSize().padding(vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .weight(62f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlipCard(
                    base = base,
                    first = digits.getValue(1),
                    second = digits.getValue(2),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                FlipCard(
                    base = base,
                    first = digits.getValue(4),
                    second = digits.getValue(7),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            // The real layout puts six dp of air above a one dp hairline. Here
            // that gap is one box, and the line is drawn at its bottom edge.
            Box(Modifier.fillMaxWidth().height(7.dp)) {
                Image(
                    base.hairline,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 1.5.dp)
                        .height(1.dp),
                    contentScale = ContentScale.FillBounds,
                )
            }
            WeatherStrip(
                base = base,
                modifier = Modifier.weight(38f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FlipCard(
    base: ClockPackAssets.Base,
    first: ImageBitmap,
    second: ImageBitmap,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Image(
            base.card,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 1.dp)) {
            Image(
                first,
                contentDescription = null,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentScale = ContentScale.Fit,
            )
            Image(
                second,
                contentDescription = null,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentScale = ContentScale.Fit,
            )
        }
        Pivot(base.pivot, Alignment.CenterStart, start = 2.dp)
        Pivot(base.pivot, Alignment.CenterEnd, end = 2.dp)
    }
}

@Composable
private fun BoxScope.Pivot(
    pivot: ImageBitmap,
    alignment: Alignment,
    start: Dp = 0.dp,
    end: Dp = 0.dp,
) {
    Image(
        pivot,
        contentDescription = null,
        modifier = Modifier
            .align(alignment)
            .padding(start = start, end = end)
            .width(5.dp)
            .height(30.dp),
        contentScale = ContentScale.FillBounds,
    )
}

@Composable
private fun WeatherStrip(
    base: ClockPackAssets.Base,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(
            start = 10.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 4.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = stringResource(R.string.mock_date),
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.mock_city),
                color = TextMuted,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
        Image(
            base.weather,
            contentDescription = null,
            modifier = Modifier.padding(horizontal = 4.dp).size(104.dp),
            contentScale = ContentScale.Fit,
        )
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.mock_temp),
                    color = GoldLight,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Box(
                    Modifier
                        .padding(start = 7.dp, end = 9.dp)
                        .width(1.dp)
                        .height(34.dp)
                        .background(Color(0xFF4A4237)),
                )
                Column {
                    Text(
                        text = stringResource(R.string.mock_high),
                        color = TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.mock_low),
                        color = TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = stringResource(R.string.mock_desc),
                color = TextPrimary,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
            )
        }
    }
}

/**
 * Shown until the other package's files are decoded, or when it is not installed.
 *
 * It repeats the housing's shape and palette and names the app it is standing in
 * for, so the preview is still honest about what the area is, without drawing a
 * made-up clock face.
 */
@Composable
private fun MockPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(HousingTop, HousingMid, HousingBottom)))
            .border(1.5.dp, GoldBorder.copy(alpha = 0.75f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = ClockPackAssets.MOCK_TIME.replace(":", " "),
                color = Gold,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.mock_clock_name),
                color = GoldLight,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
            )
        }
    }
}
