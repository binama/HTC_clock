package com.htcsense.blackgold.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.htcsense.blackgold.BuildConfig
import com.htcsense.blackgold.R
import com.htcsense.blackgold.update.GitHubUpdates
import java.io.IOException
import kotlinx.coroutines.launch
import org.json.JSONException

@Composable
internal fun UpdateSection(material: Material) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<GitHubUpdates.Release?>(null) }
    var apk by rememberSaveable { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().dsPrimary(material).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.update_installed, BuildConfig.VERSION_NAME),
            style = Ds.value,
            color = material.textPrimary,
        )

        val available = release
        val verifiedApk = apk
        val downloaded = downloadedBytes
        if (available != null && verifiedApk == null) {
            Text(
                stringResource(R.string.update_available, available.version),
                style = Ds.value,
                color = material.textPrimary,
            )
        }
        status?.let {
            Text(stringResource(it), style = Ds.secondary, color = material.textSecondary)
        }

        when {
            available != null && downloaded != null ->
                UpdateDownloadProgress(material, downloaded, available.bytes)

            verifiedApk != null -> TextButton(onClick = {
                status = R.string.update_ready
                try {
                    if (context.packageManager.canRequestPackageInstalls()) {
                        val installer = Intent(Intent.ACTION_VIEW)
                            .setDataAndType(verifiedApk, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        val target = context.packageManager.queryIntentActivities(
                            installer,
                            PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY,
                        ).firstOrNull()?.activityInfo ?: throw ActivityNotFoundException()
                        context.startActivity(installer.setComponent(ComponentName(target.packageName, target.name)))
                    } else {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                                .setData(Uri.fromParts("package", context.packageName, null)),
                        )
                        status = R.string.update_allow_install
                    }
                } catch (_: ActivityNotFoundException) {
                    status = R.string.update_installer_error
                } catch (_: SecurityException) {
                    status = R.string.update_installer_error
                }
            }) {
                Text(stringResource(R.string.update_install))
            }

            available != null -> TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    status = null
                    downloadedBytes = 0L
                    scope.launch {
                        try {
                            apk = GitHubUpdates.download(context.applicationContext, available) {
                                downloadedBytes = it
                            }
                            status = R.string.update_ready
                        } catch (_: GitHubUpdates.InvalidRelease) {
                            status = R.string.update_invalid
                        } catch (_: IOException) {
                            status = R.string.update_download_error
                        } finally {
                            downloadedBytes = null
                            busy = false
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.update_download))
            }

            else -> TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    status = R.string.update_checking
                    scope.launch {
                        try {
                            release = GitHubUpdates.check()
                            status = if (release == null) R.string.update_current else null
                        } catch (_: GitHubUpdates.InvalidRelease) {
                            status = R.string.update_invalid
                        } catch (_: IOException) {
                            status = R.string.update_check_error
                        } catch (_: JSONException) {
                            status = R.string.update_invalid
                        } finally {
                            busy = false
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.update_check))
            }
        }
    }
}

@Composable
private fun UpdateDownloadProgress(material: Material, downloaded: Long, total: Long) {
    val context = LocalContext.current
    val remaining = total - downloaded
    val percent = (100 * downloaded / total).toInt()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(if (remaining == 0L) R.string.update_verifying else R.string.update_downloading),
                modifier = Modifier.weight(1f),
                style = Ds.value,
                color = material.textPrimary,
            )
            Text(
                stringResource(R.string.update_download_percent, percent),
                style = Ds.value,
                color = material.accent,
            )
        }
        LinearProgressIndicator(
            progress = { downloaded.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = material.accent,
            trackColor = material.divider,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        if (remaining > 0L) {
            Text(
                stringResource(
                    R.string.update_download_size,
                    Formatter.formatShortFileSize(context, downloaded),
                    Formatter.formatShortFileSize(context, total),
                    Formatter.formatShortFileSize(context, remaining),
                ),
                style = Ds.secondary,
                color = material.textSecondary,
            )
        }
    }
}
