package io.github.kibyte_crew.nook

import android.app.Activity
import android.view.WindowManager

/**
 * FLAG_SECURE blocks screenshots, screen recording and the recent-apps preview.
 * On unless the user has allowed screenshots in Settings.
 */
fun Activity.applySecureWindow(allowScreenshots: Boolean = false) {
    if (allowScreenshots) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
