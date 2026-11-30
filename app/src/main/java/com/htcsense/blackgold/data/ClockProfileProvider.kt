package com.htcsense.blackgold.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * Read-only view of the clock settings for the Theme Pack's profile export.
 *
 * The two APKs are deliberately separate packages, so the Theme Pack cannot open
 * this app's DataStore file. A provider is the smallest bridge that keeps the
 * settings owned by the app that actually uses them: the JSON schema below is
 * written here, next to the keys and their defaults, and the Theme Pack embeds
 * the document without knowing any of the preference names.
 *
 * Protected by a signature permission declared in the manifest. The profile
 * carries the saved city and its coordinates, so it must not be readable by an
 * app signed with a different key.
 */
class ClockProfileProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        if (uri.path != PATH_SETTINGS) return null
        val context = context ?: return null
        // Called on a binder thread, never the UI thread; DataStore is suspending.
        val settings = runBlocking { SettingsRepository(context).settings.first() }
        return MatrixCursor(arrayOf(COLUMN_JSON)).apply {
            addRow(arrayOf(settings.toJson(context).toString()))
        }
    }

    override fun getType(uri: Uri): String =
        if (uri.path == PATH_SETTINGS) "application/json" else "text/plain"

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("The clock profile is read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("The clock profile is read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("The clock profile is read-only")

    private fun Settings.toJson(context: android.content.Context): JSONObject = JSONObject().apply {
        put("versionName", versionName(context))
        put("time24h", use24Hour)
        put("fahrenheit", useFahrenheit)
        put("weatherSource", weatherSource.model)
        put("digitSet", theme.key)
        put("dayNight", dayNight.key)
        put("autoLocation", useAutoLocation)
        put("backgroundAlphaPercent", backgroundAlphaPct)
        put("goldIntensity", goldIntensity.toDouble())
        put("brightness", brightness.toDouble())
        put("showDate", showDate)
        put("showCity", showCity)
        put("showHighLow", showHighLow)
        put("showDescription", showWeatherDesc)
        put("showSunTimes", showSunTimes)
        put("showHourlyForecast", showHourlyForecast)
        put("showBattery", showBattery)
        put("showNextAlarm", showNextAlarm)
        put("flipAnimation", flipAnimation)
        put("languageTag", languageTag)
        val saved = city
        put(
            "city",
            if (saved == null) {
                JSONObject.NULL
            } else {
                JSONObject().apply {
                    put("name", saved.name)
                    put("country", saved.country)
                    put("admin", saved.admin)
                    put("latitude", saved.latitude)
                    put("longitude", saved.longitude)
                }
            },
        )
    }

    private fun versionName(context: android.content.Context): String =
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            ""
        }

    private companion object {
        const val PATH_SETTINGS = "/settings"
        const val COLUMN_JSON = "json"
    }
}
