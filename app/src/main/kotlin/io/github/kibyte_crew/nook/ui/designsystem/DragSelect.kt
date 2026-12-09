package io.github.kibyte_crew.nook.ui.designsystem

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import io.github.kibyte_crew.nook.data.model.ItemId

/**
 * Long-press a cell, then drag: everything between where the press began and the finger is chosen,
 * or let go of again if the drag began on a chosen cell. Near the top and bottom the grid scrolls.
 *
 * [idsAt] gives the items at a grid position: nothing for headings and anything that can't be chosen.
 * [within] is how far down the entry the finger is, or null for the whole entry.
 */
@Composable
internal fun Modifier.dragSelect(
    state: LazyGridState,
    selection: SelectionState?,
    idsAt: (index: Int, within: Float?) -> List<ItemId>
): Modifier {
    if (selection == null) return this
    val lookUp by rememberUpdatedState(idsAt)
    val view = LocalView.current
    val edge = with(LocalDensity.current) { EDGE.toPx() }
    val drag = remember(state, selection) { Drag(state, selection) }
    var speed by remember { mutableFloatStateOf(0f) }
    // Keyed on whether, not how fast, so a moving finger doesn't keep restarting it.
    val scrolling = speed != 0f
    LaunchedEffect(scrolling) {
        while (speed != 0f) {
            withFrameNanos {}
            state.scrollBy(speed)
            drag.reach(lookUp)
        }
    }
    return pointerInput(drag) {
        awaitEachGesture {
            // Seen before the cells, so that once the press is a long one they can be left out of it.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val moved = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var done = false
                while (!done) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    done = event.changes.size > 1 ||
                        event.changes.fastAny {
                            !it.pressed || (it.position - down.position).getDistance() > viewConfiguration.touchSlop
                        }
                }
                true
            }
            if (moved != null || !drag.start(down.position, lookUp)) return@awaitEachGesture
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            val startY = down.position.y
            val intent = 16.dp.toPx()
            var dragging = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.fastForEach { it.consume() }
                val at = event.changes.firstOrNull { it.id == down.id }
                // Choosing the first cell reshapes the bars and moves the grid under a finger that is
                // still resting, so nothing is added until the finger itself has moved.
                if (at != null && at.pressed && !dragging) {
                    dragging = (at.position - down.position).getDistance() > intent
                }
                if (at != null && at.pressed && dragging) {
                    drag.pointer = at.position
                    drag.reach(lookUp)
                    // The bars change size once choosing begins, so the edges are read afresh each time.
                    val top = -state.layoutInfo.viewportStartOffset
                    val bottom = size.height - state.layoutInfo.afterContentPadding
                    val above = (top + edge) - at.position.y
                    val below = at.position.y - (bottom - edge)
                    // Only a finger that has been moved towards an edge scrolls; one resting there, or
                    // wobbling where the press began, does not.
                    speed = when {
                        above > 0 && at.position.y < startY - intent ->
                            -(above / edge).coerceAtMost(1f) * edge * SCROLL_PER_FRAME
                        below > 0 && at.position.y > startY + intent ->
                            (below / edge).coerceAtMost(1f) * edge * SCROLL_PER_FRAME
                        else -> 0f
                    }
                }
            } while (event.changes.fastAny { it.pressed })
            speed = 0f
        }
    }
}

private class Drag(private val state: LazyGridState, private val selection: SelectionState) {
    var pointer = Offset.Zero
    private var anchor = 0
    private var anchorWithin = 0f
    private var last = 0
    private var base = emptySet<ItemId>()
    private var adding = true

    fun start(at: Offset, idsAt: (Int, Float?) -> List<ItemId>): Boolean {
        pointer = at
        val (index, within) = entryUnder() ?: return false
        val ids = idsAt(index, within)
        if (ids.isEmpty()) return false
        anchor = index
        anchorWithin = within
        last = index
        base = selection.ids
        adding = ids.first() !in base
        selection.drag(base, ids, adding)
        return true
    }

    fun reach(idsAt: (Int, Float?) -> List<ItemId>) {
        val index = entryUnder()?.first ?: return
        if (index == last) return
        last = index
        val range = minOf(anchor, index)..maxOf(anchor, index)
        // A press stays on the one tile it began on; anything wider takes whole entries.
        val ids = range.flatMap { idsAt(it, if (range.first == range.last) anchorWithin else null) }
        selection.drag(base, ids, adding)
    }

    /** The grid position under the finger, and how far down that entry the finger is. */
    private fun entryUnder(): Pair<Int, Float>? {
        val info = state.layoutInfo
        // Item offsets start after the top padding; the pointer starts at the very top.
        val y = pointer.y + info.viewportStartOffset
        val hit = info.visibleItemsInfo.firstOrNull {
            pointer.x >= it.offset.x &&
                pointer.x < it.offset.x + it.size.width &&
                y >= it.offset.y &&
                y < it.offset.y + it.size.height
        } ?: return null
        return hit.index to ((y - hit.offset.y) / hit.size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
}

private val EDGE = 72.dp
private const val SCROLL_PER_FRAME = 0.35f
