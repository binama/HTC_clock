package com.htcsense.blackgold.theme.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material 3 scheme for the Theme Pack.
 *
 * The palette is the widget's, taken verbatim from `colors.xml` rather than
 * re-picked: the widget is frozen, and a second set of near-gold values is how
 * a pack slowly grows a colour that matches nothing. The screen background is
 * true black so the wallpapers are the only bright thing on the device.
 */
val AmoledBlack = Color(0xFF000000)
val SurfaceLevel1 = Color(0xFF0B0A09)
val SurfaceLevel2 = Color(0xFF141310)
val SurfaceLevel3 = Color(0xFF1E1B17)
val Gold = Color(0xFFD6A84B)
val GoldLight = Color(0xFFF2D58A)
val GoldDim = Color(0xFFB78A38)
val GoldDeep = Color(0xFFA07030)
val GoldBorder = Color(0xFFA87838)
val CardFace = Color(0xFF10100F)
val CardSeam = Color(0xFF060504)

/**
 * The widget housing's three stops, mirroring `@color/housing_*` in `:app`.
 *
 * Used only by drawings that stand in for the widget before its own drawables
 * are decoded. They are duplicated here, rather than pulled across packages,
 * because this is the fallback's flat colour and must render even when the clock
 * app is not installed at all.
 */
val HousingTop = Color(0xFF0F0D09)
val HousingMid = Color(0xFF080705)
val HousingBottom = Color(0xFF120F0A)
val TextPrimary = Color(0xFFF1ECE1)
val TextSecondary = Color(0xFFB9B2A5)
val TextMuted = Color(0xFF8A8278)
val Danger = Color(0xFFE0684F)

private val BlackGoldScheme = darkColorScheme(
    primary = Gold,
    onPrimary = AmoledBlack,
    primaryContainer = SurfaceLevel3,
    onPrimaryContainer = GoldLight,
    secondary = GoldDim,
    onSecondary = AmoledBlack,
    secondaryContainer = SurfaceLevel2,
    onSecondaryContainer = TextPrimary,
    tertiary = GoldLight,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceLevel1,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceLevel2,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF4A4237),
    outlineVariant = SurfaceLevel3,
    error = Danger,
    onError = AmoledBlack,
)

/**
 * Letterspaced caps for section labels, and plain text for everything else.
 *
 * The letter spacing is the one typographic decision carried over from the
 * widget: section labels there are tracked-out capitals, and the same rhythm in
 * the app makes the two read as one product.
 */
private val BlackGoldType = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
    ),
)

@Composable
fun BlackGoldTheme(content: @Composable () -> Unit) {
    // The pack is AMOLED-only. There is no light variant to pick, so the system
    // dark-mode flag is deliberately ignored: a user who forces light mode
    // still gets black, because black is the product.
    @Suppress("UNUSED_EXPRESSION")
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = BlackGoldScheme,
        typography = BlackGoldType,
        content = content,
    )
}