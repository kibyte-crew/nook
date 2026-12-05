package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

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
