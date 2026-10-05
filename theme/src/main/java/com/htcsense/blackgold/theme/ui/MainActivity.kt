package com.htcsense.blackgold.theme.ui

import android.app.WallpaperManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.htcsense.blackgold.theme.catalog.LauncherSupport
import com.htcsense.blackgold.theme.catalog.MiuiThemes
import com.htcsense.blackgold.theme.catalog.Wallpaper

/**
 * Theme Pack entry point.
 *
 * Applies wallpapers and hosts the preview screen. Deliberately does not try to
 * install, apply or reach into MIUI Themes: that app exposes no intent a
 * third-party app can use, and a normal app holds no permission to write theme
 * settings. The screen links the user across instead.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            var appliedKey by remember { mutableStateOf<String?>(null) }

            ThemePreviewScreen(
                iconPackSupported = remember { LauncherSupport.iconPackSupported(context) },
                miuiThemesInstalled = remember { MiuiThemes.isInstalled(context) },
                appliedWallpaperKey = appliedKey,
                onApplyWallpaper = { wallpaper ->
                    appliedKey = if (applyWallpaper(context, wallpaper)) wallpaper.key else appliedKey
                },
                onOpenMiuiThemes = {
                    // Best effort: the Themes app may refuse a bare launch on
                    // some builds, and that must not take the app down.
                    runCatching { startActivity(MiuiThemes.launchIntent()) }
                },
            )
        }
    }

    /**
     * Applies a wallpaper through [WallpaperManager].
     *
     * `SET_WALLPAPER` is a normal permission, so no runtime prompt is involved.
     * The bitmap is decoded from the drawable rather than kept in memory: the
     * native 1220x2712 PNGs are several MB each and decoding all eight up front
     * would be a noticeable allocation for a screen that shows thumbnails.
     *
     * @return true when the system accepted it.
     */
    private fun applyWallpaper(
        context: android.content.Context,
        wallpaper: Wallpaper,
    ): Boolean = runCatching {
        val bitmap = context.resources.getDrawable(wallpaper.drawableRes, null)
            .toBitmap(context)
        WallpaperManager.getInstance(context).setBitmap(bitmap)
        true
    }.getOrElse { error ->
        android.util.Log.w("ThemePack", "could not apply ${wallpaper.key}", error)
        false
    }

    private fun android.graphics.drawable.Drawable.toBitmap(
        context: android.content.Context,
    ): android.graphics.Bitmap {
        if (this is android.graphics.drawable.BitmapDrawable) {
            return bitmap
        }
        val width = intrinsicWidth.coerceAtLeast(1)
        val height = intrinsicHeight.coerceAtLeast(1)
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        setBounds(0, 0, width, height)
        draw(canvas)
        return bitmap
    }
}
