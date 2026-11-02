package com.htcsense.blackgold.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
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
import com.htcsense.blackgold.weather.WeatherCodeMapper
import com.htcsense.blackgold.widget.WidgetState
import java.util.Calendar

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
            .clip(RoundedCornerShape(20.dp))
            .background(
                // The same three-stop bowl widget_bg_p100 fills with, at the
                // alpha the background slider asks for. It used to be
                // AMOLED_BLACK -> BG_LEVEL_2, a two-stop ramp to 22.9 that no
                // shipped drawable contained.
                Brush.verticalGradient(
                    listOf(skin.housingTop, skin.housingMid, skin.housingBottom)
                        .map { Color(it).copy(alpha = settings.backgroundAlphaPct / 100f) }
                )
            )
            .border(1.dp, Color(skin.frame), RoundedCornerShape(20.dp))
            .padding(8.dp),
    ) {
        val isShort = maxHeight < 120.dp
        val isNarrow = maxWidth < 220.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // ---------- flip cards ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            // Same cut and same all-or-nothing rule as WidgetState.hourlyPoints,
            // computed here because the caption has to know whether the row is
            // taking its space.
            val hours = weather?.hourly
                ?.filter { it.at > calendar.timeInMillis }
                ?.take(WidgetState.HOURLY_SLOTS)
                .orEmpty()
            val showHours = settings.showHourlyForecast && !isShort && !isNarrow &&
                hours.size == WidgetState.HOURLY_SLOTS

            // ---------- weather strip ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).alpha(textAlpha)) {
                    if (settings.showDate) {
                        TextGold(
                            text = DateTimeUtils.dateLine(calendar),
                            size = 10.5.sp,
                            color = Color(skin.textPrimary),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val city = weather?.cityName?.takeIf { it.isNotBlank() }
                        ?: settings.city?.shortName.orEmpty()
                    if (settings.showCity && !isShort && city.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        TextGold(
                            text = city,
                            size = 8.sp,
                            color = Color(skin.textMuted),
                            letterSpacing = 1.2.sp,
                        )
                    }
                    val sunrise = weather?.sunriseAt
                    val sunset = weather?.sunsetAt
                    if (settings.showSunTimes && !isShort && sunrise != null && sunset != null) {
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
                    // Same checks as WidgetState.showBattery / showAlarm, including
                    // the line budget: the column holds four lines, or three while
                    // the forecast row takes its height from the same body.
                    val previewCity = weather?.cityName?.takeIf { it.isNotBlank() }
                        ?: settings.city?.shortName.orEmpty()
                    val leftLinesUsed = (if (settings.showDate) 1 else 0) +
                        (if (settings.showCity && !isShort && previewCity.isNotBlank()) 1 else 0) +
                        (if (settings.showSunTimes && !isShort && sunrise != null && sunset != null) 1 else 0)
                    val deviceRoom = leftLinesUsed < if (showHours) 3 else 4
                    val batteryLevel = device?.batteryLevel ?: -1
                    val nextAlarmAt = device?.nextAlarmAt
                    val showBattery = settings.showBattery && !isShort && deviceRoom &&
                        batteryLevel >= 0
                    val showAlarm = settings.showNextAlarm && !isShort && deviceRoom &&
                        nextAlarmAt != null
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

                val iconRes = weather?.let { WeatherCodeMapper.style(it.weatherCode, it.isDay).iconRes }
                    ?: R.drawable.ic_partly
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(40.dp)
                        .padding(horizontal = 6.dp)
                        .alpha(textAlpha),
                )

                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        val unit = if (settings.useFahrenheit) "°F" else "°"
                        val high = weather.highC?.let {
                            stringResource(R.string.high_value, "${settings.temperature(it)}$unit")
                        }
                        val low = weather.lowC?.let {
                            stringResource(R.string.low_value, "${settings.temperature(it)}$unit")
                        }
                        val showHighLow = settings.showHighLow && !isShort && !isNarrow &&
                            (!high.isNullOrEmpty() || !low.isNullOrEmpty())

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextGold(
                                text = stringResource(
                                    if (settings.useFahrenheit) R.string.temp_value_f else R.string.temp_value,
                                    settings.temperature(weather.temperatureC),
                                ),
                                size = 26.sp,
                                color = gold,
                                fontWeight = FontWeight.Bold,
                            )

                            // Same block as widget_clock.xml: temperature, hairline,
                            // then the two extremes stacked. Joining them into one line
                            // clipped "В: 29°   Н: 17°" as soon as both were two-digit.
                            if (showHighLow) {
                                Box(
                                    Modifier
                                        .padding(start = 5.dp, end = 6.dp)
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(Color(skin.divider)),
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    high?.let {
                                        TextGold(
                                            it, 7.5.sp, Color(skin.textPrimary),
                                            modifier = Modifier.alpha(textAlpha),
                                        )
                                    }
                                    low?.let {
                                        TextGold(
                                            it, 7.5.sp, Color(skin.textPrimary),
                                            modifier = Modifier.alpha(textAlpha),
                                        )
                                    }
                                }
                            }
                        }

                        if (settings.showWeatherDesc && !isShort && !showHours) {
                            TextGold(
                                stringResource(WeatherCodeMapper.style(weather.weatherCode, weather.isDay).descriptionRes),
                                8.sp,
                                Color(skin.textPrimary),
                                modifier = Modifier.alpha(textAlpha),
                            )
                        }
                    } else {
                        TextGold("—", 18.sp, Color(skin.textMuted))
                    }
                }
            }

            // ---------- next hours ----------
            if (showHours) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .alpha(textAlpha),
                ) {
                    hours.forEach { point ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TextGold(
                                DateTimeUtils.hourLabel(point.at, settings.use24Hour),
                                6.sp,
                                Color(skin.textMuted),
                            )
                            Image(
                                painter = painterResource(
                                    WeatherCodeMapper.style(point.weatherCode, point.isDay).iconRes,
                                ),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(14.dp),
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
            .background(
                // Matte panel, colour measured from the reference mockup.
                Brush.verticalGradient(
                    listOf(Color(skin.cardTop), Color(skin.cardMid), Color(skin.cardBottom))
                )
            )
            .border(1.dp, Color(skin.cardEdge), RoundedCornerShape(10.dp))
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
        Pivot(skin, Modifier.align(Alignment.CenterStart).padding(start = 2.dp))
        Pivot(skin, Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))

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
private fun Pivot(skin: ThemePalette, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(5.dp)
            .height(18.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(skin.pivotBody))
            .border(1.dp, Color(skin.pivotBorder), RoundedCornerShape(3.dp)),
    )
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