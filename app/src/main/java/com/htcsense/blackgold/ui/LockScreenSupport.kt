package com.htcsense.blackgold.ui

import android.content.Context
import android.os.Build

/**
 * Reports what is actually knowable about third-party lock screen widgets on
 * this device (spec sections 20 and 33).
 *
 * Background:
 *  - `android:widgetCategory="keyguard"` has been inert since Android 5.0.
 *  - AOSP reintroduced lock screen widgets after Android 16 QPR1; Google states
 *    every widget is eligible there by default, and the trigger UI is
 *    explicitly OEM-controlled.
 *
 * There is no public API that answers "does this device's keyguard host accept
 * third-party widgets", and the spec forbids faking a keyguard, using root, or
 * Accessibility to get around it. So we report what the platform version
 * permits and let the user confirm on their own device, rather than claiming a
 * capability we cannot verify.
 */
object LockScreenSupport {

    /** Android 16 QPR1 is the first AOSP release with lock screen widgets. */
    private const val FIRST_AOSP_LOCK_SCREEN_WIDGET_SDK = 36

    enum class Status {
        /** Platform predates lock screen widgets; genuinely unsupported. */
        UNSUPPORTED,

        /** Platform version allows it, but the OEM keyguard host decides. */
        MAYBE_SUPPORTED,
    }

    fun status(): Status =
        if (Build.VERSION.SDK_INT >= FIRST_AOSP_LOCK_SCREEN_WIDGET_SDK) {
            Status.MAYBE_SUPPORTED
        } else {
            Status.UNSUPPORTED
        }

    fun probe(context: Context): Boolean = status() == Status.MAYBE_SUPPORTED
}