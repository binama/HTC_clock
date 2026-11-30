package com.htcsense.blackgold.theme.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.WallpaperRole
import com.htcsense.blackgold.theme.preview.clockLookFor
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.ThemeAppState
import com.htcsense.blackgold.theme.ui.components.Panel
import com.htcsense.blackgold.theme.ui.components.SectionLabel
import com.htcsense.blackgold.theme.ui.components.Tag
import com.htcsense.blackgold.theme.ui.components.WidgetMock

/**
 * One wallpaper, large.
 *
 * The preview is the wallpaper's own aspect at whatever width the screen gives,
 * so what the user judges is the framing, not a crop of it. The widget mock sits
 * over the top with a toggle, because that overlay is the whole reason the safe
 * zone exists and it is invisible in a thumbnail.
 *
 * Apply is one button away but does nothing here: it hands off to the
 * confirmation screen, which is the only place a system wallpaper changes.
 */
@Composable
fun WallpaperDetailScreen(
    state: ThemeAppState,
    wallpaperKey: String,
    onBack: () -> Unit,
    onRequestApply: (String) -> Unit,
) {
    val wallpaper = state.wallpaper(wallpaperKey)
    if (wallpaper == null) {
        // The stored key can name a wallpaper that no longer ships; the
        // catalogue is the fallback rather than an empty screen.
        onBack()
        return
    }

    var showWidget by rememberSaveable(wallpaperKey) { mutableStateOf(true) }
    val role = state.roleOf(wallpaperKey)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack),
    ) {
        DetailTopBar(wallpaper.key, onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // BoxWithConstraints because the widget's offset is a fraction of the
            // phone's width, not a fixed dp: on the POCO it sits 55 dp below the
            // screen top at 406.67 dp wide, and the same ratio has to hold when
            // this preview is drawn at another width.
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1220f / 2712f),
            ) {
                Image(
                    painter = painterResource(wallpaper.drawableRes),
                    contentDescription = stringResource(wallpaper.descriptionKey),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showWidget) {
                    WidgetMock(
                        look = clockLookFor(wallpaper.key),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(1042f / 1220f)
                            .padding(top = maxWidth * 0.1353f),
                    )
                }
            }

            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = wallpaper.key,
                        color = GoldLight,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Tag(stringResource(role.labelRes))
                    if (state.appliedKey == wallpaperKey) {
                        Spacer(Modifier.width(6.dp))
                        Tag(stringResource(R.string.badge_applied))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(wallpaper.descriptionKey),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )

                Spacer(Modifier.height(18.dp))
                SectionLabel(stringResource(R.string.detail_widget_preview))
                Spacer(Modifier.height(8.dp))
                WidgetToggle(showWidget) { showWidget = it }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.detail_widget_preview_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )


                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { onRequestApply(wallpaperKey) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Gold,
                        contentColor = AmoledBlack,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_apply),
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_apply_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, GoldDim),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldLight),
        ) {
            Text(stringResource(R.string.action_back), fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.theme_pack_name),
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Two-state control. A switch would be wrong here: this is a mode, not a setting. */
@Composable
private fun WidgetToggle(show: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceLevel2)
            .border(1.dp, GoldDim.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable { onChange(!show) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                if (show) R.string.detail_widget_on else R.string.detail_widget_off,
            ),
            color = if (show) GoldLight else TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(width = 34.dp, height = 18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (show) Gold else SurfaceLevel2)
                .border(1.dp, GoldDim, RoundedCornerShape(9.dp)),
        )
    }
}

