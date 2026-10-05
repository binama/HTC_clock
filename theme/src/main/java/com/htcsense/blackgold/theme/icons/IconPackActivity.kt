package com.htcsense.blackgold.theme.icons

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.htcsense.blackgold.theme.ui.MainActivity

/**
 * The icon-pack entry point, declared in the manifest under
 * `org.adw.launcher.THEMES`.
 *
 * Launchers use this activity in two different ways, and both must work:
 *
 *  - as an *apply* action. The launcher starts it after the user picks this
 *    pack, and expects the home screen to change. We do not need to do
 *    anything: the launcher reads `assets/appfilter.xml` and `res/drawable-nodpi`
 *    itself. The activity just has to exist and not crash.
 *  - as a *preview*. Nova and Lawnchair may read `EXTRA_ICON` (a drawable
 *    resource name) and `EXTRA_ICON_PACK_NAME` for the picker row. Reading them
 *    here keeps us compatible with the launchers that probe for them.
 *
 * An earlier draft of the plan used `android.intent.action.MAIN` with a
 * hypothetical `ICON_PACK` category. That is not the contract: verified on the
 * POCO X6 Pro, the stock MIUI launcher declares no handler for
 * `org.adw.launcher.THEMES`, which is exactly why the icon pack is an optional
 * extra here rather than a requirement.
 *
 * The visible UI lives in [MainActivity]; this class stays chrome-free so a
 * launcher never lands the user somewhere confusing.
 */
class IconPackActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Honour the launchers that ask for a specific icon as the preview.
        val preview = intent?.getStringExtra(EXTRA_ICON)
        val label = intent?.getStringExtra(EXTRA_ICON_PACK_NAME)

        // No theme to inflate: the launcher's own picker is the context here.
        setTheme(android.R.style.Theme_NoDisplay)

        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(EXTRA_PREVIEW_ICON, preview)
                putExtra(EXTRA_PREVIEW_NAME, label ?: getString(com.htcsense.blackgold.theme.R.string.icon_pack_label))
            },
        )
        finish()
    }

    private companion object {
        /** Set by Nova / Smart Launcher when they render the picker row. */
        const val EXTRA_ICON = "android.intent.extra.ICON"

        /** Set by Lawnchair / Smart Launcher as the pack's display name. */
        const val EXTRA_ICON_PACK_NAME = "android.intent.extra.ICON_PACK_NAME"

        const val EXTRA_PREVIEW_ICON = "com.htcsense.blackgold.theme.extra.PREVIEW_ICON"
        const val EXTRA_PREVIEW_NAME = "com.htcsense.blackgold.theme.extra.PREVIEW_NAME"
    }
}
