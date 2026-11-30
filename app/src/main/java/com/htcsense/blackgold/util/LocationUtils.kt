package com.htcsense.blackgold.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Optional location helpers (spec section 9).
 *
 * Location is never required: without the permission, or without a provider,
 * every call here returns null and the app continues with the manually chosen
 * city. Nothing blocks on a GPS fix - only the last known fix is used, and the
 * lookup is bounded by a short timeout so a widget tick can never wait on it.
 */
object LocationUtils {

    private const val TAG = "LocationUtils"
    private const val LOOKUP_TIMEOUT_MS = 1200L

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun lastKnownLocation(context: Context): Location? {
        if (!hasPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        return try {
            manager.getProviders(true)
                .mapNotNull { manager.getLastKnownLocation(it) }
                .maxByOrNull { it.time }
        } catch (e: SecurityException) {
            Log.w(TAG, "location access denied", e)
            null
        }
    }

    /** Reverse-geocode the same fix that is sent to the forecast API. */
    suspend fun cityNameAt(context: Context, location: Location, locale: Locale): String? =
        withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
            try {
                runInterruptible(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    val geocoder = Geocoder(context, locale)
                    val names = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    names?.firstOrNull()?.locality ?: names?.firstOrNull()?.subAdminArea
                }
            } catch (e: java.io.IOException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
        }
}
