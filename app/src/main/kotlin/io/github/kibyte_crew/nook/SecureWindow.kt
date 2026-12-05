package io.github.kibyte_crew.nook

import android.app.Activity
import android.view.WindowManager

/**
 * FLAG_SECURE blocks screenshots, screen recording and the recent-apps preview.
 * [allowScreenshots] is honoured only in debug builds.
 */
fun Activity.applySecureWindow(allowScreenshots: Boolean = false) {
    if (allowScreenshots && BuildConfig.DEBUG) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
