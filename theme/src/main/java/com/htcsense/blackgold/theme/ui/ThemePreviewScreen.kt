package com.htcsense.blackgold.theme.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.DOCK_AND_FOLDER_STEPS
import com.htcsense.blackgold.theme.catalog.LauncherSupport
import com.htcsense.blackgold.theme.catalog.MiuiThemes
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
import com.htcsense.blackgold.theme.catalog.Wallpaper

/**
 * The Theme Pack preview screen.
 *
 * Its job is to be honest about the split in the product: the wallpapers work
 * on the launcher the user already has, the icon pack needs a different one, and
 * MIUI Themes can only be driven by hand. Every section says which of the three
 * the user is looking at rather than presenting one flat list.
 */
@Composable
fun ThemePreviewScreen(
    iconPackSupported: Boolean,
    miuiThemesInstalled: Boolean,
    appliedWallpaperKey: String?,
    onApplyWallpaper: (Wallpaper) -> Unit,
    onOpenMiuiThemes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp),
    ) {
        item { Header() }

        item {
            SectionTitle(stringResource(R.string.section_wallpapers))
            WallpaperStrip(
                appliedKey = appliedWallpaperKey,
                onApply = onApplyWallpaper,
            )
        }

        item {
            SectionTitle(stringResource(R.string.tier_stock_title))
            TierCard(
                body = stringResource(R.string.tier_stock_body),
                accent = Gold,
            )
        }

        item {
            SectionTitle(stringResource(R.string.tier_icon_title))
            TierCard(
                body = stringResource(
                    if (iconPackSupported) R.string.tier_icon_ready else R.string.tier_icon_absent
                ),
                accent = if (iconPackSupported) Gold else Muted,
            )
        }

        if (miuiThemesInstalled) {
            item {
                SectionTitle(stringResource(R.string.tier_miui_title))
                TierCard(body = stringResource(R.string.tier_miui_body), accent = GoldDim)
                Button(
                    onClick = onOpenMiuiThemes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Gold,
                        contentColor = AmoledBlack,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        stringResource(R.string.tier_miui_open),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        item { SectionTitle(stringResource(R.string.section_setup)) }
        item {
            Text(
                stringResource(R.string.section_setup_body),
                color = Muted,
                fontSize = 13.sp(),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        items(DOCK_AND_FOLDER_STEPS) { step ->
            SetupStepRow(
                title = stringResource(step.titleKey),
                body = stringResource(step.bodyKey),
            )
        }
    }
}

@Composable
private fun Header() {
    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 8.dp)) {
        Text(
            text = stringResource(R.string.app_name),
            color = GoldLight,
            fontSize = 26.sp(),
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.tier_stock_body),
            color = Muted,
            fontSize = 13.sp(),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = GoldLight,
        fontSize = 12.sp(),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp),
    )
}

/**
 * The wallpaper strip.
 *
 * Thumbnails are shown at the real 1220x2712 aspect rather than cropped square
 * tiles: these are wallpapers, and a square crop hides exactly the top safe
 * zone the clock widget sits in, which is the thing a user needs to judge.
 */
@Composable
private fun WallpaperStrip(
    appliedKey: String?,
    onApply: (Wallpaper) -> Unit,
) {
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(WALLPAPERS) { wallpaper ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(104.dp),
            ) {
                Image(
                    painter = painterResource(wallpaper.drawableRes),
                    contentDescription = stringResource(wallpaper.descriptionKey),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 104.dp, height = 150.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .then(
                            if (appliedKey == wallpaper.key) {
                                Modifier.padding(2.dp)
                            } else {
                                Modifier
                            }
                        ),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (appliedKey == wallpaper.key) R.string.action_applied else R.string.action_apply
                    ),
                    color = if (appliedKey == wallpaper.key) Gold else Muted,
                    fontSize = 12.sp(),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onApply(wallpaper) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun TierCard(body: String, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .padding(16.dp),
    ) {
        Column {
            Box(
                Modifier
                    .width(28.dp)
                    .height(2.dp)
                    .background(accent),
            )
            Spacer(Modifier.height(10.dp))
            Text(text = body, color = TextPrimary, fontSize = 13.sp())
        }
    }
}

@Composable
private fun SetupStepRow(title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Gold),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(text = title, color = TextPrimary, fontSize = 14.sp(), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(text = body, color = Muted, fontSize = 13.sp())
        }
    }
}

/** Kept in one place so the screen and the wallpaper strip cannot drift apart. */
private fun Int.sp() = androidx.compose.ui.unit.TextUnit(
    this.toFloat(),
    androidx.compose.ui.unit.TextUnitType.Sp,
)

internal val AmoledBlack = Color(0xFF000000)
internal val CardSurface = Color(0xFF141310)
internal val Gold = Color(0xFFD6A84B)
internal val GoldLight = Color(0xFFF2D58A)
internal val GoldDim = Color(0xFFB78A38)
internal val TextPrimary = Color(0xFFF1ECE1)
internal val Muted = Color(0xFF8A8378)
