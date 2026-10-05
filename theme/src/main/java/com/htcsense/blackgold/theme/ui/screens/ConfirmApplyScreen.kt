package com.htcsense.blackgold.theme.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.PRESETS
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Danger
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.ThemeAppState
import com.htcsense.blackgold.theme.ui.components.SectionLabel

/**
 * The last stop before the phone's wallpaper changes.
 *
 * This screen exists because the operation is not undoable from inside the app:
 * an ordinary app cannot save the previous wallpaper, and without root there is
 * no way to put it back. Everything else in the app is reversible, so this is
 * the one place that states the consequence plainly and requires a deliberate
 * second tap.
 *
 * A preset reaches the same screen as a manual pick. "Luxury" is a name for a
 * wallpaper, not a way around the confirmation.
 */
@Composable
fun ConfirmApplyScreen(
    state: ThemeAppState,
    wallpaperKey: String,
    presetKey: String?,
    onBack: () -> Unit,
    onConfirmed: (String) -> Unit,
) {
    val wallpaper = state.wallpaper(wallpaperKey)
    if (wallpaper == null) {
        onBack()
        return
    }
    val preset = PRESETS.firstOrNull { it.key == presetKey }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(20.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        SectionLabel(stringResource(R.string.confirm_title))
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.confirm_wallpaper, wallpaper.key),
            color = GoldLight,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        preset?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(it.titleRes),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }

        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth(0.5f)
                .align(Alignment.CenterHorizontally)
                .aspectRatio(1220f / 2712f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            Image(
                painter = painterResource(wallpaper.drawableRes),
                contentDescription = stringResource(wallpaper.descriptionKey),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(20.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Danger.copy(alpha = 0.12f))
                .padding(14.dp),
        ) {
            Text(
                text = stringResource(R.string.confirm_warning_title),
                color = Danger,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.confirm_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLevel2)
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.confirm_current), color = TextMuted, fontSize = 13.sp)
            Text(
                text = state.appliedKey ?: stringResource(R.string.confirm_unknown),
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = { onConfirmed(wallpaper.key) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = AmoledBlack),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(
                text = stringResource(R.string.confirm_apply_now),
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, GoldDim),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
        ) {
            Text(stringResource(R.string.confirm_cancel))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.confirm_hint),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}