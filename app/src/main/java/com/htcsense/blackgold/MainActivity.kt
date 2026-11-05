package com.htcsense.blackgold

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.ui.BlackGoldTheme
import com.htcsense.blackgold.ui.CalendarScreen
import com.htcsense.blackgold.ui.AlarmScreen
import com.htcsense.blackgold.ui.MainScreen
import com.htcsense.blackgold.ui.RootTab
import com.htcsense.blackgold.ui.SettingsScreen
import com.htcsense.blackgold.ui.WeatherDetailsScreen
import com.htcsense.blackgold.util.LocationUtils
import com.htcsense.blackgold.util.LocaleUtils
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetRenderer
import com.htcsense.blackgold.widget.WidgetUpdater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settingsRepository: SettingsRepository

    // Hoisted out of setContent so a widget tap that re-delivers the activity
    // (onNewIntent, because MainActivity is singleTop) can move the visible
    // screen without recreating it.
    private val screen = mutableStateOf(Screen.Main)

    /**
     * Debug builds only. `am start --es debug_city "..." --ef debug_temp_c -18`
     * renders a city name and a temperature the live feed does not currently
     * produce, so the one-line ellipsis and the negative hero can be checked
     * without rewriting the user's real settings. A release build carries no
     * FLAG_DEBUGGABLE, so neither extra is ever read.
     */
    private val debugCity = mutableStateOf<String?>(null)
    private val debugTempC = mutableStateOf<Float?>(null)

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            lifecycleScope.launch {
                if (granted) {
                    refreshWeather(force = true)
                } else {
                    // Location is optional: fall back to the manual city so the
                    // widget keeps working (spec section 9).
                    settingsRepository.setAutoLocation(false)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as HTCApp
        settingsRepository = app.settingsRepository
        applyDebugSamples(intent)

        // Re-apply the stored language before the first composition so the UI is
        // never rendered once in the wrong locale.
        lifecycleScope.launch {
            val tag = settingsRepository.settings.first().languageTag
            LocaleUtils.applyToApp(tag)
        }

        // Make sure the minute alarm exists even if the widget was never resized.
        WidgetUpdater.scheduleNextTick(this)

        // Re-arm the user's alarms: a force-stop on this launcher can drop
        // pending wake-ups, and opening the app is a cheap chance to restore them.
        com.htcsense.blackgold.alarms.AlarmScheduler.rescheduleAll(this, app.alarmRepository.current())

        applyLaunchIntent(intent, freshLaunch = false)

        setContent {
            // Collected above the theme so the menu chrome follows the selected
            // widget theme (silver for Platinum/Carbon), not a fixed gold.
            val settings by settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = Settings())
            BlackGoldTheme(theme = settings.theme) {
                val weather by app.weatherRepository.state
                    .collectAsStateWithLifecycle()

                // Re-read on every resume: the user grants this in system
                // Settings and walks back, and this activity is never recreated.
                var exactAlarmAllowed by remember {
                    mutableStateOf(WidgetUpdater.hasExactAlarmPermission(this))
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            exactAlarmAllowed =
                                WidgetUpdater.hasExactAlarmPermission(this@MainActivity)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                var screen by this@MainActivity.screen

                when (screen) {
                    Screen.Main -> MainScreen(
                        settings = settings,
                        weather = weather,
                        exactAlarmAllowed = exactAlarmAllowed,
                        onOpenSettings = { screen = Screen.Settings },
                        onAddWidget = ::showAddWidgetDialog,
                        onRequestLocation = ::enableAutoLocation,
                        onRequestExactAlarm = ::launchExactAlarmSettings,
                        onRefresh = { refreshWeather(force = true) },
                        cityOverride = debugCity.value,
                        tempOverride = debugTempC.value,
                        onNavigate = { tab ->
                            screen = when (tab) {
                                RootTab.Weather -> Screen.Details
                                RootTab.Alarm -> Screen.Alarm
                                RootTab.Calendar -> Screen.Calendar
                                RootTab.Home -> Screen.Main
                            }
                        },
                    )

                    Screen.Settings -> SettingsScreen(
                        settings = settings,
                        repository = settingsRepository,
                        weatherRepository = app.weatherRepository,
                        onAutoLocationChanged = ::onAutoLocationChanged,
                        onSettingsApplied = { refreshWeather(force = true) },
                        onLanguageChanged = ::onLanguageChanged,
                        onBack = { screen = Screen.Main },
                    )

                    Screen.Details -> WeatherDetailsScreen(
                        settings = settings,
                        weather = weather,
                        onBack = { screen = Screen.Main },
                        onOpenSettings = { screen = Screen.Settings },
                    )

                    Screen.Calendar -> CalendarScreen(
                        settings = settings,
                        weather = weather,
                        eventRepository = app.eventRepository,
                        onBack = { screen = Screen.Main },
                        onOpenSettings = { screen = Screen.Settings },
                        onNavigate = { tab ->
                            screen = when (tab) {
                                RootTab.Home -> Screen.Main
                                RootTab.Weather -> Screen.Details
                                RootTab.Alarm -> Screen.Alarm
                                RootTab.Calendar -> Screen.Calendar
                            }
                        },
                    )

                    Screen.Alarm -> AlarmScreen(
                        settings = settings,
                        repository = app.alarmRepository,
                        weather = weather,
                        onBack = { screen = Screen.Main },
                        onOpenSettings = { screen = Screen.Settings },
                        onNavigate = { tab ->
                            screen = when (tab) {
                                RootTab.Home -> Screen.Main
                                RootTab.Weather -> Screen.Details
                                RootTab.Calendar -> Screen.Calendar
                                RootTab.Alarm -> Screen.Alarm
                            }
                        },
                    )
                }
            }
        }
    }

    /**
     * Why this does not call ACTION_APPWIDGET_PICK any more.
     *
     * That action opens com.android.settings' ActivityPicker. On this HyperOS
     * build the picker crashes while inflating its own layout/pick_item:
     *
     *   FATAL EXCEPTION: main (Process: com.android.settings)
     *   android.view.InflateException: layout/pick_item line #17: Error inflating class
     *   Caused by: java.lang.UnsupportedOperationException: Failed to resolve
     *     attribute at index 13 ... Theme.DeviceDefault.Dialog.Alert.DayNight
     *     at android.widget.TextView.<init>
     *     at com.android.settings.ActivityPicker$PickAdapter.getView
     *
     * It is a platform bug, not ours, and nothing in the app can prevent it. The
     * supported route is the launcher itself, so we explain that instead of
     * navigating the user into a crashing screen.
     */
    private fun showAddWidgetDialog() {
        val message = getString(R.string.add_widget_instructions)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.add_widget_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.add_widget_open_launcher) { _, _ ->
                runCatching {
                    startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS))
                }
            }
            .show()
    }

    private fun enableAutoLocation() {
        if (LocationUtils.hasPermission(this)) {
            lifecycleScope.launch { refreshWeather(force = true) }
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    private fun onAutoLocationChanged(enabled: Boolean) {
        lifecycleScope.launch {
            settingsRepository.setAutoLocation(enabled)
            if (enabled) enableAutoLocation() else refreshWeather(force = true)
        }
    }

    /**
     * A language change has to reach both halves of the app.
     *
     * The activity is recreated by the App Languages API; placed widgets are
     * rendered outside any activity, so they are repushed explicitly with the
     * new tag. No reinstall is needed.
     */
    private fun onLanguageChanged(tag: String) {
        lifecycleScope.launch {
            settingsRepository.setLanguage(tag)
            LocaleUtils.applyToApp(tag)
            val settings = settingsRepository.settings.first()
            WidgetPusher.pushAll(this@MainActivity, settings)
        }
    }

    private fun refreshWeather(force: Boolean) {
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            (application as HTCApp).weatherRepository.refresh(settings, force = force)
            WidgetPusher.pushAll(this@MainActivity, settings)
        }
    }

    /**
     * Without the exact-alarm permission the tick degrades to an inexact alarm.
     * Offering the settings page is honest about that trade-off.
     *
     * The action string is used directly: the constant is not present on every
     * compileSdk we may build against, and the value is stable since Android 12.
     */
    private fun launchExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            startActivity(
                Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM")
                    .setData(Uri.parse("package:$packageName"))
            )
        }
    }

    /**
     * A widget tap on the weather block carries [WidgetRenderer.ACTION_OPEN_DETAILS]
     * and lands on the details screen; any other launch opens the app home.
     *
     * MainActivity is singleTask, so a second launch does not recreate it - it
     * arrives through onNewIntent while the previous screen is still showing.
     * Without the reset below, tapping the weather and then the app icon left the
     * user stranded on Details, and the settings taps that followed hit the wrong
     * screen. [freshLaunch] distinguishes that warm re-entry (reset to Main) from
     * a cold start (already Main, only Details if the action says so).
     */
    private fun applyLaunchIntent(intent: Intent?, freshLaunch: Boolean) {
        val action = intent?.action
        when {
            action == WidgetRenderer.ACTION_OPEN_DETAILS -> screen.value = Screen.Details
            action == WidgetRenderer.ACTION_OPEN_ALARM -> screen.value = Screen.Alarm
            action == WidgetRenderer.ACTION_OPEN_CALENDAR -> screen.value = Screen.Calendar
            freshLaunch -> screen.value = Screen.Main
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyDebugSamples(intent)
        applyLaunchIntent(intent, freshLaunch = true)
    }

    /** Debug builds only — see [debugCity]. Missing extras clear the overrides. */
    private fun applyDebugSamples(intent: Intent?) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            return
        }
        debugCity.value = intent?.getStringExtra(EXTRA_DEBUG_CITY)
        debugTempC.value = intent?.getIntExtra(EXTRA_DEBUG_TEMP_C, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }?.toFloat()
    }

    private enum class Screen { Main, Settings, Details, Calendar, Alarm }

    companion object {
        /** Debug-only intent extras; see [debugCity]. */
        private const val EXTRA_DEBUG_CITY = "debug_city"
        private const val EXTRA_DEBUG_TEMP_C = "debug_temp_c"
    }
}