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
import com.htcsense.blackgold.ui.MainScreen
import com.htcsense.blackgold.ui.SettingsScreen
import com.htcsense.blackgold.util.LocationUtils
import com.htcsense.blackgold.util.LocaleUtils
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetUpdater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settingsRepository: SettingsRepository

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

        // Re-apply the stored language before the first composition so the UI is
        // never rendered once in the wrong locale.
        lifecycleScope.launch {
            val tag = settingsRepository.settings.first().languageTag
            LocaleUtils.applyToApp(tag)
        }

        // Make sure the minute alarm exists even if the widget was never resized.
        WidgetUpdater.scheduleNextTick(this)

        setContent {
            BlackGoldTheme {
                val settings by settingsRepository.settings
                    .collectAsStateWithLifecycle(initialValue = Settings())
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

                var screen by remember { mutableStateOf(Screen.Main) }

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

    private enum class Screen { Main, Settings }
}