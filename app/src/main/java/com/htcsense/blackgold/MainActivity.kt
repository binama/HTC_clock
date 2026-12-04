package com.htcsense.blackgold

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.htcsense.blackgold.alarms.AlarmFirePayload
import com.htcsense.blackgold.alarms.AlarmRinging
import com.htcsense.blackgold.alarms.AlarmService
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.SettingsRepository
import com.htcsense.blackgold.data.WeatherSource
import com.htcsense.blackgold.receiver.CalendarReminders
import com.htcsense.blackgold.theme.ui.MainActivity as ThemePackActivity
import com.htcsense.blackgold.ui.BlackGoldTheme
import com.htcsense.blackgold.ui.AlarmRingingSurface
import com.htcsense.blackgold.ui.CalendarScreen
import com.htcsense.blackgold.ui.AlarmScreen
import com.htcsense.blackgold.ui.MainScreen
import com.htcsense.blackgold.ui.RootTab
import com.htcsense.blackgold.ui.SettingsScreen
import com.htcsense.blackgold.ui.WeatherScreen
import com.htcsense.blackgold.ui.materialFor
import com.htcsense.blackgold.util.LocationUtils
import com.htcsense.blackgold.util.LocaleUtils
import com.htcsense.blackgold.widget.WidgetPusher
import com.htcsense.blackgold.widget.WidgetRenderer
import com.htcsense.blackgold.widget.WidgetUpdater
import java.time.LocalDate
import java.time.YearMonth
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settingsRepository: SettingsRepository

    // Hoisted out of setContent so a widget tap that re-delivers the activity
    // (onNewIntent, because MainActivity is singleTop) can move the visible
    // screen without recreating it.
    private val screen = mutableStateOf(Screen.Main)
    private var openedFromWidget = false
    private val forecastDay = mutableStateOf<Long?>(null)
    private val forecastHour = mutableStateOf<Long?>(null)
    private val forecastLaunch = mutableIntStateOf(0)

    /**
     * The screen Settings was opened from.
     *
     * Closing Settings has to land the user back where they came from; sending
     * them to Home instead made the gear feel like it had moved them somewhere
     * they had to walk back from.
     */
    private val settingsReturn = mutableStateOf(Screen.Main)

    /**
     * The calendar's month and selected day, kept for the life of the process.
     *
     * The screens here are not a navigation graph: switching tabs disposes the
     * one leaving, so state remembered inside a screen dies with it. A tapped
     * date used to be gone after a detour to the alarms, which is not a
     * decision the user took back. Not persisted — leaving the app is allowed
     * to return the calendar to today.
     */
    private val calendarMonth = mutableStateOf(YearMonth.now())
    private val calendarDate = mutableStateOf(LocalDate.now())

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
        app.alarmRepository.restoreSchedule()

        applyLaunchIntent(intent, freshLaunch = false)
        if (savedInstanceState != null) {
            openedFromWidget = savedInstanceState.getBoolean(STATE_WIDGET_ENTRY, openedFromWidget)
            screen.value = Screen.entries.firstOrNull { it.name == savedInstanceState.getString(STATE_SCREEN) }
                ?: screen.value
            settingsReturn.value = Screen.entries
                .firstOrNull { it.name == savedInstanceState.getString(STATE_SETTINGS_RETURN) }
                ?: Screen.Main
            forecastDay.value = savedInstanceState.getLong(STATE_FORECAST_DAY, Long.MIN_VALUE)
                .takeUnless { it == Long.MIN_VALUE }
            forecastHour.value = savedInstanceState.getLong(STATE_FORECAST_HOUR, Long.MIN_VALUE)
                .takeUnless { it == Long.MIN_VALUE }
        }

        setContent {
            // Collected above the theme so the menu chrome follows the selected
            // widget theme (silver for Platinum/Carbon), not a fixed gold.
            val settings by settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = Settings())
            BlackGoldTheme(theme = settings.theme) {
                val readings by app.weatherRepository.readings
                    .collectAsStateWithLifecycle()
                val weather = readings[settings.weatherSource]?.takeIf { it.matchesLocation(settings) }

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
                var settingsReturn by this@MainActivity.settingsReturn
                val openSettings: () -> Unit = {
                    settingsReturn = screen
                    screen = Screen.Settings
                }

                val navigateToTab: (RootTab) -> Unit = { tab ->
                    val destination = tab.screen()
                    if (screen != destination) {
                        openedFromWidget = false
                        forecastDay.value = null
                        forecastHour.value = null
                        screen = destination
                    }
                }
                BackHandler(enabled = screen != Screen.Main, onBack = ::goBack)

                val ringing by AlarmRinging.current.collectAsStateWithLifecycle()

                Box(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        Screen.Main -> MainScreen(
                            settings = settings,
                            weather = weather,
                            exactAlarmAllowed = exactAlarmAllowed,
                            onOpenSettings = openSettings,
                            onAddWidget = ::showAddWidgetDialog,
                            onRequestLocation = ::enableAutoLocation,
                            onRequestExactAlarm = ::launchExactAlarmSettings,
                            onRefresh = { refreshWeather(force = true) },
                            cityOverride = debugCity.value,
                            tempOverride = debugTempC.value,
                            onNavigate = navigateToTab,
                        )

                        Screen.Settings -> SettingsScreen(
                            settings = settings,
                            repository = settingsRepository,
                            weatherRepository = app.weatherRepository,
                            onAutoLocationChanged = ::onAutoLocationChanged,
                            onSettingsApplied = {
                                lifecycleScope.launch {
                                    WidgetPusher.pushAllWithLatestSettings(this@MainActivity)
                                }
                            },
                            onWeatherSettingsChanged = { refreshWeather(force = true, repaintBeforeFetch = true) },
                            onLanguageChanged = ::onLanguageChanged,
                            exactAlarmAllowed = exactAlarmAllowed,
                            onRequestExactAlarm = ::launchExactAlarmSettings,
                            onOpenAlarms = { screen = Screen.Alarm },
                            onOpenThemePack = { startActivity(Intent(this@MainActivity, ThemePackActivity::class.java)) },
                            onAddSearchWidget = ::addSearchWidget,
                            onBack = ::goBack,
                        )

                        Screen.Weather -> WeatherScreen(
                            settings = settings,
                            weather = weather,
                            selectedDay = forecastDay.value,
                            selectedHour = forecastHour.value,
                            forecastLaunch = forecastLaunch.intValue,
                            onSelectDay = { forecastDay.value = it },
                            onBack = ::goBack,
                            onOpenSettings = openSettings,
                            onNavigate = navigateToTab,
                        )

                        Screen.Calendar -> CalendarScreen(
                            settings = settings,
                            weather = weather,
                            eventRepository = app.eventRepository,
                            month = calendarMonth.value,
                            selected = calendarDate.value,
                            onMonthChange = { calendarMonth.value = it },
                            onSelect = { calendarDate.value = it },
                            onBack = ::goBack,
                            onOpenSettings = openSettings,
                            onNavigate = navigateToTab,
                        )

                        Screen.Alarm -> AlarmScreen(
                            settings = settings,
                            repository = app.alarmRepository,
                            weather = weather,
                            onBack = ::goBack,
                            onOpenSettings = openSettings,
                            onNavigate = navigateToTab,
                        )
                    }

                    // Android will not raise a full-screen activity over an
                    // unlocked screen, so an alarm that lands while this app is
                    // in front would otherwise be sound with no picture and no
                    // way to answer it. The same surface the ringing activity
                    // uses, on the same snapshot, over whatever tab is open.
                    ringing?.let { payload ->
                        BackHandler { } // answering is the only way out
                        val night = settings.dayNight.isNight(
                            nowMs = Calendar.getInstance().timeInMillis,
                            sunriseAt = weather?.sunriseAt,
                            sunsetAt = weather?.sunsetAt,
                        )
                        val material = remember(settings.theme, night) {
                            materialFor(settings.theme, night)
                        }
                        AlarmRingingSurface(
                            material = material,
                            payload = payload,
                            use24Hour = settings.use24Hour,
                            onStop = { answerAlarm(AlarmService.ACTION_STOP, null) },
                            onSnooze = { answerAlarm(AlarmService.ACTION_SNOOZE, payload) },
                        )
                    }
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

    private fun addSearchWidget() {
        // HyperOS can accept a pin request without showing the confirmation.
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.settings_add_search_widget)
            .setMessage(R.string.add_search_widget_instructions)
            .setPositiveButton(android.R.string.ok, null)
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
            if (enabled) enableAutoLocation() else refreshWeather(force = true, repaintBeforeFetch = true)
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
            val settings = settingsRepository.settings.first()
            WidgetPusher.pushAll(this@MainActivity, settings)
            LocaleUtils.applyToApp(tag)
        }
    }

    private fun refreshWeather(force: Boolean, repaintBeforeFetch: Boolean = false) {
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            if (repaintBeforeFetch) WidgetPusher.pushAll(this@MainActivity, settings)
            (application as HTCApp).weatherRepository.refresh(settings, force = force, userActive = true)
            WidgetPusher.pushAllWithLatestSettings(this@MainActivity)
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

    private fun goBack() {
        if (screen.value == Screen.Settings) {
            screen.value = settingsReturn.value
            return
        }
        forecastDay.value = null
        forecastHour.value = null
        screen.value = Screen.Main
        if (openedFromWidget) {
            openedFromWidget = false
            if (!moveTaskToBack(true)) finish()
        }
    }

    /** A widget destination starts its own Back route even on a warm entry. */
    private fun applyLaunchIntent(intent: Intent?, freshLaunch: Boolean) {
        val action = intent?.action
        val widgetDestination = when (action) {
            WidgetRenderer.ACTION_OPEN_DETAILS -> Screen.Weather
            WidgetRenderer.ACTION_OPEN_ALARM -> Screen.Alarm
            WidgetRenderer.ACTION_OPEN_CALENDAR -> Screen.Calendar
            CalendarReminders.ACTION_OPEN -> Screen.Calendar
            else -> null
        }
        openedFromWidget = widgetDestination != null
        if (action == CalendarReminders.ACTION_OPEN) {
            val day = intent?.data?.lastPathSegment?.toLongOrNull()
                ?.let { runCatching { LocalDate.ofEpochDay(it) }.getOrNull() }
                ?.takeIf { it.year in 1900..2100 }
                ?: LocalDate.now()
            calendarDate.value = day
            calendarMonth.value = YearMonth.from(day)
        }
        val forecastPath = intent?.data
            ?.takeIf {
                action == WidgetRenderer.ACTION_OPEN_DETAILS &&
                    it.scheme == WidgetRenderer.FORECAST_SCHEME && it.host == WidgetRenderer.FORECAST_HOST
            }
            ?.pathSegments.orEmpty()
        forecastDay.value = forecastPath.singleOrNull()?.toLongOrNull()
        forecastHour.value = if (forecastPath.size == 2 && forecastPath[0] == WidgetRenderer.FORECAST_HOUR_PATH) {
            forecastPath[1].toLongOrNull()
        } else null
        if (forecastDay.value != null || forecastHour.value != null) forecastLaunch.intValue++
        if (widgetDestination != null) screen.value = widgetDestination
        else if (freshLaunch) screen.value = Screen.Main
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SCREEN, screen.value.name)
        outState.putString(STATE_SETTINGS_RETURN, settingsReturn.value.name)
        outState.putBoolean(STATE_WIDGET_ENTRY, openedFromWidget)
        forecastDay.value?.let { outState.putLong(STATE_FORECAST_DAY, it) }
        forecastHour.value?.let { outState.putLong(STATE_FORECAST_HOUR, it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyDebugSamples(intent)
        applyLaunchIntent(intent, freshLaunch = true)
    }

    override fun onResume() {
        super.onResume()
        CalendarReminders.refresh(this)
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            if (settings.weatherSource == WeatherSource.MET_NORWAY) {
                val repository = (application as HTCApp).weatherRepository
                val previous = repository.cached(settings)
                if (repository.refreshIfStale(settings, userActive = true) !== previous) {
                    WidgetPusher.pushAllWithLatestSettings(this@MainActivity)
                }
            }
        }
    }

    /**
     * Hand an answer to the service that owns the sound.
     *
     * The in-app surface has to reach the same two actions the ringing
     * activity's buttons do, carrying the same snapshot — a snooze without it
     * would have nothing to re-arm, because a one-shot has left the list before
     * the user ever presses the button.
     */
    private fun answerAlarm(action: String, payload: AlarmFirePayload?) {
        val intent = Intent(this, AlarmService::class.java).setAction(action)
        payload?.writeInto(intent)
        runCatching { startService(intent) }
    }

    /** Where a root tab leads; the bar on every root screen uses it. */
    private fun RootTab.screen(): Screen = when (this) {
        RootTab.Home -> Screen.Main
        RootTab.Weather -> Screen.Weather
        RootTab.Alarm -> Screen.Alarm
        RootTab.Calendar -> Screen.Calendar
    }

    private enum class Screen { Main, Settings, Weather, Calendar, Alarm }

    /** Debug builds only — see [debugCity]. Missing extras clear the overrides. */
    private fun applyDebugSamples(intent: Intent?) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            return
        }
        debugCity.value = intent?.getStringExtra(EXTRA_DEBUG_CITY)
        debugTempC.value = intent?.getIntExtra(EXTRA_DEBUG_TEMP_C, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }?.toFloat()
    }

    companion object {
        private const val STATE_SCREEN = "screen"
        private const val STATE_SETTINGS_RETURN = "settings_return"
        private const val STATE_WIDGET_ENTRY = "widget_entry"
        private const val STATE_FORECAST_DAY = "forecast_day"
        private const val STATE_FORECAST_HOUR = "forecast_hour"
        /** Debug-only intent extras; see [debugCity]. */
        private const val EXTRA_DEBUG_CITY = "debug_city"
        private const val EXTRA_DEBUG_TEMP_C = "debug_temp_c"
    }
}
