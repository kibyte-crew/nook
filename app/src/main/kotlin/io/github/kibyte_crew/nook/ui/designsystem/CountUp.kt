package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * [target], climbed to from zero. [counted] says it has been done before, and [onCounted] is where
 * to remember that. With "remove animations" on it is there at once.
 */
@Composable
fun countUp(target: Long, counted: Boolean, onCounted: () -> Unit): Long {
    val progress = remember(target) { Animatable(if (counted) 1f else 0f) }
    val done by rememberUpdatedState(onCounted)
    LaunchedEffect(target) {
        if (progress.value < 1f) {
            progress.animateTo(1f, tween(COUNT_MS))
            done()
        }
    }
    return (target * progress.value.toDouble()).toLong()
}

private const val COUNT_MS = 800
