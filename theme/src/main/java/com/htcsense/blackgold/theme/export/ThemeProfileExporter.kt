package com.htcsense.blackgold.theme.export

import android.content.Context
import android.net.Uri
import com.htcsense.blackgold.theme.catalog.ICON_GLYPHS
import com.htcsense.blackgold.theme.preview.ClockPackAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant

/**
 * Writes the user's theme profile (clock.md section 59).
 *
 * The document deliberately merges two owners. Wallpaper, preset, icon style and
 * the app language live in this package; the clock settings live in the clock
 * app's DataStore and have to travel through its signature-protected provider,
 * because a separate package cannot read that file. The clock side returns one
 * JSON object, already keyed and typed next to its defaults, and this class
 * embeds it under `clock` rather than re-declaring any preference names.
 *
 * `searchWidgetSettings` and `lockScreenSettings` are null because neither has
 * settings: the search widget is one fixed pill that opens the system search,
 * and the clock app never writes lock screen settings (the system's own lock
 * screen widgets are the only possible owner). Null is the honest value; an
 * invented object would imply a configuration the user cannot change.
 *
 * The file goes wherever the user points the system document picker. Nothing is
 * uploaded, and no storage permission is needed.
 */
object ThemeProfileExporter {

    /** Suggested name in the system picker. */
    const val FILE_NAME = "theme-profile.json"

    /** There is one icon style in this pack, and it is not switchable. */
    private const val ICON_STYLE = "black-gold-metal"

    private const val SCHEMA_VERSION = 1

    private val SETTINGS_URI = Uri.parse("content://com.htcsense.blackgold.profile/settings")
    private const val COLUMN_JSON = "json"

    /** What the Theme Pack contributes to the document. */
    data class Selection(
        val presetKey: String?,
        val selectedWallpaperKey: String?,
        val appliedWallpaperKey: String?,
        val language: String,
    )

    /** Whether the clock half made it into the file. */
    enum class ClockStatus { INCLUDED, NOT_INSTALLED, UNREADABLE }

    sealed interface Result {
        data class Saved(val clock: ClockStatus) : Result
        data object Failed : Result
    }

    /**
     * Builds and writes the profile.
     *
     * The broad catch at this boundary is deliberate: the destination may become
     * unwritable after the picker returns, and the provider belongs to another
     * APK that can be missing or refuse the caller. A profile that is only half
     * written would be worse than a clear failure, so the bytes are assembled in
     * memory and written once.
     */
    suspend fun export(context: Context, target: Uri, selection: Selection): Result =
        withContext(Dispatchers.IO + NonCancellable) {
            try {
                val clock = readClockSettings(context)
                val clockStatus = when {
                    clock != null -> ClockStatus.INCLUDED
                    ClockPackAssets.isInstalled(context) -> ClockStatus.UNREADABLE
                    else -> ClockStatus.NOT_INSTALLED
                }
                val document = JSONObject().apply {
                    put("schemaVersion", SCHEMA_VERSION)
                    put("exportedAt", Instant.now().toString())
                    put("preset", selection.presetKey ?: JSONObject.NULL)
                    put(
                        "wallpaper",
                        JSONObject().apply {
                            put("selected", selection.selectedWallpaperKey ?: JSONObject.NULL)
                            put("applied", selection.appliedWallpaperKey ?: JSONObject.NULL)
                        },
                    )
                    put("iconStyle", ICON_STYLE)
                    put("iconGlyphs", ICON_GLYPHS.size)
                    put("searchWidgetSettings", JSONObject.NULL)
                    put("lockScreenSettings", JSONObject.NULL)
                    put("language", selection.language)
                    put("clock", clock ?: JSONObject.NULL)
                }
                val stream = context.contentResolver.openOutputStream(target, "wt")
                    ?: return@withContext Result.Failed
                stream.use {
                    it.write((document.toString(2) + "\n").toByteArray(Charsets.UTF_8))
                }
                Result.Saved(clockStatus)
            } catch (e: Exception) {
                Result.Failed
            }
        }

    private fun readClockSettings(context: Context): JSONObject? = try {
        context.contentResolver.query(SETTINGS_URI, null, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                val index = cursor.getColumnIndex(COLUMN_JSON)
                if (index < 0) null else JSONObject(cursor.getString(index))
            }
        }
    } catch (e: Exception) {
        null
    }
}
