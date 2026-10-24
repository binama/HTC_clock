package com.htcsense.blackgold.theme.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.DEFAULT_ROLE_BY_WALLPAPER
import com.htcsense.blackgold.theme.catalog.Wallpaper
import com.htcsense.blackgold.theme.catalog.WallpaperRole
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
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

/**
 * The catalogue.
 *
 * Two lists, in this order on purpose. The shortlist is the four wallpapers
 * that carry a role - hero, accent, AMOLED, tech - because eight choices at once
 * is how a user ends up picking nothing. The full grid below it is still the
 * whole approved set, one tap away, with the wallpaper the phone is currently
 * showing marked rather than hidden.
 *
 * Thumbnails keep the 1220x2712 aspect rather than being cropped to squares: a
 * square crop hides exactly the top safe zone the clock widget sits in, which is
 * the one thing the user is judging.
 */
@Composable
fun WallpapersScreen(
    state: ThemeAppState,
    onOpen: (String) -> Unit,
) {
    val rollouts = WALLPAPERS.filter { it.key in DEFAULT_ROLE_BY_WALLPAPER }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                Text(
                    text = stringResource(R.string.catalog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.catalog_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }

        state.appliedKey?.let { applied ->
            item {
                Panel(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    SectionLabel(stringResource(R.string.catalog_current))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = applied,
                        color = GoldLight,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.catalog_current_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
        }

        item { SectionLabel(stringResource(R.string.catalog_rollout), Modifier.padding(start = 20.dp, top = 8.dp, bottom = 10.dp)) }
        item {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(rollouts, key = { it.key }) { wallpaper ->
                    RolloutCard(
                        wallpaper = wallpaper,
                        role = state.roleOf(wallpaper.key),
                        applied = state.appliedKey == wallpaper.key,
                        onClick = { onOpen(wallpaper.key) },
                    )
                }
            }
        }

        item { SectionLabel(stringResource(R.string.catalog_all), Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp)) }
        item {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(430.dp),
            ) {
                items(WALLPAPERS, key = { it.key }) { wallpaper ->
                    GridTile(
                        wallpaper = wallpaper,
                        applied = state.appliedKey == wallpaper.key,
                        role = state.roleOf(wallpaper.key),
                        onClick = { onOpen(wallpaper.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RolloutCard(
    wallpaper: Wallpaper,
    role: WallpaperRole,
    applied: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceLevel2)
            .border(
                width = if (applied) 2.dp else 1.dp,
                color = if (applied) Gold else GoldDim.copy(alpha = 0.3f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        WallpaperImage(wallpaper, Modifier.fillMaxWidth().aspectRatio(1220f / 2712f))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = wallpaper.key,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(6.dp))
            Tag(stringResource(role.labelRes))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(wallpaper.descriptionKey),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 3,
        )
    }
}

@Composable
private fun GridTile(
    wallpaper: Wallpaper,
    applied: Boolean,
    role: WallpaperRole,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        WallpaperImage(wallpaper, Modifier.fillMaxWidth().aspectRatio(1220f / 2712f))
        if (applied) {
            Tag(
                text = stringResource(R.string.badge_applied),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp),
            )
        } else if (role != WallpaperRole.EXTRA) {
            Tag(
                text = stringResource(role.labelRes),
                accent = GoldDim,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp),
            )
        }
    }
}

/** One thumbnail. Shared by the grid, the shortlist and the presets screen. */
@Composable
fun WallpaperImage(wallpaper: Wallpaper, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(wallpaper.drawableRes),
        contentDescription = stringResource(wallpaper.descriptionKey),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black),
    )
}
