package com.htcsense.blackgold.widget

import android.animation.ValueAnimator
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.htcsense.blackgold.MainActivity
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.design.ClockAssets
import com.htcsense.blackgold.design.GoldPalette
import com.htcsense.blackgold.design.ThemeSkin
import com.htcsense.blackgold.receiver.TimeTickReceiver
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.weather.WeatherCodeMapper
import com.htcsense.blackgold.widget.WidgetPusher.WeatherRefresh
import java.time.format.DateTimeFormatter

/**
 * Turns a [WidgetState] into a RemoteViews tree.
 *
 * Reads no clock and performs no IO, so the in-app preview and the real widget
 * can share the same inputs. The one exception is [flipState], which exists
 * only so the split-flap transition fires on the digits that changed rather
 * than on every repaint; see the comment where it is used.
 */
object WidgetRenderer {

    const val ACTION_OPEN_ALARM = "com.htcsense.blackgold.action.OPEN_ALARM"
    const val ACTION_OPEN_CALENDAR = "com.htcsense.blackgold.action.OPEN_CALENDAR"
    const val ACTION_REFRESH = "com.htcsense.blackgold.action.REFRESH_WEATHER"
    const val ACTION_OPEN_DETAILS = "com.htcsense.blackgold.action.OPEN_DETAILS"
    const val FORECAST_SCHEME = "htc-clock"
    const val FORECAST_HOST = "forecast"
    const val FORECAST_HOUR_PATH = "hour"

    /**
     * Which flipper child each widget was last left showing, and the digit that
     * was in it.
     *
     * ViewAnimator.setDisplayedChild is a @RemotableViewMethod, which is what
     * makes a RemoteViews transition possible at all - but it calls showOnly
     * unconditionally, so handing it the index the flipper already has replays
     * the animation. Without this map a weather refresh or a slider drag inside
     * one minute would flip every card again, and clock.md §5 says no to
     * constant animation.
     *
     * Keyed by widget, eight ints per entry: the displayed child of each of the
     * four digits and the digit itself. Per digit rather than one parity shared
     * by all four, so only the wheels whose glyph actually moved turn.
     */
    private class FlipFrame(val layout: Int, val childrenAndDigits: IntArray)

    private val flipState = java.util.concurrent.ConcurrentHashMap<Int, FlipFrame>()

    fun forgetWidget(widgetId: Int) {
        flipState.remove(widgetId)
    }

    internal fun render(
        context: Context,
        state: WidgetState,
        widgetId: Int,
        weatherRefresh: WeatherRefresh = WeatherRefresh.IDLE,
    ): RemoteViews {
        val layout = when {
            state.isLuxury -> R.layout.widget_clock_luxury
            state.isWide -> R.layout.widget_clock_wide
            else -> R.layout.widget_clock
        }
        val views = RemoteViews(context.packageName, layout)
        try {
            populate(context, views, state, widgetId, layout, weatherRefresh)
        } catch (t: Throwable) {
            // Never let one bad value (weather, settings, formatting) leave the
            // host with an unpopulated view tree: that is what makes HyperOS
            // report "unable to load widget".
            android.util.Log.e(TAG, "render failed, keeping default content", t)
            runCatching {
                views.setTextViewText(R.id.temp_text, context.getString(R.string.widget_placeholder_temp))
                views.setTextViewText(R.id.updated_text, "")
            }
        }
        return views
    }

    private fun populate(
        context: Context,
        views: RemoteViews,
        state: WidgetState,
        widgetId: Int,
        layout: Int,
        weatherRefresh: WeatherRefresh,
    ) {
        val s = state.settings
        val night = state.isNight

        // Background opacity: RemoteViews has no setAlpha, so swap drawable variants.
        // The variant is also where the theme's outer rim comes from: Platinum and
        // Carbon ship their own p25..p100 housing, all with the gold geometry.
        views.setImageViewResource(R.id.widget_bg, ThemeSkin.housing(s.theme, s.backgroundVariant, night))

        // Card face, seam and hinge. The four pivot ids exist in both layouts,
        // so a theme swap costs seven resource actions and no new view types.
        val card = ThemeSkin.card(s.theme)
        views.setInt(R.id.card_hours, "setBackgroundResource", card)
        views.setInt(R.id.card_minutes, "setBackgroundResource", card)
        val pivot = ThemeSkin.pivot(s.theme)
        views.setImageViewResource(R.id.pivot_h_left, pivot)
        views.setImageViewResource(R.id.pivot_h_right, pivot)
        views.setImageViewResource(R.id.pivot_m_left, pivot)
        views.setImageViewResource(R.id.pivot_m_right, pivot)

        // The seam under the card band exists only in the tall layout, so this
        // action must not be sent to Compact: RemoteViews throws on a missing id.
        if (state.isLuxury) {
            views.setInt(R.id.card_hairline, "setBackgroundResource", ThemeSkin.hairline(s.theme))
        }

        val digits = DateTimeUtils.timeDigits(state.calendar, s.use24Hour)
        // Which metal to draw and how much of it to show, per digit: the bucket
        // follows the slider past the colour ceiling, setAlpha follows it below
        // the floor. setAlpha is a @RemotableViewMethod on View, so the dim end
        // costs an action instead of a third asset set.
        //
        // Night spends the same alpha as extra dimming rather than forcing the
        // normal bucket: the bright/normal choice is the user's, and darkening
        // it is reversible without rewriting that choice.
        val bright = s.useBrightDigits
        val alpha = s.digitAlpha * if (night) WidgetState.NIGHT_DIGIT_ALPHA else 1f

        // Each digit is a ViewFlipper holding two copies of the ImageView. The
        // new metal goes into the copy nobody can see, and only then does the
        // flipper turn to it, so the child being left behind still holds the
        // digit that is going - that is the whole trick, and the reason there
        // are two children rather than one.
        //
        // Which copy is visible is tracked per digit, not as one parity for all
        // four, because a board only moves the wheels that changed. With a
        // shared parity every card folded and unfolded once a minute: the frame
        // captured mid-transition at 02:19 shows 02 going out and 02 coming back
        // on both hour cards, for a digit that never moved.
        //
        // With the transition off, nothing is ever switched: every digit is
        // repainted in the child already showing, so the default setting costs
        // what it cost before the flippers existed.
        val flipper = intArrayOf(R.id.digit_h_tens, R.id.digit_h_ones, R.id.digit_m_tens, R.id.digit_m_ones)
        val childA = intArrayOf(R.id.digit_h_tens_a, R.id.digit_h_ones_a, R.id.digit_m_tens_a, R.id.digit_m_ones_a)
        val childB = intArrayOf(R.id.digit_h_tens_b, R.id.digit_h_ones_b, R.id.digit_m_tens_b, R.id.digit_m_ones_b)
        val glyph = intArrayOf(digits.hourTens, digits.hourOnes, digits.minuteTens, digits.minuteOnes)
        val metal = IntArray(4) { ClockAssets.digit(s.theme, glyph[it], bright) }

        // Indices 0..3 are the child each flipper is showing, 4..7 the digit
        // painted there. Absent on the first paint, where the layout default
        // already shows the right digit and an animation would be a lie.
        val last = flipState[widgetId]?.takeIf { it.layout == layout }?.childrenAndDigits
        val next = IntArray(8)
        for (i in 0 until 4) {
            val shownChild = if (last == null) 0 else last[i]
            val turn = s.flipAnimation && last != null && last[4 + i] != glyph[i]
            if (turn) {
                views.setImageViewResource(if (shownChild == 0) childB[i] else childA[i], metal[i])
                views.setInt(flipper[i], "setDisplayedChild", 1 - shownChild)
                next[i] = 1 - shownChild
            } else {
                // Both copies, always. The host owns this view tree between
                // paints and this map dies with the process, so the copy the
                // flipper is showing is not something a fresh process can know.
                // Painting only the assumed copy left the digits frozen on the
                // home screen after every restart - the clock kept ticking, the
                // rest of the widget kept updating, and the wheels stood still
                // until the host re-inflated the layout.
                views.setImageViewResource(childA[i], metal[i])
                views.setImageViewResource(childB[i], metal[i])
                next[i] = shownChild
            }
            next[4 + i] = glyph[i]
            views.setFloat(flipper[i], "setAlpha", alpha)
            if (s.flipAnimation && last == null) {
                // With the transition on, the child index has to be true for the
                // next turn to point at the right copy. Park the flipper on the
                // copy this map will assume; both copies already carry the same
                // digit, so the single fold replays no change.
                views.setInt(flipper[i], "setDisplayedChild", 0)
            }
        }
        flipState[widgetId] = FlipFrame(layout, next)

        // Locale.getDefault() is not affected by createConfigurationContext, so read
        // the locale the resources were resolved with; otherwise a widget left in
        // Russian after a language change would still print "TUE, 16 APR".
        val locale = context.resources.configuration.locales[0]
        val date = DateTimeUtils.widgetDateLine(state.calendar, locale, state.minWidthDp, state.fontScale)
        val fullDate = DateTimeUtils.dateLine(state.calendar, locale)
        views.setTextViewText(R.id.date_text, date)
        views.setContentDescription(R.id.date_text, fullDate.takeIf { it != date })
        views.setViewVisibility(R.id.date_text, if (state.showDate) View.VISIBLE else View.GONE)

        // 12-hour mode has to say which half of the day it means. The flag was
        // computed in DateTimeUtils and read by nobody, so the widget printed
        // "1" for 13:00 and left the user to guess.
        val ampmLabel = DateTimeUtils.ampmLabel(digits.ampm, locale)
        views.setTextViewText(R.id.ampm_text, ampmLabel.orEmpty())
        views.setViewVisibility(
            R.id.ampm_text,
            if (ampmLabel == null) View.GONE else View.VISIBLE,
        )

        val city = state.weather?.cityName?.takeIf { it.isNotBlank() }
            ?: s.city?.shortName.orEmpty()
        views.setTextViewText(
            R.id.city_text,
            city.ifBlank { context.getString(R.string.widget_city_unknown) },
        )
        // Compact has room for two lines at the usual 4×2 size. Reserve more
        // height at larger system font sizes so the city yields before clipping.
        views.setViewVisibility(
            R.id.city_text,
            if (state.showCity && (state.isLuxury || state.isWide || state.compactCityFits || !state.showDate)) {
                View.VISIBLE
            } else {
                View.GONE
            },
        )

        // Sunrise and sunset - clock.md §38, the first of the V3 rows. Hidden
        // unless the user asks and unless the reading carries both times, and
        // Luxury-only for the same measured reason the city line is: the compact
        // body clips a third row. The arrows need no translation, so the row
        // reads the same in every language the widget speaks.
        val sunriseAt = state.weather?.sunriseAt
        val sunsetAt = state.weather?.sunsetAt
        val showSun = state.showSunTimes && state.isLuxury && sunriseAt != null && sunsetAt != null
        if (sunriseAt != null && sunsetAt != null) {
            views.setTextViewText(
                R.id.sun_text,
                context.getString(
                    R.string.sun_values,
                    DateTimeUtils.timeLine(sunriseAt, s.use24Hour, locale),
                    DateTimeUtils.timeLine(sunsetAt, s.use24Hour, locale),
                ),
            )
        }
        views.setViewVisibility(R.id.sun_text, if (showSun) View.VISIBLE else View.GONE)

        // Gold intensity and brightness reach the home screen here. Both sliders
        // multiply into one scale, applied to the gold texts; the digits
        // themselves are pre-rendered metal and are swapped as a set instead
        // (ClockAssets.digit), because RemoteViews has no tint that could keep a
        // gradient. The cream date and the grey secondary lines are not gold and
        // stay put, which is what keeps "a little gold, used as an accent" true
        // at every setting.
        //
        // [Settings.goldFactor] holds the ceiling and the floor and the reason
        // for them, because the preview has to scale its gold the same way.
        //
        // The city used to be a third target. Measured on the reference it is a
        // neutral grey (mean RGB 139,138,138; our text_muted is 138,130,120),
        // not gold, and the spec's own rule is that black should dominate and
        // nothing should be "всё ярко-жёлтым". It is a fixed grey now.
        // Night multiplies its own factor on top of the sliders, so the phase
        // change never writes back to the settings the user chose.
        val goldFactor = s.goldFactor * if (night) WidgetState.NIGHT_GOLD_FACTOR else 1f
        val skin = ThemeSkin.palette(s.theme)
        val accent = GoldPalette.scaleBrightness(skin.accent, goldFactor)
        views.setTextColor(R.id.temp_text, accent)
        views.setTextColor(R.id.ampm_text, accent)

        // The rest of the typography follows the theme too. On the silver rows of
        // the reference the date, values and description are neutral white and
        // the secondary lines a cool grey; leaving the warm cream of the gold
        // themes in place made the platinum clock look like a gold widget with
        // borrowed digits. The ids below all exist in both layouts; the hourly
        // ids are luxury-only and are coloured in renderHourly instead.
        intArrayOf(R.id.date_text, R.id.high_text, R.id.low_text, R.id.desc_text)
            .forEach { views.setTextColor(it, skin.textPrimary) }
        intArrayOf(R.id.city_text, R.id.sun_text, R.id.battery_text, R.id.alarm_text, R.id.updated_text)
            .forEach { views.setTextColor(it, skin.textMuted) }
        views.setInt(R.id.highlow_divider, "setBackgroundColor", skin.divider)

        // Night dims the secondary rows as groups rather than text by text: one
        // action per row, and the icons inside those rows follow the same
        // light. The values are always set, so leaving Night restores the
        // daytime look on the same paint that unfreezes it.
        val secondaryAlpha = if (night) WidgetState.NIGHT_TEXT_ALPHA else 1f
        views.setFloat(R.id.date_group, "setAlpha", secondaryAlpha)
        views.setFloat(R.id.weather_icon, "setAlpha", 1f)
        views.setFloat(R.id.high_text, "setAlpha", secondaryAlpha)
        views.setFloat(R.id.low_text, "setAlpha", secondaryAlpha)
        views.setFloat(R.id.desc_text, "setAlpha", secondaryAlpha)
        if (state.isLuxury) views.setFloat(R.id.hourly_row, "setAlpha", 1f)
        views.setFloat(R.id.updated_text, "setAlpha", secondaryAlpha)

        renderWeather(context, views, state)
        if (state.isLuxury) renderForecast(context, views, state)
        renderDevice(context, views, state)
        val stamp = when (weatherRefresh) {
            WeatherRefresh.IDLE -> updatedLabel(context, state.weather)
            WeatherRefresh.REFRESHING -> context.getString(R.string.widget_refreshing)
            WeatherRefresh.FAILED -> state.weather?.let {
                context.getString(R.string.widget_refresh_failed_with_data, readingTime(context, it))
            } ?: context.getString(R.string.widget_refresh_failed)
        }
        views.setTextViewText(R.id.updated_text, stamp)
        views.setContentDescription(
            R.id.updated_text,
            if (weatherRefresh == WeatherRefresh.REFRESHING) stamp
            else context.getString(R.string.widget_refresh_with_status, stamp),
        )
        views.setViewVisibility(R.id.updated_text, View.VISIBLE)

        attachClicks(context, views, state.isLuxury)
    }

    /**
     * Temperature text with the unit the user chose.
     *
     * Unit is a separate setting from language: switching to Russian must not
     * change °C to °F, so the value carries its own degree mark.
     */
    private fun temperature(context: Context, s: Settings, celsius: Double): String {
        val v = s.temperature(celsius)
        return if (s.useFahrenheit) {
            context.getString(R.string.temp_value_f, v)
        } else {
            context.getString(R.string.temp_value, v)
        }
    }

    private fun renderWeather(context: Context, views: RemoteViews, state: WidgetState) {
        val s = state.settings
        val w = state.weather
        if (w == null) {
            views.setImageViewResource(R.id.weather_icon, R.drawable.ic_weather_no_data)
            views.setContentDescription(R.id.weather_icon, context.getString(R.string.widget_weather_no_data))
            views.setTextViewText(R.id.temp_text, context.getString(R.string.widget_placeholder_temp))
            views.setTextViewText(R.id.high_text, context.getString(R.string.widget_placeholder_high))
            views.setTextViewText(R.id.low_text, context.getString(R.string.widget_placeholder_low))
            applyHighLowVisibility(views, state.showHighLow, high = true, low = true)
            views.setTextViewText(R.id.desc_text, "")
            views.setViewVisibility(R.id.desc_text, View.GONE)
            return
        }

        val style = WeatherCodeMapper.style(w.weatherCode, w.isDay)
        val description = context.getString(style.descriptionRes)
        views.setImageViewResource(
            R.id.weather_icon,
            style.artwork.drawable(animate = ValueAnimator.areAnimatorsEnabled()),
        )
        views.setContentDescription(R.id.weather_icon, description)
        views.setTextViewText(R.id.temp_text, temperature(context, s, w.temperatureC))

        val high = w.highC?.let { context.getString(R.string.high_value, temperature(context, s, it)) }
        val low = w.lowC?.let { context.getString(R.string.low_value, temperature(context, s, it)) }
        views.setTextViewText(R.id.high_text, high.orEmpty())
        views.setTextViewText(R.id.low_text, low.orEmpty())
        applyHighLowVisibility(views, state.showHighLow, high != null, low != null)

        views.setTextViewText(R.id.desc_text, description)
        views.setViewVisibility(R.id.desc_text, if (state.showDescription) View.VISIBLE else View.GONE)
    }

    /**
     * Daily and hourly forecasts share the tall layout's five RemoteViews slots.
     */
    private fun renderForecast(context: Context, views: RemoteViews, state: WidgetState) {
        val days = state.widgetDays()
        val hours = if (state.showHourly) state.hourlyPoints else emptyList()
        val count = days.size + hours.size
        views.setViewVisibility(R.id.hourly_row, if (count > 0) View.VISIBLE else View.GONE)
        if (count == 0) return

        val s = state.settings
        val skin = ThemeSkin.palette(s.theme)
        val locale = context.resources.configuration.locales[0]
        val reading = state.weather ?: return
        val today = reading.forecastDate(state.calendar.timeInMillis)
        val weekday = DateTimeFormatter.ofPattern("EEE", locale)
        val fullDate = DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)
        val slot = intArrayOf(R.id.hour_slot_0, R.id.hour_slot_1, R.id.hour_slot_2, R.id.hour_slot_3, R.id.hour_slot_4)
        val time = intArrayOf(R.id.hour_time_0, R.id.hour_time_1, R.id.hour_time_2, R.id.hour_time_3, R.id.hour_time_4)
        val icon = intArrayOf(R.id.hour_icon_0, R.id.hour_icon_1, R.id.hour_icon_2, R.id.hour_icon_3, R.id.hour_icon_4)
        val temp = intArrayOf(R.id.hour_temp_0, R.id.hour_temp_1, R.id.hour_temp_2, R.id.hour_temp_3, R.id.hour_temp_4)

        for (i in 0 until WidgetState.HOURLY_SLOTS) {
            views.setViewVisibility(slot[i], if (i < count) View.VISIBLE else View.GONE)
            if (i >= count) continue

            val day = days.getOrNull(i)
            if (day != null) {
                val date = reading.forecastDate(day.dateMillis)
                val style = WeatherCodeMapper.style(day.weatherCode, isDay = true)
                val high = temperature(context, s, day.maxC)
                val low = temperature(context, s, day.minC)
                views.setTextViewText(
                    time[i],
                    if (date == today) context.getString(R.string.widget_forecast_today)
                    else weekday.format(date),
                )
                views.setImageViewResource(icon[i], style.artwork.drawable())
                views.setTextViewText(temp[i], context.getString(R.string.widget_forecast_range, high, low))
                views.setTextViewTextSize(temp[i], TypedValue.COMPLEX_UNIT_SP, 9f)
                views.setContentDescription(
                    slot[i],
                    context.getString(
                        R.string.widget_forecast_day_description,
                        fullDate.format(date),
                        context.getString(style.descriptionRes),
                        high,
                        low,
                    ),
                )
                val route = Uri.Builder().scheme(FORECAST_SCHEME).authority(FORECAST_HOST)
                    .appendPath(date.toEpochDay().toString()).build()
                views.setOnClickPendingIntent(slot[i], activityIntent(context, ACTION_OPEN_DETAILS, route))
            } else {
                val hour = hours[i]
                views.setTextViewText(time[i], DateTimeUtils.hourLabel(hour.at, s.use24Hour, locale))
                views.setImageViewResource(icon[i], WeatherCodeMapper.style(hour.weatherCode, hour.isDay).artwork.drawable())
                views.setTextViewText(temp[i], temperature(context, s, hour.temperatureC))
                views.setTextViewTextSize(temp[i], TypedValue.COMPLEX_UNIT_SP, 11f)
                views.setContentDescription(slot[i], null)
                val route = Uri.Builder().scheme(FORECAST_SCHEME).authority(FORECAST_HOST)
                    .appendPath(FORECAST_HOUR_PATH).appendPath(hour.at.toString()).build()
                views.setOnClickPendingIntent(slot[i], activityIntent(context, ACTION_OPEN_DETAILS, route))
            }
            views.setTextColor(time[i], skin.textMuted)
            views.setTextColor(temp[i], skin.textPrimary)
            val labelAlpha = if (state.isNight) WidgetState.NIGHT_TEXT_ALPHA else 1f
            views.setFloat(time[i], "setAlpha", labelAlpha)
            views.setFloat(temp[i], "setAlpha", labelAlpha)
        }
    }

    /**
     * Charge and next alarm - clock.md §38, the two device readings.
     *
     * Each chip answers to its own switch, so the row carries whichever of them
     * are on and knowable and collapses entirely when neither is. Setting a
     * group to GONE takes it out of the weight split, which is what lets one
     * chip sit alone with no gap where its missing neighbour would have been.
     */
    private fun renderDevice(context: Context, views: RemoteViews, state: WidgetState) {
        val showBattery = state.showBattery
        val showAlarm = state.showAlarm
        views.setViewVisibility(
            R.id.device_row,
            if (state.showDeviceRow) View.VISIBLE else View.GONE,
        )
        views.setViewVisibility(R.id.battery_group, if (showBattery) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.alarm_group, if (showAlarm) View.VISIBLE else View.GONE)

        val device = state.device ?: return
        val s = state.settings
        val locale = context.resources.configuration.locales[0]

        if (showBattery) {
            views.setContentDescription(R.id.battery_icon, context.getString(R.string.cd_battery))
            views.setTextViewText(
                R.id.battery_text,
                context.getString(R.string.widget_battery_percent, device.batteryLevel),
            )
            views.setImageViewResource(
                R.id.battery_icon,
                if (device.charging) R.drawable.ic_battery_charging else R.drawable.ic_battery,
            )
        }
        val nextAlarmAt = device.nextAlarmAt
        if (showAlarm && nextAlarmAt != null) {
            views.setContentDescription(R.id.alarm_icon, context.getString(R.string.cd_alarm))
            views.setTextViewText(
                R.id.alarm_text,
                DateTimeUtils.timeLine(nextAlarmAt, s.use24Hour, locale),
            )
        }
    }

    /**
     * Show the stacked extremes, and the hairline only when there is something
     * for it to separate. A half-empty block - one value and a floating line -
     * reads as a rendering fault, so the divider follows the pair, not the
     * setting.
     */
    private fun applyHighLowVisibility(
        views: RemoteViews,
        enabled: Boolean,
        high: Boolean,
        low: Boolean,
    ) {
        views.setViewVisibility(R.id.high_text, if (enabled && high) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.low_text, if (enabled && low) View.VISIBLE else View.GONE)
        views.setViewVisibility(
            R.id.highlow_divider,
            if (enabled && (high || low)) View.VISIBLE else View.GONE,
        )
    }

    private fun attachClicks(context: Context, views: RemoteViews, hasHourlyRow: Boolean) {
        // Clock and date now open the app's own alarm and calendar screens
        // (widget-styled), not the system clock/calendar. Each is an activity
        // PendingIntent; MainActivity routes on the action.
        val alarm = activityIntent(context, ACTION_OPEN_ALARM)
        views.setOnClickPendingIntent(R.id.card_hours, alarm)
        views.setOnClickPendingIntent(R.id.card_minutes, alarm)
        views.setOnClickPendingIntent(R.id.alarm_group, alarm)

        views.setOnClickPendingIntent(R.id.date_group, activityIntent(context, ACTION_OPEN_CALENDAR))
        // The date column handles its own tap. The rest of the strip, including
        // the high/low values and caption, opens the weather details.
        val details = activityIntent(context, ACTION_OPEN_DETAILS)
        views.setOnClickPendingIntent(R.id.weather_strip, details)
        views.setOnClickPendingIntent(R.id.weather_icon, details)
        views.setOnClickPendingIntent(R.id.temp_text, details)
        if (hasHourlyRow) views.setOnClickPendingIntent(R.id.hourly_row, details)
        views.setOnClickPendingIntent(
            R.id.updated_text,
            broadcast(context, ACTION_REFRESH, TimeTickReceiver::class.java),
        )
    }

    /**
     * The refresh PendingIntent must name [TimeTickReceiver] itself.
     *
     * It used to go to a shared click receiver whose `when` had no refresh
     * branch, so the tap was delivered and thrown away and clock.md:187
     * «после ручного обновления» never happened. Declaring the action in the
     * manifest filter of TimeTickReceiver does not help either: an explicit
     * intent bypasses filters, so the target class is what matters.
     */
    private fun broadcast(
        context: Context,
        action: String,
        target: Class<out BroadcastReceiver>,
    ): PendingIntent {
        val intent = Intent(context, target).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun activityIntent(context: Context, action: String, route: Uri? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(action).setData(route)
        return PendingIntent.getActivity(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The footer doubles as the manual refresh control, even before the first reading. */
    private fun updatedLabel(context: Context, weather: Weather?): String {
        if (weather == null) return context.getString(R.string.widget_weather_no_data)
        val label = if (weather.isStale) R.string.widget_stale_at else R.string.widget_updated_at
        return context.getString(label, readingTime(context, weather))
    }

    private fun readingTime(context: Context, weather: Weather): String {
        val time = DateFormat.getTimeFormat(context).format(weather.fetchedAt)
        if (DateUtils.isToday(weather.fetchedAt)) return time
        val date = DateFormat.getDateFormat(context).format(weather.fetchedAt)
        return context.getString(R.string.widget_reading_date_time, date, time)
    }

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))

    private const val TAG = "WidgetRenderer"
}
