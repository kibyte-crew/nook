package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Changing theme or accent fades from the old colours to the new ones.

private const val THEME_FADE_MS = 1_000

/**
 * Whether changes should fade yet. Not until the saved choice has been on screen for a frame, or
 * every launch would fade in from the default.
 */
@Composable
internal fun rememberFading(ready: Boolean): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready) {
            withFrameNanos { }
            settled = true
        }
    }
    return settled
}

private fun <T> spec(fading: Boolean): AnimationSpec<T> = if (fading) tween(THEME_FADE_MS) else snap()

@Composable
private fun Color.faded(fading: Boolean): Color = animateColorAsState(this, spec(fading), label = "theme").value

@Composable
private fun Float.faded(fading: Boolean): Float = animateFloatAsState(this, spec(fading), label = "theme").value

/** The colours Nook draws with, each on its way to the new value. */
@Composable
internal fun ColorScheme.faded(fading: Boolean): ColorScheme = copy(
    primary = primary.faded(fading),
    onPrimary = onPrimary.faded(fading),
    primaryContainer = primaryContainer.faded(fading),
    onPrimaryContainer = onPrimaryContainer.faded(fading),
    secondary = secondary.faded(fading),
    onSecondary = onSecondary.faded(fading),
    secondaryContainer = secondaryContainer.faded(fading),
    onSecondaryContainer = onSecondaryContainer.faded(fading),
    tertiary = tertiary.faded(fading),
    error = error.faded(fading),
    errorContainer = errorContainer.faded(fading),
    background = background.faded(fading),
    onBackground = onBackground.faded(fading),
    surface = surface.faded(fading),
    onSurface = onSurface.faded(fading),
    surfaceVariant = surfaceVariant.faded(fading),
    onSurfaceVariant = onSurfaceVariant.faded(fading),
    outline = outline.faded(fading),
    outlineVariant = outlineVariant.faded(fading),
    surfaceContainerLowest = surfaceContainerLowest.faded(fading),
    surfaceContainerLow = surfaceContainerLow.faded(fading),
    surfaceContainer = surfaceContainer.faded(fading),
    surfaceContainerHigh = surfaceContainerHigh.faded(fading),
    surfaceContainerHighest = surfaceContainerHighest.faded(fading)
)

/** A gradient of three stops, so a plain accent and a gradient one can fade into each other. */
@Composable
internal fun fadedBrush(stops: List<Color>, fading: Boolean): Brush =
    Brush.linearGradient(List(ACCENT_STOPS) { stops.getOrElse(it) { stops.last() }.faded(fading) })

private const val ACCENT_STOPS = 3

/** Always the same number of lights; the ones a theme lacks fade out where they are. */
@Composable
internal fun List<Orb>.faded(fading: Boolean): List<Orb> = List(GlassOrbs.size) { index ->
    val target = getOrNull(index) ?: GlassOrbs[index].copy(alpha = 0f)
    Orb(
        color = target.color.faded(fading),
        x = target.x.faded(fading),
        y = target.y.faded(fading),
        radius = target.radius.faded(fading),
        alpha = target.alpha.faded(fading)
    )
}
