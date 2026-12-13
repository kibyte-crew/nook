package io.github.kibyte_crew.nook.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS

/**
 * One motion for the whole app. The library's defaults differ between the back button (a long
 * cross-fade) and the back gesture (the screen shrinks away), so both are set explicitly.
 */
internal const val TRANSITION_MS = MOTION_MS

/** The share of the screen width a screen travels while fading. */
private const val SLIDE_DIVISOR = 12

/** [slide] is for moving deeper or back; tabs and the photo viewer only fade. */
internal fun enterScreen(slide: Boolean, fromStart: Boolean = false): EnterTransition {
    val fade = fadeIn(tween(TRANSITION_MS))
    return if (slide) {
        fade + slideInHorizontally(tween(TRANSITION_MS)) {
            (if (fromStart) -it else it) / SLIDE_DIVISOR
        }
    } else {
        fade
    }
}

internal fun exitScreen(slide: Boolean, toStart: Boolean = false): ExitTransition {
    val fade = fadeOut(tween(TRANSITION_MS))
    return if (slide) {
        fade + slideOutHorizontally(tween(TRANSITION_MS)) {
            (if (toStart) -it else it) / SLIDE_DIVISOR
        }
    } else {
        fade
    }
}
