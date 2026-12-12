package io.github.kibyte_crew.nook.ui.designsystem

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

// Small movements shared across screens, all on [MOTION_MS]. Compose scales them by the system's
// animator setting, so "Remove animations" turns them off.

/** Fades in the first time it is shown. */
fun Modifier.appear(): Modifier = composed {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(MOTION_MS)) }
    graphicsLayer { this.alpha = alpha.value }
}

/** Sinks a little while held. */
fun Modifier.pressDown(interaction: InteractionSource): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "press")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Shakes with a reject buzz each time [rejections] goes up, though not for the value it starts at. */
fun Modifier.shakeOnReject(rejections: Int): Modifier = composed {
    val view = LocalView.current
    var seen by remember { mutableIntStateOf(rejections) }
    val offset = remember { Animatable(0f) }
    LaunchedEffect(rejections) {
        if (rejections == seen) return@LaunchedEffect
        seen = rejections
        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        for (to in SHAKE_STEPS) offset.animateTo(to, tween(SHAKE_STEP_MS))
    }
    graphicsLayer { translationX = offset.value.dp.toPx() }
}

/** Fades up into place once, later for each [order]. Not again on coming back to the screen. */
fun Modifier.riseIn(order: Int, stagger: Int = RISE_STAGGER_MS): Modifier = composed {
    var risen by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (risen) 1f else 0f) }
    LaunchedEffect(Unit) {
        risen = true
        progress.animateTo(1f, tween(MOTION_MS, delayMillis = order * stagger))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * RISE_DP.dp.toPx()
    }
}

/** Shrinks to nothing while [leaving], and is simply back the moment it no longer is. */
fun Modifier.shrinkAway(leaving: Boolean): Modifier = composed {
    val size by animateFloatAsState(if (leaving) 0f else 1f, if (leaving) tween(SHRINK_MS) else snap(), label = "leave")
    graphicsLayer {
        scaleX = size
        scaleY = size
        alpha = size
    }
}

/** A dip, an overshoot and back, for something just switched on. */
suspend fun Animatable<Float, AnimationVector1D>.pop() {
    animateTo(POP_DIP, tween(POP_STEP_MS))
    animateTo(POP_PEAK, tween(POP_STEP_MS))
    animateTo(1f, tween(POP_STEP_MS))
}

/** A bar that comes up from the bottom edge and goes back down. */
@Composable
fun RisingBar(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        enter = slideInVertically(tween(MOTION_MS)) { it } + fadeIn(tween(MOTION_MS)),
        exit = slideOutVertically(tween(MOTION_MS)) { it } + fadeOut(tween(MOTION_MS))
    ) { content() }
}

/** Progress that glides to each new value. */
@Composable
fun gliding(fraction: Float): Float = animateFloatAsState(fraction, tween(MOTION_MS), label = "progress").value

private const val PRESSED_SCALE = 0.97f

/** How long something takes to shrink away, and how long after that the list is given to drop it. */
const val SHRINK_MS = 350
const val GONE_MS = 500L
private const val RISE_STAGGER_MS = 70
private const val RISE_DP = 24
private val SHAKE_STEPS = floatArrayOf(-12f, 12f, -8f, 8f, 0f)
private const val SHAKE_STEP_MS = 50
private const val POP_DIP = 0.7f
private const val POP_PEAK = 1.3f
private const val POP_STEP_MS = 90
