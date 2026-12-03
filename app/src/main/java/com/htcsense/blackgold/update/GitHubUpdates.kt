package com.htcsense.blackgold.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.htcsense.blackgold.BuildConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject

internal object GitHubUpdates {
    private const val REPOSITORY = "binama/HTC_clock"
    private const val MAX_METADATA = 512L * 1024
    private const val MAX_APK = 200L * 1024 * 1024
    private val supportedHosts = setOf(
        "api.github.com", "github.com", "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
    )
    private val releaseTag = Regex("""v([0-9]{1,8})\.([0-9]{1,8})\.([0-9]{1,8})""")
    private val sha256 = Regex("[0-9a-f]{64}")
    private val downloads = Mutex()

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.MINUTES)
        .build()

    data class Release(val version: String, val url: String, val bytes: Long, val digest: String)
    class InvalidRelease : IOException()

    private data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
    }

    private fun parseVersion(tag: String): Version? =
        releaseTag.matchEntire(tag)?.destructured?.let { (major, minor, patch) ->
            Version(major.toInt(), minor.toInt(), patch.toInt())
        }

    suspend fun check(): Release? = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$REPOSITORY/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        execute(request).use { response ->
            if (!response.isSuccessful) throw IOException("GitHub HTTP ${response.code}")
            val metadata = response.peekBody(MAX_METADATA + 1)
            if (metadata.contentLength() > MAX_METADATA) throw InvalidRelease()
            val release = JSONObject(metadata.string())
            val tag = release.getString("tag_name")
            val available = parseVersion(tag) ?: throw InvalidRelease()
            val installed = parseVersion("v${BuildConfig.VERSION_NAME}") ?: throw InvalidRelease()
            if (available <= installed) return@runInterruptible null

            val version = tag.removePrefix("v")
            val fileName = "HTC-Clock-$version.apk"
            val assets = release.getJSONArray("assets")
            for (index in 0 until assets.length()) {
                val asset = assets.getJSONObject(index)
                if (asset.optString("name") != fileName || asset.optString("state") != "uploaded") continue
                val url = asset.optString("browser_download_url").toHttpUrlOrNull() ?: throw InvalidRelease()
                val bytes = asset.optLong("size")
                val checksum = asset.optString("digest")
                val digest = checksum.removePrefix("sha256:")
                if (!url.isHttps || url.host != "github.com" || url.port != 443 ||
                    url.encodedPath != "/$REPOSITORY/releases/download/$tag/$fileName" ||
                    bytes !in 1..MAX_APK || !checksum.startsWith("sha256:") || !sha256.matches(digest)
                ) throw InvalidRelease()
                return@runInterruptible Release(version, url.toString(), bytes, digest)
            }
            throw InvalidRelease()
        }
    }

    suspend fun download(
        context: Context,
        release: Release,
        onProgress: (downloadedBytes: Long) -> Unit,
    ): Uri = downloads.withLock {
        runInterruptible(Dispatchers.IO) {
            val directory = File(context.cacheDir, "updates")
            val ready = File(directory, "ready")
            if (!ready.isDirectory && !ready.mkdirs()) throw IOException("Could not create update cache")
            // Only the finalized directory is shared with the installer.
            val temporary = File.createTempFile("download-", ".apk", directory)
            try {
                val request = Request.Builder().url(release.url).build()
                execute(request).use { response ->
                    if (!response.isSuccessful) throw IOException("APK HTTP ${response.code}")
                    val body = response.body ?: throw InvalidRelease()
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    var nextReportAt = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(150)
                    body.byteStream().use { input ->
                        temporary.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > release.bytes) throw InvalidRelease()
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                                val now = System.nanoTime()
                                if (total < release.bytes && now - nextReportAt >= 0) {
                                    onProgress(total)
                                    nextReportAt = now + TimeUnit.MILLISECONDS.toNanos(150)
                                }
                            }
                        }
                    }
                    if (total != release.bytes) throw InvalidRelease()
                    onProgress(total)
                    val checksum = digest.digest().joinToString("") { "%02x".format(it) }
                    if (checksum != release.digest) throw InvalidRelease()
                }

                verifyPackage(context, temporary, release.version)
                val apk = File(ready, "HTC-Clock-${release.version}.apk")
                if (!temporary.renameTo(apk)) throw IOException("Could not finalize the update")
                ready.listFiles()?.filter { it != apk }?.forEach { it.delete() }
                FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            } finally {
                temporary.delete()
            }
        }
    }

    private fun execute(initialRequest: Request): Response {
        var request = initialRequest
        repeat(5) {
            val url = request.url
            if (!url.isHttps || url.port != 443 || url.host !in supportedHosts) throw InvalidRelease()
            val response = client.newCall(request).execute()
            if (response.code !in 300..399) return response
            response.use {
                val location = it.header("Location")?.let(url::resolve) ?: throw InvalidRelease()
                request = request.newBuilder().url(location).build()
            }
        }
        throw InvalidRelease()
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context, file: File, version: String) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else PackageManager.GET_SIGNATURES
        val current = pm.getPackageInfo(context.packageName, flags)
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: throw InvalidRelease()
        val currentSigners = signers(current)
        if (archive.packageName != current.packageName || archive.versionName != version ||
            PackageInfoCompat.getLongVersionCode(archive) <= PackageInfoCompat.getLongVersionCode(current) ||
            currentSigners.isEmpty() || currentSigners != signers(archive)
        ) throw InvalidRelease()
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo) =
        if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners.orEmpty().toSet()
        else info.signatures.orEmpty().toSet()
}
