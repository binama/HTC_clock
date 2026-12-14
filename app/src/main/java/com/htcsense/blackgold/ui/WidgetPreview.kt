package com.htcsense.blackgold.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.dimensionResource
import androidx.core.content.ContextCompat
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.City
import com.htcsense.blackgold.data.Settings
import com.htcsense.blackgold.data.Weather
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.design.ClockAssets
import com.htcsense.blackgold.data.DeviceInfo
import com.htcsense.blackgold.design.GoldPalette
import com.htcsense.blackgold.design.ThemePalette
import com.htcsense.blackgold.design.ThemeSkin
import com.htcsense.blackgold.util.DateTimeUtils
import java.time.format.DateTimeFormatter
import com.htcsense.blackgold.weather.WeatherCodeMapper
import com.htcsense.blackgold.weather.WeatherArtwork
import com.htcsense.blackgold.widget.ModeResolver
import com.htcsense.blackgold.widget.WidgetState
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Compose replica of the home screen widget.
 *
 * It deliberately reuses the same digit WebP assets, the same palette and the
 * same weather mapping as [com.htcsense.blackgold.widget.WidgetRenderer], so the
 * preview cannot drift away from what actually lands on the home screen.
 */
@Composable
fun WidgetPreview(
    settings: Settings,
    weather: Weather?,
    calendar: Calendar,
    modifier: Modifier = Modifier,
    device: DeviceInfo? = null,
    cityOverride: String? = null,
) {
    val digits = DateTimeUtils.timeDigits(calendar, settings.use24Hour)
    // The same Settings.goldFactor WidgetRenderer applies, so a preview cannot
    // disagree with what lands on the home screen about what "brighter" means.
    // Night multiplies its own factor on top; WidgetRenderer does the identical
    // arithmetic and the compose tree below applies the same row alphas.
    val night = settings.dayNight.isNight(
        calendar.timeInMillis,
        weather?.sunriseAt,
        weather?.sunsetAt,
    )
    val goldFactor = settings.goldFactor * if (night) WidgetState.NIGHT_GOLD_FACTOR else 1f
    // The theme's own accent, before the gold/brightness scale. Platinum and
    // Carbon take the same scale as gold, so the sliders stay meaningful.
    val skin = ThemeSkin.palette(settings.theme)
    val gold = Color(GoldPalette.scaleBrightness(skin.accent, goldFactor))
    val digitAlpha = settings.digitAlpha * if (night) WidgetState.NIGHT_DIGIT_ALPHA else 1f
    val textAlpha = if (night) WidgetState.NIGHT_TEXT_ALPHA else 1f
    val ampm = DateTimeUtils.ampmLabel(digits.ampm)

    BoxWithConstraints(
        modifier = modifier
            .widgetSurface(ThemeSkin.housing(settings.theme, settings.backgroundVariant, night))
            .padding(8.dp),
    ) {
        val widthDp = (maxWidth + 16.dp).value.roundToInt()
        val heightDp = (maxHeight + 16.dp).value.roundToInt()
        val state = WidgetState(
            settings = settings,
            weather = weather,
            calendar = calendar,
            minWidthDp = widthDp,
            minHeightDp = heightDp,
            fontScale = LocalDensity.current.fontScale,
            isLuxury = heightDp >= ModeResolver.LUXURY_ENTER_DP,
            device = device,
        )
        val locale = LocalContext.current.resources.configuration.locales[0]
        val date = DateTimeUtils.widgetDateLine(calendar, locale, state.minWidthDp, state.fontScale)
        val numberDimension = dimensionResource(R.dimen.widget_large_number)
        val largeNumberSize = with(LocalDensity.current) { numberDimension.toSp() }
        val weekdayInset = dimensionResource(R.dimen.widget_weekday_start_inset)
        val captionHeight = dimensionResource(R.dimen.widget_caption_height)
        val captionBottomInset = dimensionResource(R.dimen.widget_caption_bottom_inset)
        val captionDimension = dimensionResource(R.dimen.widget_caption_text)
        val captionSize = with(LocalDensity.current) { captionDimension.toSp() }

        Column(modifier = Modifier.fillMaxSize()) {
            // ---------- flip cards ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlipCard(
                    digits.hourTens, digits.hourOnes, settings.theme,
                    settings.useBrightDigits, digitAlpha, skin,
                    Modifier.weight(1f), ampm, gold,
                )
                FlipCard(
                    digits.minuteTens, digits.minuteOnes, settings.theme,
                    settings.useBrightDigits, digitAlpha, skin,
                    Modifier.weight(1f),
                )
            }

            // ---------- next hours ----------
            // Same cut and same all-or-nothing rule as WidgetState.hourlyPoints.
            val hours = state.hourlyPoints
            val showHours = state.showHourly
            val days = state.widgetDays()

            // ---------- weather strip ----------
            val tallBandHeight = dimensionResource(R.dimen.widget_tall_weather_band)
            val bandHeight = if (state.isLuxury) tallBandHeight else {
                val fraction = if (state.isWide) 0.39f else 0.35f
                ((heightDp - 30) * fraction).coerceIn(24f, tallBandHeight.value).dp
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(bandHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .padding(start = 3.dp, end = 3.dp, bottom = captionBottomInset).alpha(textAlpha),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val city = (cityOverride ?: weather?.cityName?.takeIf { it.isNotBlank() }
                        ?: settings.city?.shortName.orEmpty())
                        .ifBlank { stringResource(R.string.widget_city_unknown) }
                    if (state.showExpandedDate) {
                        val parts = DateTimeUtils.widgetDateParts(calendar, locale)
                        val primary = Color(skin.textPrimary)
                        BasicText(
                            text = parts.weekday,
                            style = Ds.value.copy(color = primary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth().height(17.dp).padding(start = weekdayInset),
                            maxLines = 1,
                        )
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            BasicText(
                                text = parts.day,
                                style = Ds.value.copy(color = gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = largeNumberSize),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                            )
                        }
                        BasicText(
                            text = parts.month,
                            style = Ds.value.copy(color = primary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = captionSize),
                            modifier = Modifier.fillMaxWidth().height(captionHeight),
                            maxLines = 1,
                        )
                        if (settings.showCity) {
                            BasicText(
                                text = city,
                                style = Ds.secondary.copy(color = Color(skin.textMuted), textAlign = TextAlign.Center),
                                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = captionSize),
                                modifier = Modifier.fillMaxWidth().height(captionHeight),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (state.showDate) {
                        TextGold(
                            text = date,
                            size = 13.sp,
                            color = Color(skin.textPrimary),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (!state.showExpandedDate && state.showCity) {
                        Spacer(Modifier.height(2.dp))
                        TextGold(
                            text = city,
                            size = 9.5.sp,
                            color = Color(skin.textMuted),
                            letterSpacing = 1.2.sp,
                        )
                    }
                    val sunrise = weather?.sunriseAt
                    val sunset = weather?.sunsetAt
                    if (state.showSunTimes && sunrise != null && sunset != null) {
                        Spacer(Modifier.height(2.dp))
                        TextGold(
                            text = stringResource(
                                R.string.sun_values,
                                DateTimeUtils.timeLine(sunrise, settings.use24Hour),
                                DateTimeUtils.timeLine(sunset, settings.use24Hour),
                            ),
                            size = 8.sp,
                            color = Color(skin.textMuted),
                            letterSpacing = 1.2.sp,
                        )
                    }
                    // ---------- charge and next alarm ----------
                    val batteryLevel = device?.batteryLevel ?: -1
                    val nextAlarmAt = device?.nextAlarmAt
                    val showBattery = state.showBattery
                    val showAlarm = state.showAlarm
                    if (showBattery || showAlarm) {
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (showBattery) {
                                Image(
                                    painter = painterResource(
                                        if (device?.charging == true) R.drawable.ic_battery_charging
                                        else R.drawable.ic_battery,
                                    ),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(9.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                TextGold(
                                    text = stringResource(R.string.widget_battery_percent, batteryLevel),
                                    size = 8.sp,
                                    color = Color(skin.textMuted),
                                    letterSpacing = 1.2.sp,
                                )
                            }
                            if (showAlarm && nextAlarmAt != null) {
                                if (showBattery) Spacer(Modifier.width(8.dp))
                                Image(
                                    painter = painterResource(R.drawable.ic_alarm),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(9.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                TextGold(
                                    text = DateTimeUtils.timeLine(nextAlarmAt, settings.use24Hour),
                                    size = 8.sp,
                                    color = Color(skin.textMuted),
                                    letterSpacing = 1.2.sp,
                                )
                            }
                        }
                    }
                }

                val weatherStyle = weather?.let { WeatherCodeMapper.style(it.weatherCode, it.isDay) }
                val fullSun = weatherStyle?.artwork == WeatherArtwork.CLEAR_DAY
                val sideInset = if (fullSun) 0.dp else 2.dp
                val verticalInset = if (!fullSun && state.isLuxury) 6.dp else sideInset
                val weatherIcon = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = sideInset, vertical = verticalInset)
                if (weatherStyle == null) {
                    Image(
                        painter = painterResource(R.drawable.ic_weather_no_data),
                        contentDescription = stringResource(R.string.widget_weather_no_data),
                        modifier = weatherIcon,
                    )
                } else {
                    WeatherArt(
                        artwork = weatherStyle.artwork,
                        animate = true,
                        modifier = weatherIcon,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .padding(start = 3.dp, end = 3.dp, top = 2.dp, bottom = captionBottomInset),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (weather != null && weatherStyle != null) {
                        val unit = if (settings.useFahrenheit) "°F" else "°"
                        val high = weather.highC?.let {
                            stringResource(R.string.high_value, "${settings.temperature(it)}$unit")
                        }
                        val low = weather.lowC?.let {
                            stringResource(R.string.low_value, "${settings.temperature(it)}$unit")
                        }
                        val showHighLow = state.showHighLow &&
                            (!high.isNullOrEmpty() || !low.isNullOrEmpty())

                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            BasicText(
                                text = stringResource(
                                    if (settings.useFahrenheit) R.string.temp_value_f else R.string.temp_value,
                                    settings.temperature(weather.temperatureC),
                                ),
                                style = Ds.value.copy(color = gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = largeNumberSize),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                            )
                        }
                        if (showHighLow) {
                            Row(
                                modifier = Modifier.height(14.dp).alpha(textAlpha),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOfNotNull(high, low).forEach {
                                    TextGold(it, 9.sp, Color(skin.textPrimary))
                                }
                            }
                        }

                        if (state.showDescription) {
                            BasicText(
                                text = stringResource(weatherStyle.descriptionRes),
                                style = Ds.value.copy(
                                    color = Color(skin.textPrimary),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                ),
                                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = captionSize),
                                modifier = Modifier.fillMaxWidth().height(captionHeight).alpha(textAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        TextGold("—", 18.sp, Color(skin.textMuted))
                    }
                }
            }

            if (weather != null && days.isNotEmpty()) {
                val today = weather.forecastDate(calendar.timeInMillis)
                val weekday = DateTimeFormatter.ofPattern("EEE")
                val unit = if (settings.useFahrenheit) R.string.temp_value_f else R.string.temp_value
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    days.forEach { day ->
                        val date = weather.forecastDate(day.dateMillis)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TextGold(
                                if (date == today) stringResource(R.string.widget_forecast_today) else weekday.format(date),
                                7.sp,
                                Color(skin.textMuted),
                            )
                            Image(
                                painter = painterResource(
                                    WeatherCodeMapper.style(day.weatherCode, isDay = true).artwork.drawable(),
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                            TextGold(
                                stringResource(
                                    R.string.widget_forecast_range,
                                    stringResource(unit, settings.temperature(day.maxC)),
                                    stringResource(unit, settings.temperature(day.minC)),
                                ),
                                7.sp,
                                Color(skin.textPrimary),
                            )
                        }
                    }
                }
            } else if (showHours && weather != null) {
                val zone = TimeZone.getTimeZone(weather.forecastZone)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                ) {
                    hours.forEach { point ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TextGold(
                                DateTimeUtils.hourLabel(point.at, settings.use24Hour, zone = zone),
                                6.sp,
                                Color(skin.textMuted),
                            )
                            Image(
                                painter = painterResource(
                                    WeatherCodeMapper.style(point.weatherCode, point.isDay).artwork.drawable(),
                                ),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(24.dp),
                            )
                            TextGold(
                                stringResource(
                                    if (settings.useFahrenheit) R.string.temp_value_f else R.string.temp_value,
                                    settings.temperature(point.temperatureC),
                                ),
                                7.sp,
                                Color(skin.textPrimary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlipCard(
    tens: Int,
    ones: Int,
    theme: WidgetTheme,
    bright: Boolean,
    digitAlpha: Float,
    skin: ThemePalette,
    modifier: Modifier = Modifier,
    ampm: String? = null,
    ampmColor: Color = Color(skin.accent),
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .widgetSurface(ThemeSkin.card(theme))
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Digit(tens, theme, bright, digitAlpha, Modifier.weight(1f))
            Digit(ones, theme, bright, digitAlpha, Modifier.weight(1f))
        }

        // Mechanical hinge barrels on both edges, centred on the seam.
        Pivot(theme, Modifier.align(Alignment.CenterStart).padding(start = 2.dp))
        Pivot(theme, Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))

        // The seam runs the full width of the card, as in the reference mockup,
        // and is drawn over the digits.
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            // 2dp dark gap + 1dp warm edge, the physical hinge line.
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color(skin.cardSeam)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(skin.cardSeamHighlight)))
            Spacer(Modifier.weight(1f))
        }

        // 12-hour marker, an overlay child of the hour card exactly like
        // @+id/ampm_text in widget_clock_luxury.xml: no weight, no margin on the
        // digits, and the digits' 63% height leaves this corner free.
        if (ampm != null) {
            TextGold(
                text = ampm,
                size = 11.sp,
                color = ampmColor,
                letterSpacing = 1.2.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp),
            )
        }
    }
}

@Composable
private fun Digit(
    value: Int,
    theme: WidgetTheme,
    bright: Boolean,
    digitAlpha: Float,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(ClockAssets.digit(theme, value, bright)),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        // Matches RemoteViews.setFloat(id, "setAlpha", ...): the same bucket and
        // the same view alpha on both sides of the preview boundary.
        alpha = digitAlpha,
        modifier = modifier
            .fillMaxHeight()
            .aspectRatio(0.72f),
    )
}

@Composable
private fun Pivot(theme: WidgetTheme, modifier: Modifier = Modifier) {
    Box(modifier.size(width = 5.dp, height = 30.dp).widgetSurface(ThemeSkin.pivot(theme)))
}

/** Layer-list and tiled Android drawables, shared with the launcher widget. */
@Composable
private fun Modifier.widgetSurface(@androidx.annotation.DrawableRes resource: Int): Modifier {
    val context = LocalContext.current
    val drawable = remember(context, resource) { ContextCompat.getDrawable(context, resource)?.mutate() }
    return drawWithCache {
        drawable?.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        onDrawBehind {
            drawIntoCanvas { drawable?.draw(it.nativeCanvas) }
        }
    }
}

@Composable
private fun TextGold(
    text: String,
    size: androidx.compose.ui.unit.TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 0.sp,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Text(
        text = text,
        color = color,
        fontSize = size,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Preview(showBackground = true, widthDp = 320, heightDp = 160, backgroundColor = 0xFF000000)
@Composable
private fun WidgetPreviewSample() {
    WidgetPreview(
        settings = Settings(
            theme = WidgetTheme.LUXURY,
            city = City("BISHKEK", country = "Kyrgyzstan", latitude = 42.8746, longitude = 74.5698),
        ),
        weather = Weather(24.0, 2, true, 29.0, 17.0, "BISHKEK", System.currentTimeMillis()),
        calendar = Calendar.getInstance(),
        modifier = Modifier.fillMaxWidth().height(160.dp),
    )
}
