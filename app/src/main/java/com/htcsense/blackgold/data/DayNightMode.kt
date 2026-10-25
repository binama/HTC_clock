package com.htcsense.blackgold.data

import androidx.annotation.StringRes
import com.htcsense.blackgold.R
import java.util.Calendar

/**
 * Day/night styling (clock.md §38): the widget dims its luminous parts at
 * night, and [AUTO] decides what "night" means without the renderer knowing.
 *
 * [AUTO] follows the sun times of the shown city, the same reading its weather
 * icons already use. The cached sunrise/sunset are absolute instants, so the
 * phase advances on the minute tick without a refetch, and for the normal case
 * of the user's own city they are local. A reading without sun times (cached
 * before that field existed, or a feed that omitted them) falls back to a fixed
 * civil window instead of leaving the styling stuck on daylight.
 *
 * [NIGHT] exists on its own as the "night variant": a way to see and keep the
 * night look without waiting for sunset, and the state the device check can
 * photograph on demand.
 */
enum class DayNightMode(
    val key: String,
    @StringRes val labelRes: Int,
) {
    DAY("day", R.string.day_night_day),
    NIGHT("night", R.string.day_night_night),
    AUTO("auto", R.string.day_night_auto);

    /**
     * Whether [nowMs] falls outside the city's daylight.
     *
     * With both sun times present the comparison is absolute and exact. The
     * fallback window is device-local and deliberately wide: 21:00–07:00 never
     * dims a summer evening before its real sunset at the latitudes this app
     * has been checked at, and a missed boundary is cheaper than a clock that
     * dims at noon because a reading lacked one field.
     */
    fun isNight(nowMs: Long, sunriseAt: Long?, sunsetAt: Long?): Boolean = when (this) {
        DAY -> false
        NIGHT -> true
        AUTO -> if (sunriseAt != null && sunsetAt != null) {
            nowMs < sunriseAt || nowMs >= sunsetAt
        } else {
            val hour = Calendar.getInstance()
                .apply { timeInMillis = nowMs }
                .get(Calendar.HOUR_OF_DAY)
            hour >= FALLBACK_NIGHT_START_HOUR || hour < FALLBACK_NIGHT_END_HOUR
        }
    }

    companion object {
        fun fromKey(key: String?): DayNightMode =
            entries.firstOrNull { it.key == key } ?: DAY

        const val FALLBACK_NIGHT_START_HOUR = 21
        const val FALLBACK_NIGHT_END_HOUR = 7
    }
}
