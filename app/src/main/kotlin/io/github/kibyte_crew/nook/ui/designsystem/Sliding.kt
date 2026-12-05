package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect

// One highlight shared by a row of choices, which travels to whichever is chosen.

/** Where each choice in the row sits. */
class Slots {
    internal val bounds = mutableStateMapOf<Int, IntRect>()

    /** Goes on the choice at [index]. */
    fun slot(index: Int) = Modifier.onPlaced {
        val x = it.positionInParent().x.toInt()
        bounds[index] = IntRect(x, 0, x + it.size.width, it.size.height)
    }
}

@Composable
fun rememberSlots() = remember { Slots() }

/**
 * Put this before the row, inside the same Box. [selected] outside the row fades the highlight out
 * where it last was. [pill] draws it.
 */
@Composable
fun BoxScope.SlidingHighlight(slots: Slots, selected: Int, pill: @Composable (Modifier) -> Unit) {
    val last = remember { intArrayOf(selected.coerceAtLeast(0)) }
    if (selected >= 0) last[0] = selected
    val target = slots.bounds[last[0]] ?: return
    Box(Modifier.matchParentSize()) { Travelling(target, visible = selected >= 0, pill) }
}

/** Composed only once there is somewhere to be, so it never flies in from the start of the row. */
@Composable
private fun Travelling(target: IntRect, visible: Boolean, pill: @Composable (Modifier) -> Unit) {
    val x by animateIntAsState(target.left, tween(MOTION_MS), label = "slide")
    val width by animateIntAsState(target.width, tween(MOTION_MS), label = "stretch")
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(MOTION_MS), label = "highlight")
    val density = LocalDensity.current
    pill(
        Modifier
            .offset { IntOffset(x, 0) }
            .width(with(density) { width.toDp() })
            .fillMaxHeight()
            .alpha(alpha)
    )
}
