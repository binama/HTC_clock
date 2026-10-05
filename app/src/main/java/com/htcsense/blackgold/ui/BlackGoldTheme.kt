package com.htcsense.blackgold.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.design.GoldPalette

private val BlackGoldColors = darkColorScheme(
    primary = Color(GoldPalette.GOLD),
    onPrimary = Color(GoldPalette.AMOLED_BLACK),
    secondary = Color(GoldPalette.GOLD_LIGHT),
    onSecondary = Color(GoldPalette.AMOLED_BLACK),
    background = Color(GoldPalette.AMOLED_BLACK),
    onBackground = Color(GoldPalette.TEXT_PRIMARY),
    surface = Color(GoldPalette.BG_BASE),
    onSurface = Color(GoldPalette.TEXT_PRIMARY),
    surfaceVariant = Color(GoldPalette.BG_LEVEL_2),
    onSurfaceVariant = Color(GoldPalette.TEXT_SECONDARY),
    outline = Color(GoldPalette.GOLD_BORDER),
)

private val BlackGoldTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = Color(GoldPalette.TEXT_PRIMARY),
        letterSpacing = 1.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(GoldPalette.TEXT_PRIMARY),
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        color = Color(GoldPalette.TEXT_SECONDARY),
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        color = Color(GoldPalette.TEXT_MUTED),
        letterSpacing = 1.sp,
    ),
)

@Composable
fun BlackGoldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlackGoldColors,
        typography = BlackGoldTypography,
        content = content,
    )
}