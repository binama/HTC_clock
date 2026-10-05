package com.htcsense.blackgold.theme.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.ICON_GLYPHS
import com.htcsense.blackgold.theme.catalog.LauncherSupport
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.components.Panel
import com.htcsense.blackgold.theme.ui.components.SectionLabel
import com.htcsense.blackgold.theme.ui.components.Tag

/**
 * The icon pack, and the honest answer to "will this work on my phone".
 *
 * The status is read from the launcher at runtime every time this screen is
 * composed, and it never counts this app as evidence for itself. That exclusion
 * is the whole reason the status is trustworthy: an icon pack declares
 * `org.adw.launcher.THEMES` on its own activity, so the naive query finds the
 * pack itself and cheerfully reports that icon packs are supported on a phone
 * where nothing can apply one.
 *
 * Where the launcher is not the stock one and still nothing answers, the screen
 * says exactly that instead of falling back to the stock-launcher wording.
 */
@Composable
fun IconPackScreen() {
    val context = LocalContext.current
    // Re-read on demand: a user can install Nova while this screen is open, and
    // a status that never refreshes would keep claiming the pack is unusable.
    var probe by remember { mutableIntStateOf(0) }
    val status = remember(probe) { LauncherSupport.iconPackStatus(context) }
    val launcher = remember(probe) { LauncherSupport.activeLauncherPackage(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.iconpack_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.iconpack_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )

        Spacer(Modifier.height(16.dp))
        val supported = status == LauncherSupport.IconPackStatus.SUPPORTED
        Panel(accent = if (supported) Gold else GoldDim) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(
                    text = stringResource(
                        when (status) {
                            LauncherSupport.IconPackStatus.SUPPORTED -> R.string.status_supported
                            LauncherSupport.IconPackStatus.STOCK_LAUNCHER -> R.string.status_stock
                            LauncherSupport.IconPackStatus.NO_COMPATIBLE_LAUNCHER -> R.string.status_no_launcher
                        },
                    ),
                    accent = if (supported) Gold else GoldDim,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = launcher ?: stringResource(R.string.status_unknown),
                    color = TextMuted,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    when (status) {
                        LauncherSupport.IconPackStatus.SUPPORTED -> R.string.tier_icon_ready
                        LauncherSupport.IconPackStatus.STOCK_LAUNCHER -> R.string.tier_icon_absent
                        LauncherSupport.IconPackStatus.NO_COMPATIBLE_LAUNCHER -> R.string.status_no_launcher_body
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.iconpack_selfcheck),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(stringResource(R.string.iconpack_glyphs))
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.iconpack_glyphs_body, ICON_GLYPHS.size),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(300.dp),
        ) {
            items(ICON_GLYPHS, key = { it.label }) { glyph ->
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceLevel2)
                        .border(1.dp, GoldDim.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(glyph.drawableRes),
                        contentDescription = glyph.label,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(stringResource(R.string.iconpack_howto))
        Spacer(Modifier.height(8.dp))
        HowToStep(1, R.string.iconpack_step1_title, R.string.iconpack_step1_body)
        HowToStep(2, R.string.iconpack_step2_title, R.string.iconpack_step2_body)
        HowToStep(3, R.string.iconpack_step3_title, R.string.iconpack_step3_body)

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { probe++ },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SurfaceLevel2,
                contentColor = GoldLight,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(stringResource(R.string.iconpack_recheck), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.iconpack_recheck_body),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun HowToStep(number: Int, titleRes: Int, bodyRes: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Gold),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = AmoledBlack,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}