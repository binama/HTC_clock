package com.htcsense.blackgold.theme.catalog

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.IOException

/**
 * Applies a wallpaper to the system, and reports why it failed when it does.
 *
 * The failure modes here are genuinely different and the user-facing text has to
 * match them, so they are separated rather than collapsed into one boolean:
 *
 *  - [Denied] - the platform refused. `SET_WALLPAPER` is a normal permission,
 *    so this should not happen on a normal install, but "should not happen" is
 *    not a reason to report success.
 *  - [NoSpace] - decoding ran the process out of memory. The native 1220x2712
 *    PNGs decode to roughly 13 MB each as ARGB_8888.
 *  - [Rejected] - the service took the call and did not accept it.
 *
 * Nothing here is asked for permission at runtime: `SET_WALLPAPER` is an
 * install-time permission, and the confirmation screen - not this class - is
 * what stands between the user and a changed system wallpaper.
 */
sealed interface ApplyResult {
    data object Success : ApplyResult

    data class Failed(val reason: Reason) : ApplyResult

    enum class Reason { DENIED, NO_SPACE, REJECTED }
}

object WallpaperApplier {

    private const val TAG = "ThemePack"


    fun apply(context: Context, wallpaper: Wallpaper): ApplyResult {
        val manager = WallpaperManager.getInstance(context)
        val bitmap = decode(context, wallpaper) ?: return ApplyResult.Failed(
            ApplyResult.Reason.NO_SPACE,
        )

        // `setBitmap` is declared void: there is no return code to read, so
        // success is "it did not throw". Every failure below is a real throw,
        // which is why they are separated instead of collapsed into a boolean.
        return try {
            manager.setBitmap(bitmap)
            ApplyResult.Success
        } catch (error: SecurityException) {
            Log.w(TAG, "not allowed to set ${wallpaper.key}", error)
            ApplyResult.Failed(ApplyResult.Reason.DENIED)
        } catch (error: OutOfMemoryError) {
            Log.w(TAG, "out of memory decoding ${wallpaper.key}", error)
            ApplyResult.Failed(ApplyResult.Reason.NO_SPACE)
        } catch (error: IOException) {
            // The wallpaper service is reachable but refused the image.
            Log.w(TAG, "wallpaper service refused ${wallpaper.key}", error)
            ApplyResult.Failed(ApplyResult.Reason.REJECTED)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Decodes the wallpaper at the size the wallpaper service will actually
     * use.
     *
     * The service scales whatever it is given, so handing it the full 1220x2712
     * costs about 13 MB of heap to produce the same result as a decode capped
     * at the panel width. On a 480 dpi device that cap is the screen width, and
     * asking for more pixels buys nothing.
     */
    private fun decode(context: Context, wallpaper: Wallpaper): Bitmap? {
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        BitmapFactory.decodeResource(context.resources, wallpaper.drawableRes, options)

        val width = options.outWidth.coerceAtLeast(1)
        val height = options.outHeight.coerceAtLeast(1)
        val displayWidth = context.resources.displayMetrics.widthPixels.coerceAtLeast(1)

        val decode = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(width, displayWidth)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(context.resources, wallpaper.drawableRes, decode)
    }

    internal fun sampleSizeFor(sourceWidth: Int, targetWidth: Int): Int {
        var sample = 1
        while (sourceWidth / (sample * 2) >= targetWidth) sample *= 2
        return sample
    }
}