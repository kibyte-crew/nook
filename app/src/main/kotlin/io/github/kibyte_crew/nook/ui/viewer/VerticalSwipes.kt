package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val DISTANCE = 110.dp
private val FLING_PER_SECOND = 900.dp

/** A drag counts as vertical only when it is clearly steeper than it is wide. */
private const val STEEPNESS = 1.5f

/** Swipe down to close. [offsetY] is how far the photo has been dragged. */
class VerticalSwipes(private val scope: CoroutineScope) {
    private var dragged by mutableFloatStateOf(0f)
    private var returning: Job? = null

    val offsetY: Int get() = dragged.roundToInt()

    /**
     * Goes on a parent that doesn't move with [offsetY]. [enabled] is false while a photo is zoomed,
     * when a drag means looking around it.
     */
    fun detector(enabled: () -> Boolean, onDown: () -> Unit) = Modifier.pointerInput(this) {
        awaitEachGesture {
            // Seen before the pager and the photo, but left to them unless it turns out vertical.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!enabled()) return@awaitEachGesture
            val velocity = VelocityTracker()
            var total = 0f
            var claimed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!claimed && event.changes.count { it.pressed } > 1) return@awaitEachGesture
                velocity.addPosition(change.uptimeMillis, change.position)
                if (!change.pressed) break
                if (!claimed) {
                    val moved = change.position - down.position
                    if (moved.getDistance() < viewConfiguration.touchSlop) continue
                    // Only a steep downward drag is ours.
                    if (moved.y < abs(moved.x) * STEEPNESS) return@awaitEachGesture
                    claimed = true
                    returning?.cancel()
                    total = moved.y
                } else {
                    total += change.positionChange().y
                }
                dragged = total.coerceAtLeast(0f)
                change.consume()
            }
            if (!claimed) return@awaitEachGesture
            val speed = velocity.calculateVelocity().y
            // The photo stays where it was let go, so it shrinks into the grid from there.
            if (total > DISTANCE.toPx() || (total > 0 && speed > FLING_PER_SECOND.toPx())) {
                onDown()
            } else {
                returning = scope.launch { animate(dragged, 0f) { value, _ -> dragged = value } }
            }
        }
    }
}

@Composable
fun rememberVerticalSwipes(): VerticalSwipes {
    val scope = rememberCoroutineScope()
    return remember { VerticalSwipes(scope) }
}
