package com.htcsense.blackgold.data

import androidx.annotation.StringRes
import com.htcsense.blackgold.R
import java.time.LocalDate
import java.time.Month
import java.util.Locale

internal enum class NationalHolidays {
    KYRGYZSTAN,
    RUSSIA;

    @StringRes
    fun nameOn(date: LocalDate): Int? {
        val day = date.dayOfMonth
        val common = when (date.month) {
            Month.JANUARY -> when (day) {
                1 -> R.string.holiday_new_year
                7 -> R.string.holiday_christmas
                in 2..6 -> R.string.holiday_new_year_break
                8 -> R.string.holiday_new_year_break.takeIf { this == RUSSIA }
                else -> null
            }
            Month.FEBRUARY -> R.string.holiday_defender.takeIf { day == 23 }
            Month.MARCH -> R.string.holiday_womens_day.takeIf { day == 8 }
            Month.MAY -> when (day) {
                1 -> if (this == RUSSIA) R.string.holiday_spring_labour else R.string.holiday_labour
                9 -> R.string.holiday_victory
                else -> null
            }
            else -> null
        }
        if (common != null) return common

        return when (this) {
            KYRGYZSTAN -> lunarHolidays[date] ?: when (date.month) {
                Month.MARCH -> R.string.holiday_nooruz.takeIf { day == 21 }
                Month.APRIL -> R.string.holiday_april_revolution.takeIf { day == 7 }
                Month.MAY -> when (day) {
                    5 -> R.string.holiday_kg_constitution
                    in 2..4, in 6..8 -> R.string.holiday_may_break
                    else -> null
                }
                Month.AUGUST -> R.string.holiday_kg_independence.takeIf { day == 31 }
                Month.NOVEMBER -> R.string.holiday_ancestors.takeIf { day in 7..8 }
                else -> null
            }
            RUSSIA -> when (date.month) {
                Month.JUNE -> R.string.holiday_russia_day.takeIf { day == 12 }
                Month.NOVEMBER -> R.string.holiday_unity.takeIf { day == 4 }
                else -> null
            }
        }
    }

    companion object {
        // Use locally confirmed dates. Lunar dates can differ between countries.
        private val lunarHolidays = mapOf(
            LocalDate.of(2025, 3, 30) to R.string.holiday_orozo_ait,
            LocalDate.of(2025, 6, 6) to R.string.holiday_kurman_ait,
            LocalDate.of(2026, 3, 20) to R.string.holiday_orozo_ait,
            LocalDate.of(2026, 5, 27) to R.string.holiday_kurman_ait,
        )

        fun forLocation(settings: Settings, weather: Weather?, detectedCountry: String?): NationalHolidays? {
            if (!settings.showNationalHolidays) return null
            val city = settings.city
            val country = when {
                settings.useAutoLocation && detectedCountry != null -> detectedCountry
                settings.useAutoLocation && weather?.location == WeatherLocation.Automatic -> weather.countryCode
                // Older preferences have the geocoding country name only.
                else -> city?.countryCode ?: city?.country
            }
            return when (country?.trim()?.uppercase(Locale.ROOT)) {
                "KG", "KYRGYZSTAN", "KYRGYZ REPUBLIC", "КЫРГЫЗСТАН", "КЫРГЫЗСКАЯ РЕСПУБЛИКА", "КИРГИЗИЯ" -> KYRGYZSTAN
                "RU", "RUSSIA", "RUSSIAN FEDERATION", "РОССИЯ", "РОССИЙСКАЯ ФЕДЕРАЦИЯ" -> RUSSIA
                else -> null
            }
        }
    }
}
