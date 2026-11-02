package com.htcsense.blackgold.theme.preview

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The five digit sets the widget ships; the preview still uses the first three. */
enum class ClockLook(val key: String) {
    CLASSIC("classic"),
    AMOLED("amoled"),
    LUXURY("luxury"),
    PLATINUM("platinum"),
    CARBON("carbon"),
}

/**
 * The frozen widget's own drawables, loaded from its installed APK by name.
 *
 * The Theme Pack is a separate package and must not carry a second copy of the
 * clock's art: the widget is frozen, and a copied digit or card here could drift
 * from the one the user actually sees with no build error to catch it. RemoteViews
 * cannot be inflated across packages, but resources can be resolved, so the
 * preview assembles the widget out of exactly the files `:app` draws at runtime.
 *
 * Every drawable is rasterised at the widget's measured pixel size (1042x817 px,
 * card 476x481 px) rather than at a guessed scale, so the same proportions the
 * launcher gets end up in the mock. Ids are looked up by name because the two
 * modules have no shared R; a missing id fails the whole load and the caller
 * draws a labelled placeholder instead of a half-widget.
 *
 * [Base] is split from [digits] because only the digits differ between looks:
 * the housing, card, hinge, seam and weather icon are one set of files, and
 * caching them once keeps a visit to all four preview presets under 10 MB.
 */
class ClockPackAssets private constructor(
    val base: Base,
    val digits: Map<Int, ImageBitmap>,
) {
    class Base(
        val housing: ImageBitmap,
        val card: ImageBitmap,
        val pivot: ImageBitmap,
        val hairline: ImageBitmap,
        val weather: ImageBitmap,
    )

    companion object {
        /** The clock widget's applicationId. */
        const val CLOCK_PACKAGE = "com.htcsense.blackgold"

        /** The time the mock shows, in the same digits the widget would use. */
        const val MOCK_TIME = "12:47"

        private val MOCK_DIGITS = intArrayOf(1, 2, 4, 7)

        private const val WIDGET_W = 1042
        private const val WIDGET_H = 817
        private const val CARD_W = 476
        private const val CARD_H = 481
        private const val PIVOT_W = 15
        private const val PIVOT_H = 90
        private const val HAIRLINE_W = 1042
        private const val HAIRLINE_H = 3
        private const val WEATHER_SIZE = 256
        private const val DIGIT_W = 196
        private const val DIGIT_H = 284

        /** Whether the separate clock app is on this phone at all. */
        fun isInstalled(context: Context): Boolean = try {
            context.packageManager.getPackageInfo(CLOCK_PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

        /**
         * Layers every look shares, or null when anything is missing.
         *
         * Runs on the IO dispatcher because it decodes five images. The broad
         * catch is deliberate at this boundary: the other APK is a third-party
         * surface whose resource names, visibility or very presence can change
         * without a compile-time signal here.
         */
        suspend fun loadBase(context: Context): Base? = withContext(Dispatchers.IO) {
            try {
                val resources = resourcesOf(context)
                fun bitmap(name: String, width: Int, height: Int): ImageBitmap? =
                    drawable(resources, name)?.toImageBitmap(width, height)

                val housing = bitmap("widget_bg_p100", WIDGET_W, WIDGET_H)
                    ?: return@withContext null
                val card = bitmap("flip_card", CARD_W, CARD_H)
                    ?: return@withContext null
                val pivot = bitmap("flip_pivot", PIVOT_W, PIVOT_H)
                    ?: return@withContext null
                val hairline = bitmap("widget_hairline", HAIRLINE_W, HAIRLINE_H)
                    ?: return@withContext null
                val weather = bitmap("ic_partly", WEATHER_SIZE, WEATHER_SIZE)
                    ?: return@withContext null
                Base(housing, card, pivot, hairline, weather)
            } catch (e: Exception) {
                null
            }
        }

        /** The four digits of [MOCK_TIME] in [look]'s set, or null. */
        suspend fun loadDigits(
            context: Context,
            look: ClockLook,
        ): Map<Int, ImageBitmap>? = withContext(Dispatchers.IO) {
            try {
                val resources = resourcesOf(context)
                val digits = MOCK_DIGITS.toList().mapNotNull { digit ->
                    drawable(resources, "digit_${digit}_${look.key}")
                        ?.toImageBitmap(DIGIT_W, DIGIT_H)
                        ?.let { digit to it }
                }.toMap()
                if (digits.size == MOCK_DIGITS.size) digits else null
            } catch (e: Exception) {
                null
            }
        }

        private fun resourcesOf(context: Context) =
            context.createPackageContext(CLOCK_PACKAGE, Context.CONTEXT_IGNORE_SECURITY)
                .resources

        private fun drawable(
            resources: android.content.res.Resources,
            name: String,
        ): Drawable? {
            val id = resources.getIdentifier(name, "drawable", CLOCK_PACKAGE)
            return if (id == 0) null else resources.getDrawable(id, null)
        }

        private fun Drawable.toImageBitmap(width: Int, height: Int): ImageBitmap {
            val bitmap = createBitmap(width, height)
            val canvas = Canvas(bitmap)
            setBounds(0, 0, width, height)
            draw(canvas)
            return bitmap.asImageBitmap()
        }
    }
}
