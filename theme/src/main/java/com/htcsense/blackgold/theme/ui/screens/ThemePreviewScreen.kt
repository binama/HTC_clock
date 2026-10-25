package com.htcsense.blackgold.theme.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
import com.htcsense.blackgold.theme.preview.ClockLook
import com.htcsense.blackgold.theme.preview.ClockPackAssets
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDeep
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.ThemeAppState
import com.htcsense.blackgold.theme.ui.components.WidgetMock

/**
 * One of the four looks §53 asks the preview to switch between.
 *
 * A look is not a `Preset` from the catalogue: the catalogue's four are the
 * shortlist of wallpapers the user can apply, while these four are the theme
 * presets of §54, and only one of them changes nothing but digits. The mapping
 * is spelled out here so neither screen has to guess at the other's list.
 */
private data class PreviewLook(
    val key: String,
    val wallpaperKey: String,
    val clock: ClockLook,
    @param:StringRes val chipRes: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
)

/** §53's switch order: Classic, AMOLED Minimal, Luxury, Tech. */
private val PREVIEW_LOOKS = listOf(
    PreviewLook(
        key = "classic",
        wallpaperKey = "minimal",
        clock = ClockLook.CLASSIC,
        chipRes = R.string.preview_chip_classic,
        titleRes = R.string.preview_classic_title,
        bodyRes = R.string.preview_classic_body,
    ),
    PreviewLook(
        key = "amoled",
        wallpaperKey = "carbon",
        clock = ClockLook.AMOLED,
        chipRes = R.string.preview_chip_amoled,
        titleRes = R.string.preview_amoled_title,
        bodyRes = R.string.preview_amoled_body,
    ),
    PreviewLook(
        key = "luxury",
        wallpaperKey = "luxury",
        clock = ClockLook.LUXURY,
        chipRes = R.string.preview_chip_luxury,
        titleRes = R.string.preview_luxury_title,
        bodyRes = R.string.preview_luxury_body,
    ),
    PreviewLook(
        key = "tech",
        wallpaperKey = "tech",
        clock = ClockLook.AMOLED,
        chipRes = R.string.preview_chip_tech,
        titleRes = R.string.preview_tech_title,
        bodyRes = R.string.preview_tech_body,
    ),
)

/** The phone is drawn in 1/3 dp of its own pixels: 1220x2712 px becomes 406.67x904 dp. */
private val DESIGN_W = (1220f / 3f).dp
private val DESIGN_H = (2712f / 3f).dp

/**
 * The whole home screen, once: status bar, punch-hole, clock widget, wallpaper,
 * search, page indicator and dock, with §53's four presets above it.
 *
 * The phone is drawn at its true 1220x2712 proportions and scaled to whatever
 * height the screen leaves it, so nothing in the mock is cropped and the mock
 * never claims to be a screenshot. The chips only change this drawing: no chip
 * applies a wallpaper, writes a preference or touches the widget app. Applying
 * still goes through the two-step confirmation on the Wallpapers tab.
 */
@Composable
fun ThemePreviewScreen(state: ThemeAppState) {
    val initialKey = remember {
        when (state.appliedKey ?: state.selectedKey ?: state.presetKey) {
            "minimal" -> "classic"
            "carbon" -> "amoled"
            "tech" -> "tech"
            else -> "luxury"
        }
    }
    var chosenKey by rememberSaveable { mutableStateOf(initialKey) }
    val look = PREVIEW_LOOKS.first { it.key == chosenKey }

    val context = LocalContext.current
    val clockInstalled = remember { ClockPackAssets.isInstalled(context) }

    Column(
        Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.preview_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PREVIEW_LOOKS.forEach { candidate ->
                LookChip(
                    label = stringResource(candidate.chipRes),
                    selected = candidate.key == chosenKey,
                    onClick = { chosenKey = candidate.key },
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(look.titleRes),
            color = GoldLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(look.bodyRes),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val scale = minOf(maxWidth / DESIGN_W, maxHeight / DESIGN_H)
            val baseDensity = LocalDensity.current
            Box(
                Modifier
                    .width(DESIGN_W * scale)
                    .aspectRatio(DESIGN_W / DESIGN_H),
            ) {
                // Everything inside the phone is expressed in the phone's own dp.
                // Overriding the density scales those values together, text
                // included, instead of leaving the mock's status bar and widget
                // labels at app size on a shrunken screen.
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = baseDensity.density * scale,
                        fontScale = 1f,
                    ),
                ) {
                    PhoneMock(look, Modifier.fillMaxSize())
                }
            }
        }

        Text(
            text = stringResource(R.string.preview_note),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        if (!clockInstalled) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.preview_clock_missing),
                style = MaterialTheme.typography.bodySmall,
                color = GoldDim,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LookChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Text(
        text = label,
        color = if (selected) GoldLight else TextMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Gold.copy(alpha = 0.14f) else SurfaceLevel2)
            .border(
                width = 1.dp,
                color = if (selected) Gold.copy(alpha = 0.75f) else GoldDim.copy(alpha = 0.25f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}

@Composable
private fun PhoneMock(look: PreviewLook, modifier: Modifier = Modifier) {
    val wallpaper = WALLPAPERS.first { it.key == look.wallpaperKey }
    val description = stringResource(R.string.preview_mock_cd)
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier
            .aspectRatio(DESIGN_W / DESIGN_H)
            .clip(shape)
            .border(1.dp, GoldDim.copy(alpha = 0.55f), shape)
            // One picture to TalkBack: the status bar, sample readings and dock
            // labels are decoration, and reading them as separate controls would
            // suggest this screen does something it does not.
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Image(
            painter = painterResource(wallpaper.drawableRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        // The wallpapers are quiet at the top by design, but the status bar is
        // painted over the image and still needs its contrast.
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                    ),
                ),
        )

        PhoneStatusBar()

        // Punch-hole: the POCO X6 Pro's cameras sit in the screen, and the
        // reference sheet puts the clock widget below them, so the mock has to
        // as well or the widget would start higher than it does on the phone.
        // A plain black dot disappears into the black wallpapers, so the hole
        // keeps a dim metal rim and a blue-black lens, as the camera does.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .size(13.dp)
                .clip(CircleShape)
                .background(Color(0xFF05070A))
                .border(1.dp, Color(0xFF3A3428), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF101C26)),
            )
        }

        WidgetMock(
            look = look.clock,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(1042f / 1220f)
                .padding(top = 55.dp),
        )

        PhoneBottomArea()
    }
}

@Composable
private fun PhoneStatusBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 20.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ClockPackAssets.MOCK_TIME,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SignalGlyph(Modifier.size(13.dp, 9.dp))
            WifiGlyph(Modifier.size(13.dp, 9.dp))
            BatteryGlyph(Modifier.size(15.dp, 9.dp))
            Text(
                text = stringResource(R.string.mock_battery),
                color = TextPrimary,
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SignalGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val bars = listOf(0.34f, 0.52f, 0.72f, 1f)
        val barWidth = size.width * 0.17f
        val gap = (size.width - barWidth * bars.size) / (bars.size - 1)
        bars.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = TextPrimary,
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

@Composable
private fun WifiGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height)
        val stroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        listOf(0.92f, 0.58f, 0.26f).forEach { fraction ->
            val radius = size.height * fraction
            drawArc(
                color = TextPrimary,
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = stroke,
            )
        }
        drawCircle(
            color = TextPrimary,
            radius = 0.9.dp.toPx(),
            center = Offset(center.x, center.y - 1.2.dp.toPx()),
        )
    }
}

@Composable
private fun BatteryGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 1.dp.toPx()
        val bodyWidth = size.width - 2.dp.toPx()
        drawRoundRect(
            color = TextPrimary,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(bodyWidth, size.height - stroke),
            cornerRadius = CornerRadius(1.2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = TextPrimary,
            topLeft = Offset(stroke * 2f, stroke * 2f),
            size = Size(bodyWidth * 0.62f, size.height - stroke * 4f),
            cornerRadius = CornerRadius(0.6.dp.toPx()),
        )
        drawRoundRect(
            color = TextPrimary,
            topLeft = Offset(bodyWidth + stroke, size.height * 0.32f),
            size = Size(1.2.dp.toPx(), size.height * 0.36f),
            cornerRadius = CornerRadius(0.6.dp.toPx()),
        )
    }
}

@Composable
private fun BoxScope.PhoneBottomArea() {
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SearchPill(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(52.dp),
        )
        Spacer(Modifier.height(21.dp))
        PageDots()
        Spacer(Modifier.height(48.dp))
        Dock(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
        )
    }
}

@Composable
private fun SearchPill(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0xB3141310))
            .border(1.dp, GoldDeep.copy(alpha = 0.8f), shape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_search_glyph),
            contentDescription = null,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.search_hint),
            color = TextMuted,
            fontSize = 15.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun PageDots() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { index ->
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (index == 0) Gold else Color(0xFF4A4237)),
            )
        }
    }
}

/**
 * §52's recommended dock: Phone, Messages, app drawer, browser, Camera.
 *
 * The four apps use the pack's own frozen plates. There is no app-drawer glyph
 * among the 18, and a drawer button is system furniture rather than an app, so
 * its plate is drawn in the same material instead of borrowing an unrelated
 * icon. The dock has no light backing, per the same section.
 */
@Composable
private fun Dock(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockIcon(R.drawable.ic_phone)
        DockIcon(R.drawable.ic_messages)
        AppDrawerPlate(Modifier.size(54.dp))
        DockIcon(R.drawable.ic_chrome)
        DockIcon(R.drawable.ic_camera)
    }
}

@Composable
private fun DockIcon(drawableRes: Int) {
    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        modifier = Modifier.size(54.dp),
    )
}

@Composable
private fun AppDrawerPlate(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0C0A07))
            .border(1.dp, GoldDim.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) {
                        Box(
                            Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(GoldLight),
                        )
                    }
                }
            }
        }
    }
}
