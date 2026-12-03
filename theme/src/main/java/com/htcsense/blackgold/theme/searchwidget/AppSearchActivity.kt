package com.htcsense.blackgold.theme.searchwidget

import android.app.Activity
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.ui.BlackGoldTheme
import com.htcsense.blackgold.theme.ui.LocaleSupport
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppSearchActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleSupport.applyTo(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BlackGoldTheme {
                AppSearchScreen(
                    startVoice = intent.action == ACTION_VOICE_SEARCH,
                    onLaunch = ::launchApp,
                    onLaunchSystem = ::launchSystemApp,
                    onWebSearch = ::searchWeb,
                )
            }
        }
    }

    private fun launchApp(component: ComponentName) {
        val intent = Intent.makeMainActivity(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (tryStartActivity(intent)) {
            finish()
        } else {
            Toast.makeText(this, R.string.app_search_launch_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSystemApp(app: VoiceAppCommand.SystemApp) {
        val intent = when (app) {
            VoiceAppCommand.SystemApp.CALCULATOR -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            VoiceAppCommand.SystemApp.SETTINGS -> Intent(android.provider.Settings.ACTION_SETTINGS)
        }
        if (tryStartActivity(intent)) finish()
        else Toast.makeText(this, R.string.app_search_launch_error, Toast.LENGTH_SHORT).show()
    }

    private fun searchWeb(query: String) {
        val webSearch = Intent(Intent.ACTION_WEB_SEARCH)
            .setPackage("com.google.android.googlequicksearchbox")
            .putExtra(SearchManager.QUERY, query)
        val searchUrl = "https://www.google.com/search".toUri().buildUpon()
            .appendQueryParameter("q", query)
            .build()
        val browser = Intent(Intent.ACTION_VIEW, searchUrl)
        if (tryStartActivity(webSearch) || tryStartActivity(browser)) {
            finish()
        } else {
            Toast.makeText(this, R.string.app_search_web_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun tryStartActivity(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    companion object {
        const val ACTION_VOICE_SEARCH = "com.htcsense.blackgold.action.VOICE_SEARCH"
    }
}

private data class LaunchableApp(
    val component: ComponentName,
    val label: String,
    val appLabel: String,
    val resolveInfo: ResolveInfo,
) {
    fun matchRank(query: String): Int? = VoiceAppCommand.rank(query, label, appLabel, component.packageName)
}

private fun Context.loadLaunchableApps(): List<LaunchableApp> {
    val manager = packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val collator = Collator.getInstance(resources.configuration.locales[0])
    return manager.queryIntentActivities(launcherIntent, 0)
        .filter { result ->
            val info = result.activityInfo
            val permission = info.permission
            info.exported && (permission.isNullOrEmpty() ||
                checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
        }
        .map { result ->
            val info = result.activityInfo
            LaunchableApp(
                component = ComponentName(info.packageName, info.name),
                label = result.loadLabel(manager).toString().trim(),
                appLabel = info.applicationInfo.loadLabel(manager).toString().trim(),
                resolveInfo = result,
            )
        }
        .distinctBy { it.component }
        .sortedWith(compareBy(collator) { it.label })
}

@Composable
private fun AppSearchScreen(
    startVoice: Boolean,
    onLaunch: (ComponentName) -> Unit,
    onLaunchSystem: (VoiceAppCommand.SystemApp) -> Unit,
    onWebSearch: (String) -> Unit,
) {
    val context = LocalContext.current
    val apps by produceState<List<LaunchableApp>?>(null, context) {
        value = withContext(Dispatchers.IO) { context.loadLaunchableApps() }
    }
    var text by rememberSaveable { mutableStateOf("") }
    var pendingApp by rememberSaveable { mutableStateOf<String?>(null) }
    val query = text.trim()
    val matches = remember(apps, query) {
        val available = apps.orEmpty()
        if (query.isEmpty()) available else available
            .mapNotNull { app -> app.matchRank(query)?.let { rank -> rank to app } }
            .sortedBy { it.first }
            .map { it.second }
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    var voiceRequested by rememberSaveable { mutableStateOf(false) }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.let { recognized ->
                    val target = VoiceAppCommand.target(recognized)
                    text = target ?: recognized
                    pendingApp = target
                    if (target == null) onWebSearch(recognized)
                }
        }
    }
    LaunchedEffect(apps, pendingApp) {
        val target = pendingApp ?: return@LaunchedEffect
        val available = apps ?: return@LaunchedEffect
        pendingApp = null
        val candidates = available.mapNotNull { app -> app.matchRank(target)?.let { it to app } }
        val best = candidates.minOfOrNull { it.first }
        val match = if (best == 0 || (best == 1 && target.length >= 2)) {
            candidates.filter { it.first == best }.map { it.second }
                .distinctBy { it.component.packageName }.singleOrNull()
        } else null
        if (match != null) onLaunch(match.component)
        else VoiceAppCommand.systemApp(target)?.let(onLaunchSystem)
    }
    LaunchedEffect(Unit) {
        if (!startVoice) {
            focusRequester.requestFocus()
        } else if (!voiceRequested) {
            voiceRequested = true
            val recognize = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            try {
                voiceLauncher.launch(recognize)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.app_search_voice_unavailable, Toast.LENGTH_SHORT).show()
                focusRequester.requestFocus()
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.app_search_voice_unavailable, Toast.LENGTH_SHORT).show()
                focusRequester.requestFocus()
            }
        }
    }
    LaunchedEffect(query) { listState.scrollToItem(0) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; pendingApp = null },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).focusRequester(focusRequester),
                label = { Text(stringResource(R.string.app_search_label)) },
                singleLine = true,
                trailingIcon = if (text.isEmpty()) null else {
                    {
                        IconButton(onClick = {
                            text = ""
                            pendingApp = null
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }) {
                            Icon(
                                painterResource(R.drawable.ic_search_clear),
                                contentDescription = stringResource(R.string.app_search_clear),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            )
            if (apps == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            } else if (matches.isEmpty()) {
                Text(
                    stringResource(R.string.app_search_empty),
                    modifier = Modifier.padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(state = listState, modifier = Modifier.weight(1f, fill = false)) {
                items(matches, key = { it.component.flattenToString() }) { app ->
                    AppSearchResult(app, onClick = { onLaunch(app.component) })
                }
            }
            if (query.isNotEmpty()) {
                TextButton(onClick = { onWebSearch(query) }) {
                    Text(stringResource(R.string.app_search_web))
                }
            }
        }
    }
}

@Composable
private fun AppSearchResult(app: LaunchableApp, onClick: () -> Unit) {
    val manager = LocalContext.current.packageManager
    val iconSize = 36.dp
    val iconPixels = with(LocalDensity.current) { iconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, app, manager, iconPixels) {
        value = withContext(Dispatchers.IO) {
            app.resolveInfo.loadIcon(manager).toBitmap(iconPixels, iconPixels).asImageBitmap()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val image = icon
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.size(iconSize))
        } else {
            Spacer(Modifier.size(iconSize))
        }
        Spacer(Modifier.width(12.dp))
        Text(app.label, style = MaterialTheme.typography.bodyLarge)
    }
}
