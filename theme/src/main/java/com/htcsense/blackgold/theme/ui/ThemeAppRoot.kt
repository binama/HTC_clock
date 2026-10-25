package com.htcsense.blackgold.theme.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.ApplyResult
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
import com.htcsense.blackgold.theme.catalog.Wallpaper
import com.htcsense.blackgold.theme.catalog.WallpaperApplier
import com.htcsense.blackgold.theme.catalog.WallpaperRole
import com.htcsense.blackgold.theme.data.SelectionStore
import com.htcsense.blackgold.theme.ui.screens.AboutScreen
import com.htcsense.blackgold.theme.ui.screens.ConfirmApplyScreen
import com.htcsense.blackgold.theme.ui.screens.IconPackScreen
import com.htcsense.blackgold.theme.ui.screens.PresetsScreen
import com.htcsense.blackgold.theme.ui.screens.ThemePreviewScreen
import com.htcsense.blackgold.theme.ui.screens.WallpaperDetailScreen
import com.htcsense.blackgold.theme.ui.components.StatusBanner
import com.htcsense.blackgold.theme.ui.screens.WallpapersScreen

/** Where the app can be: five tabs, plus two screens that only exist on top of them. */
sealed interface Screen {
    data object Wallpapers : Screen
    data object Presets : Screen
    data object Preview : Screen
    data object IconPack : Screen
    data object About : Screen

    /**
     * [origin] is the tab the detail screen was opened from, so Back returns
     * there. The first build hard-wired Back to Wallpapers and stranded a user
     * who had come in through Presets one screen away from where they started.
     */
    data class Detail(val wallpaperKey: String, val origin: Screen) : Screen

    /** Reached only from a detail screen, and the only way to change a wallpaper. */
    data class ConfirmApply(val wallpaperKey: String, val presetKey: String?, val origin: Screen) : Screen
}

/** The five bottom-bar destinations, in bar order. */
private enum class Tab(val screen: Screen, val titleRes: Int) {
    WALLPAPERS(Screen.Wallpapers, R.string.tab_wallpapers),
    PRESETS(Screen.Presets, R.string.tab_presets),
    PREVIEW(Screen.Preview, R.string.tab_preview),
    ICON_PACK(Screen.IconPack, R.string.tab_icon_pack),
    ABOUT(Screen.About, R.string.tab_about),
}

/** Result banner contents. Errors are named so the user knows what to do next. */
data class StatusMessage(val text: String, val isError: Boolean)

/**
 * The state the whole app reads and writes.
 *
 * Held as one object rather than per-screen state because two screens care about
 * the same facts: the catalogue marks the applied wallpaper, and the detail
 * screen has to know it too. Every mutation the user would expect to survive a
 * restart writes through to [SelectionStore] in the same place, so "saved"
 * cannot be forgotten on one branch of the code and not another.
 */
class ThemeAppState(private val store: SelectionStore) {

    var selectedKey by mutableStateOf(store.selectedWallpaperKey)
    var appliedKey by mutableStateOf(store.appliedWallpaperKey)
    var presetKey by mutableStateOf(store.selectedPresetKey)
    var language by mutableStateOf(store.language)
    var status by mutableStateOf<StatusMessage?>(null)

    private val roles = mutableStateMapOf<String, WallpaperRole>()

    fun select(wallpaperKey: String, presetKey: String?) {
        selectedKey = wallpaperKey
        this.presetKey = presetKey
        store.selectedWallpaperKey = wallpaperKey
        store.selectedPresetKey = presetKey
    }

    /**
     * The approved role, read once per key into an observable map.
     *
     * Wrapped in state because Compose cannot see a plain SharedPreferences
     * read: the first build recomposed with a stale tag after a role change.
     * There is no setter any more - the assignments are approved in code, and
     * the map below is only a cached view of them.
     */
    fun roleOf(wallpaperKey: String): WallpaperRole =
        roles.getOrPut(wallpaperKey) { store.roleOf(wallpaperKey) }

    fun wallpaper(key: String): Wallpaper? = WALLPAPERS.firstOrNull { it.key == key }

    /**
     * Applies a wallpaper and records the outcome.
     *
     * The text of the banner is not built here: this is a plain class, not a
     * composable, so it cannot read string resources. The caller turns the
     * [ApplyResult] into localised text.
     */
    fun apply(context: Context, wallpaperKey: String): ApplyResult {
        val wallpaper = wallpaper(wallpaperKey) ?: return ApplyResult.Failed(
            ApplyResult.Reason.REJECTED,
        )
        val result = WallpaperApplier.apply(context, wallpaper)
        if (result is ApplyResult.Success) {
            appliedKey = wallpaperKey
            store.appliedWallpaperKey = wallpaperKey
        }
        return result
    }

    fun clearStatus() {
        status = null
    }
}

@Composable
fun ThemeAppRoot(
    store: SelectionStore,
    context: Context,
    onLanguageChanged: (String) -> Unit,
) {
    val state = remember { ThemeAppState(store) }
    // The apply itself runs here rather than inside a button callback, because
    // the result has to be turned into localised text and a callback is not a
    // composable scope. The screen only raises the request.
    var pendingApply by remember { mutableStateOf<String?>(null) }
    // Set together with pendingApply so the post-apply detail screen knows which
    // tab the request came from and Back returns there.
    var pendingOrigin by remember { mutableStateOf<Screen>(Screen.Wallpapers) }
    var screen by rememberSaveable(stateSaver = ScreenSaver) {
        mutableStateOf<Screen>(Screen.Wallpapers)
    }
    

    // Back goes up a level before it leaves the app: from the detail screen or
    // the confirmation it returns to what is underneath, and a tab lets the
    // system close the app as usual.
    val isOverlay = screen is Screen.Detail || screen is Screen.ConfirmApply
    BackHandler(enabled = isOverlay) {
        screen = when (val current = screen) {
            is Screen.Detail -> current.origin
            is Screen.ConfirmApply -> Screen.Detail(current.wallpaperKey, current.origin)
            else -> Screen.Wallpapers
        }
    }

    LaunchedEffect(pendingApply) {
        val key = pendingApply ?: return@LaunchedEffect
        val result = state.apply(context, key)
        state.status = StatusMessage(
            // `context.getString`, not `stringResource`: a LaunchedEffect block
            // is not a composable scope. The activity context already carries the
            // locale chosen in attachBaseContext, so the text still follows RU/EN.
            text = when (result) {
                is ApplyResult.Success -> context.getString(R.string.apply_success, key)
                is ApplyResult.Failed -> context.getString(
                    when (result.reason) {
                        ApplyResult.Reason.DENIED -> R.string.apply_error_denied
                        ApplyResult.Reason.NO_SPACE -> R.string.apply_error_memory
                        ApplyResult.Reason.REJECTED -> R.string.apply_error_rejected
                    },
                )
            },
            isError = result is ApplyResult.Failed,
        )
        pendingApply = null
        screen = Screen.Detail(key, pendingOrigin)
    }

    Scaffold(
        containerColor = AmoledBlack,
        bottomBar = {
            if (isOverlay) return@Scaffold
            NavigationBar(containerColor = SurfaceLevel1) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = screen == tab.screen,
                        onClick = { screen = tab.screen },
                        icon = { TabIndicator(selected = screen == tab.screen) },
                        label = {
                            Text(
                                stringResource(tab.titleRes),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Gold,
                            selectedTextColor = GoldLight,
                            indicatorColor = SurfaceLevel3,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                        ),
                    )
                }
            }
        },
    ) { insets ->
        Box(
            Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .padding(insets),
        ) {
            when (val current = screen) {
                Screen.Wallpapers -> WallpapersScreen(
                    state = state,
                    onOpen = { screen = Screen.Detail(it, Screen.Wallpapers) },
                )

                Screen.Presets -> PresetsScreen(
                    state = state,
                    onOpenPreset = { preset ->
                        state.select(preset.wallpaperKey, preset.key)
                        screen = Screen.Detail(preset.wallpaperKey, Screen.Presets)
                    },
                )

                Screen.Preview -> ThemePreviewScreen(state = state)

                Screen.IconPack -> IconPackScreen()

                Screen.About -> AboutScreen(
                    state = state,
                    onLanguageChanged = { tag ->
                        state.language = tag
                        store.language = tag
                        onLanguageChanged(tag)
                    },
                )

                is Screen.Detail -> WallpaperDetailScreen(
                    state = state,
                    wallpaperKey = current.wallpaperKey,
                    onBack = { screen = current.origin },
                    onRequestApply = { key ->
                        screen = Screen.ConfirmApply(key, state.presetKey, current.origin)
                    },
                )

                is Screen.ConfirmApply -> ConfirmApplyScreen(
                    state = state,
                    wallpaperKey = current.wallpaperKey,
                    presetKey = current.presetKey,
                    onBack = { screen = Screen.Detail(current.wallpaperKey, current.origin) },
                    onConfirmed = { key ->
                        pendingOrigin = current.origin
                        pendingApply = key
                    },
                )
            }

            // The banner floats over whichever screen is showing, so a result
            // stays visible after the confirmation screen closes.
            state.status?.let { message ->
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    StatusBanner(
                        text = message.text,
                        isError = message.isError,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * The gold hairline that marks the selected tab.
 *
 * A glyph per tab would mean adding `material-icons-extended` to a module that
 * currently needs no icon library, for five shapes. The product already marks
 * the active thing with a two-pixel gold line everywhere else, so the bar uses
 * the same mark.
 */
@Composable
private fun TabIndicator(selected: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(if (selected) Gold else SurfaceLevel3),
    )
}

/** Screen state survives process death, so a rotation does not lose the detail view. */
private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            is Screen.Detail ->
                "detail:${screen.wallpaperKey}:" +
                    if (screen.origin == Screen.Presets) "presets" else "wallpapers"
            is Screen.ConfirmApply ->
                "confirm:${screen.wallpaperKey}:${screen.presetKey}:" +
                    if (screen.origin == Screen.Presets) "presets" else "wallpapers"
            Screen.Wallpapers -> "tab:wallpapers"
            Screen.Presets -> "tab:presets"
            Screen.Preview -> "tab:preview"
            Screen.IconPack -> "tab:icons"
            Screen.About -> "tab:about"
        }
    },
    restore = { raw ->
        val parts = raw.split(':')
        when (parts.firstOrNull()) {
            "detail" -> Screen.Detail(
                parts[1],
                if (parts.getOrNull(2) == "presets") Screen.Presets else Screen.Wallpapers,
            )
            "confirm" -> Screen.ConfirmApply(
                parts[1],
                parts.getOrNull(2),
                if (parts.getOrNull(3) == "presets") Screen.Presets else Screen.Wallpapers,
            )
            "tab" -> when (parts.getOrNull(1)) {
                "presets" -> Screen.Presets
                "preview" -> Screen.Preview
                "icons" -> Screen.IconPack
                "about" -> Screen.About
                else -> Screen.Wallpapers
            }

            else -> Screen.Wallpapers
        }
    },
)