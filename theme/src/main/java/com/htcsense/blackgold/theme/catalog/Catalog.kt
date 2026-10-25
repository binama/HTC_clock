package com.htcsense.blackgold.theme.catalog

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.htcsense.blackgold.theme.R

/**
 * What the Theme Pack is, and what it can honestly promise.
 *
 * The product is deliberately split into two tiers because the icon pack has a
 * hard platform dependency the wallpapers do not:
 *
 *  - **Stock HyperOS / MIUI launcher** - wallpapers, the search widget, presets
 *    and this preview screen. Nothing extra to install.
 *  - **Nova / Lawnchair / Smart Launcher / Niagara** - everything above plus the
 *    Black & Gold icon pack.
 *
 * The split is discovered at runtime rather than hard-coded, so the app never
 * tells the user an icon pack applied when it did not.
 */
object LauncherSupport {

    /** The action every compatible launcher listens for. Not a platform API. */
    const val ACTION_ICON_PACK = "org.adw.launcher.THEMES"

    private val CATEGORY_DEFAULT = "android.intent.category.DEFAULT"

    /**
     * True when some installed launcher can actually apply the icon pack.
     *
     * Resolving the intent is the reliable test: enumerating launcher packages
     * would mean maintaining a list, and any new launcher that adopts the
     * standard would be missed.
     *
     * Our own package MUST be excluded. This app declares
     * `org.adw.launcher.THEMES` on [IconPackActivity] so launchers can find the
     * pack, which means it also matches its own query - and since an icon pack
     * app is very often the only thing declaring that action, the naive version
     * of this check answered "supported" on a device with nothing that could
     * apply it. Verified on the POCO X6 Pro: after installing the Theme Pack,
     * the only handler for the action was our own activity, and the preview
     * screen claimed the icon pack was available.
     */
    fun iconPackSupported(context: Context): Boolean {
        val intent = Intent(ACTION_ICON_PACK).addCategory(CATEGORY_DEFAULT)
        val self = context.packageName
        return context.packageManager
            .queryIntentActivities(intent, 0)
            .any { it.activityInfo?.packageName != self }
    }

    /** The launcher's own class name, or null when only the stock one is present. */
    fun activeLauncherPackage(context: Context): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(intent, 0) ?: return null
        return resolved.activityInfo?.packageName
    }

    fun isStockLauncher(context: Context): Boolean {
        val pkg = activeLauncherPackage(context) ?: return true
        return pkg == "com.mi.android.globallauncher"
    }

    /**
     * Why the icon pack is or is not usable right now.
     *
     * A boolean cannot carry this. The two "no" cases need different text and
     * different advice - one means "you are on the stock launcher, which never
     * supported icon packs", the other means "your launcher is fine, we just
     * found nothing listening for the standard action" - and collapsing them
     * into one grey card is how an app ends up quietly implying it works.
     */
    enum class IconPackStatus {
        /** Something other than us handles `org.adw.launcher.THEMES`. */
        SUPPORTED,

        /** The active home app is the stock MIUI/HyperOS launcher. */
        STOCK_LAUNCHER,

        /** Not the stock launcher, yet still nothing listening for the action. */
        NO_COMPATIBLE_LAUNCHER,
    }

    fun iconPackStatus(context: Context): IconPackStatus = when {
        iconPackSupported(context) -> IconPackStatus.SUPPORTED
        isStockLauncher(context) -> IconPackStatus.STOCK_LAUNCHER
        else -> IconPackStatus.NO_COMPATIBLE_LAUNCHER
    }
}

/**
 * One wallpaper in the generated set.
 *
 * [drawableRes] names a file produced by `tools/gen_wallpapers.py`; the ids
 * follow the same order the generator writes them, so a wallpaper added there
 * needs one entry here and nothing else.
 */
data class Wallpaper(
    val key: String,
    @param:DrawableRes val drawableRes: Int,
    val descriptionKey: Int,
)

/** The eight pieces, ordered from quietest to richest for the first-run screen. */
val WALLPAPERS: List<Wallpaper> = listOf(
    Wallpaper("minimal", R.drawable.wallpaper_minimal, R.string.wallpaper_minimal),
    Wallpaper("rings", R.drawable.wallpaper_rings, R.string.wallpaper_rings),
    Wallpaper("marble", R.drawable.wallpaper_marble, R.string.wallpaper_marble),
    Wallpaper("carbon", R.drawable.wallpaper_carbon, R.string.wallpaper_carbon),
    Wallpaper("tech", R.drawable.wallpaper_tech, R.string.wallpaper_tech),
    Wallpaper("rock", R.drawable.wallpaper_rock, R.string.wallpaper_rock),
    Wallpaper("flow", R.drawable.wallpaper_flow, R.string.wallpaper_flow),
    Wallpaper("luxury", R.drawable.wallpaper_luxury, R.string.wallpaper_luxury),
)

/**
 * The order in which the theme is assembled on the phone (clock.md section 55).
 *
 * Only the wallpaper and the preview are performed by this app. Widgets, the
 * icon pack and the dock belong to the launcher: adding a widget or changing a
 * dock needs privileged APIs no ordinary app is granted, and the stock MIUI
 * launcher exposes none. A numbered guide the user follows is honest;
 * pretending to do those steps automatically would be a promise the platform
 * will not keep. Every step names the screen or system surface that performs it.
 */
data class SetupStep(val titleKey: Int, val bodyKey: Int)

val APPLY_THEME_STEPS: List<SetupStep> = listOf(
    SetupStep(R.string.step_wallpaper_title, R.string.step_wallpaper_body),
    SetupStep(R.string.step_widget_title, R.string.step_widget_body),
    SetupStep(R.string.step_search_title, R.string.step_search_body),
    SetupStep(R.string.step_iconpack_title, R.string.step_iconpack_body),
    SetupStep(R.string.step_launcher_title, R.string.step_launcher_body),
    SetupStep(R.string.step_dock_title, R.string.step_dock_body),
    SetupStep(R.string.step_preview_title, R.string.step_preview_body),
)

/**
 * MIUI Themes is described, never driven.
 *
 * Applying an MIUI theme means writing into a closed scheme that
 * `com.android.thememanager` only accepts through its own UI; verified on the
 * device, it declares no intent a third-party app can use. So the app links the
 * user to the Themes app and explains the path, and does not attempt to
 * integrate with it.
 */
object MiuiThemes {
    const val PACKAGE = "com.android.thememanager"

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun launchIntent(): Intent = Intent().setPackage(PACKAGE)
}
