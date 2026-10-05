package com.htcsense.blackgold.theme.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.PRESETS
import com.htcsense.blackgold.theme.catalog.Preset
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.ThemeAppState
import com.htcsense.blackgold.theme.ui.components.Panel
import com.htcsense.blackgold.theme.ui.components.SectionLabel
import com.htcsense.blackgold.theme.ui.components.Tag

/**
 * The three presets.
 *
 * Each one is a wallpaper with a reason attached, which is what makes it a
 * preset rather than a shortcut. Picking any of them opens the same detail
 * screen as a manual pick and ends at the same confirmation: the preset records
 * the choice, it does not apply anything by itself.
 */
@Composable
fun PresetsScreen(
    state: ThemeAppState,
    onOpenPreset: (Preset) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 24.dp,
            bottom = 24.dp,
        ),
    ) {
        item {
            Text(
                text = stringResource(R.string.presets_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.presets_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }

        items(PRESETS, key = { it.key }) { preset ->
            val wallpaper = WALLPAPERS.first { it.key == preset.wallpaperKey }
            val applied = state.appliedKey == preset.wallpaperKey
            val chosen = state.presetKey == preset.key

            Panel(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenPreset(preset) },
                accent = if (chosen) GoldLight else Gold,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WallpaperImage(
                        wallpaper,
                        Modifier
                            .width(84.dp)
                            .aspectRatio(1220f / 2712f),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(preset.titleRes),
                            color = GoldLight,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row {
                            Tag(stringResource(preset.role.labelRes))
                            if (applied) {
                                Spacer(Modifier.width(6.dp))
                                Tag(stringResource(R.string.badge_applied))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(preset.bodyRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            SectionLabel(stringResource(R.string.presets_why))
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.presets_why_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}
