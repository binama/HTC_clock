package com.htcsense.blackgold.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.design.AppPalette
import com.htcsense.blackgold.design.GoldPalette

/**
 * The palette the app screens read, wrapped as Compose [Color]s.
 *
 * Screens pull this instead of touching [GoldPalette] directly, so a Platinum
 * or Carbon widget drives a silver menu rather than a gold one. Gold themes
 * resolve to the identical [GoldPalette] values.
 */
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceDark: Color,
    val accent: Color,
    val accentLight: Color,
    val accentDim: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,
) {
    companion object {
        fun of(palette: AppPalette) = AppColors(
            background = Color(palette.background),
            surface = Color(palette.surface),
            surfaceDark = Color(palette.surfaceDark),
            accent = Color(palette.accent),
            accentLight = Color(palette.accentLight),
            accentDim = Color(palette.accentDim),
            border = Color(palette.border),
            textPrimary = Color(palette.textPrimary),
            textSecondary = Color(palette.textSecondary),
            textMuted = Color(palette.textMuted),
            onAccent = Color(palette.onAccent),
        )
    }
}

val LocalAppColors: ProvidableCompositionLocal<AppColors> = staticCompositionLocalOf {
    AppColors.of(AppPalette.of(WidgetTheme.LUXURY))
}

private fun colorSchemeFor(palette: AppPalette) = darkColorScheme(
    primary = Color(palette.accent),
    onPrimary = Color(palette.onAccent),
    secondary = Color(palette.accentLight),
    onSecondary = Color(palette.onAccent),
    background = Color(palette.background),
    onBackground = Color(palette.textPrimary),
    surface = Color(palette.surface),
    onSurface = Color(palette.textPrimary),
    surfaceVariant = Color(palette.surface),
    onSurfaceVariant = Color(palette.textSecondary),
    outline = Color(palette.border),
)

private fun typographyFor(palette: AppPalette) = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = Color(palette.textPrimary),
        letterSpacing = 1.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(palette.textPrimary),
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        color = Color(palette.textSecondary),
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        color = Color(palette.textMuted),
        letterSpacing = 1.sp,
    ),
)

@Composable
fun BlackGoldTheme(theme: WidgetTheme = WidgetTheme.LUXURY, content: @Composable () -> Unit) {
    val palette = AppPalette.of(theme)
    MaterialTheme(
        colorScheme = colorSchemeFor(palette),
        typography = typographyFor(palette),
        content = {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalAppColors provides AppColors.of(palette),
                content = content,
            )
        },
    )
}
