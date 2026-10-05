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
import com.htcsense.blackgold.design.GoldPalette
import com.htcsense.blackgold.util.DateTimeUtils
import com.htcsense.blackgold.weather.WeatherCodeMapper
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
) {
    val digits = DateTimeUtils.timeDigits(calendar, settings.use24Hour)
    val gold = Color(GoldPalette.scaleBrightness(GoldPalette.GOLD, settings.goldIntensity * settings.brightness))

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(GoldPalette.AMOLED_BLACK).copy(alpha = settings.backgroundAlphaPct / 100f),
                        Color(GoldPalette.BG_LEVEL_2).copy(alpha = settings.backgroundAlphaPct / 100f),
                    )
                )
            )
            .border(1.dp, Color(GoldPalette.GOLD_BORDER), RoundedCornerShape(20.dp))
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
                FlipCard(digits.hourTens, digits.hourOnes, settings.theme, Modifier.weight(1f))
                FlipCard(digits.minuteTens, digits.minuteOnes, settings.theme, Modifier.weight(1f))
            }

            // ---------- weather strip ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (settings.showDate) {
                        TextGold(
                            text = DateTimeUtils.dateLine(calendar),
                            size = 12.sp,
                            color = Color(GoldPalette.TEXT_PRIMARY),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val city = weather?.cityName?.takeIf { it.isNotBlank() }
                        ?: settings.city?.shortName.orEmpty()
                    if (settings.showCity && !isShort && city.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        TextGold(
                            text = city,
                            size = 11.sp,
                            color = Color(GoldPalette.GOLD_DIM),
                            letterSpacing = 1.2.sp,
                        )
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
                        .padding(horizontal = 6.dp),
                )

                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        TextGold(
                            text = stringResource(R.string.temp_value, settings.temperature(weather.temperatureC)),
                            size = 22.sp,
                            color = gold,
                            fontWeight = FontWeight.Bold,
                        )
                        val highLow = buildList {
                            weather.highC?.let { add(stringResource(R.string.high_value, "${settings.temperature(it)}°")) }
                            weather.lowC?.let { add(stringResource(R.string.low_value, "${settings.temperature(it)}°")) }
                        }.joinToString("   ")
                        if (settings.showHighLow && !isShort && !isNarrow && highLow.isNotEmpty()) {
                            TextGold(highLow, 10.sp, Color(GoldPalette.TEXT_MUTED))
                        }
                        if (settings.showWeatherDesc && !isShort) {
                            TextGold(
                                stringResource(WeatherCodeMapper.style(weather.weatherCode, weather.isDay).descriptionRes),
                                10.sp,
                                Color(GoldPalette.TEXT_SECONDARY),
                            )
                        }
                    } else {
                        TextGold("—", 18.sp, Color(GoldPalette.TEXT_MUTED))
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
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(
                // Matte panel, colour measured from the reference mockup.
                Brush.verticalGradient(
                    listOf(Color(0xFF1D1B16), Color(0xFF171611), Color(0xFF100F0D))
                )
            )
            .border(1.dp, Color(GoldPalette.GOLD_BORDER), RoundedCornerShape(10.dp))
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Digit(tens, theme, Modifier.weight(1f))
            Digit(ones, theme, Modifier.weight(1f))
        }

        // Mechanical hinge barrels on both edges, centred on the seam.
        Pivot(Modifier.align(Alignment.CenterStart).padding(start = 2.dp))
        Pivot(Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))

        // The seam runs the full width of the card, as in the reference mockup,
        // and is drawn over the digits.
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            // 2dp dark gap + 1dp warm edge, the physical hinge line.
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color(GoldPalette.CARD_SEAM)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(GoldPalette.CARD_SEAM_HIGHLIGHT)))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Digit(value: Int, theme: WidgetTheme, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(ClockAssets.digit(theme, value)),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .fillMaxHeight()
            .aspectRatio(0.72f),
    )
}

@Composable
private fun Pivot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(5.dp)
            .height(18.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(GoldPalette.PIVOT_BODY))
            .border(1.dp, Color(GoldPalette.GOLD_BORDER), RoundedCornerShape(3.dp)),
    )
}

@Composable
private fun TextGold(
    text: String,
    size: androidx.compose.ui.unit.TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 0.sp,
) {
    androidx.compose.material3.Text(
        text = text,
        color = color,
        fontSize = size,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        maxLines = 1,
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