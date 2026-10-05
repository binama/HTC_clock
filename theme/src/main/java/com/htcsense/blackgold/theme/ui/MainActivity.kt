package com.htcsense.blackgold.theme.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.htcsense.blackgold.theme.data.SelectionStore

/**
 * Theme Pack entry point.
 *
 * Hosts the whole UI: the wallpaper catalogue, the presets, the icon pack
 * status and the About screen. Deliberately does not try to install, apply or
 * reach into MIUI Themes - that app exposes no intent a third-party app can use,
 * and a normal app holds no permission to write theme settings. The screen
 * links the user across instead.
 *
 * The language is resolved in [attachBaseContext] rather than in the composition,
 * because `stringResource` resolves against the activity context and a locale
 * applied afterwards leaves the first frame in the old language.
 */
class MainActivity : ComponentActivity() {

    private lateinit var store: SelectionStore

    override fun attachBaseContext(newBase: Context) {
        store = SelectionStore(newBase)
        super.attachBaseContext(LocaleSupport.wrap(newBase, store.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            BlackGoldTheme {
                ThemeAppRoot(
                    store = store,
                    context = applicationContext,
                    onLanguageChanged = {
                        // The stored locale only takes effect through a fresh
                        // context, so the activity has to be rebuilt. The choice
                        // is already persisted by the caller.
                        recreate()
                    },
                )
            }
        }
    }
}