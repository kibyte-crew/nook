package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PILL_WIDTH = 28.dp
private val PILL_HEIGHT = 56.dp

/** Room above the pill's track for the controls that float back while scrolling up. */
private val TRACK_TOP = 64.dp
private const val LINGER_MS = 2_000L

/** The jump to the top is animated only over this last stretch. */
private const val GLIDE_ITEMS = 40

/**
 * A pill at the right edge to drag through a long grid, and a button back to the top. Both appear
 * once the grid has been scrolled past its first screen, and leave shortly after it comes to rest.
 * [label] names the place being dragged to. [bottom] is what covers the foot of the grid.
 */
@Composable
internal fun BoxScope.ScrollTools(state: LazyGridState, bottom: Dp, label: (Int) -> String?) {
    var dragging by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val away by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex >= state.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1) }
    }
    val active = state.isScrollInProgress || dragging
    LaunchedEffect(active, away) {
        when {
            !away && !dragging -> shown = false
            active -> shown = true
            else -> {
                delay(LINGER_MS)
                shown = false
            }
        }
    }
    ScrollPill(state, shown, bottom, label) { dragging = it }
    ToTopButton(state, shown && !dragging, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 12.dp))
}

/**
 * How far down a list is, from 0 to 1, from where its first row starts. The row's own items
 * ([firstIndex] up to [nextRowIndex]) are walked through as [offset] of [rowHeight] goes by. Only the
 * position counts, never how many items are on screen, which changes as headers and tiles pass.
 */
internal fun scrollFraction(
    firstIndex: Int,
    offset: Int,
    rowHeight: Int,
    nextRowIndex: Int,
    total: Int,
    canBack: Boolean,
    canForward: Boolean
): Float {
    if (!canForward) return 1f
    if (!canBack || total <= 1) return 0f
    val part = if (rowHeight > 0) offset.toFloat() / rowHeight * (nextRowIndex - firstIndex) else 0f
    return ((firstIndex + part) / (total - 1)).coerceIn(0f, MAX_BEFORE_END)
}

/** Short of the end, so the pill only sits at the bottom when the list does. */
private const val MAX_BEFORE_END = 0.999f

/** How far down the grid is, from 0 to 1. */
private fun LazyGridState.fraction(): Float {
    val info = layoutInfo
    val first = info.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }
    val nextRow = first?.let { f -> info.visibleItemsInfo.firstOrNull { it.row > f.row } }
    return scrollFraction(
        firstIndex = firstVisibleItemIndex,
        offset = firstVisibleItemScrollOffset,
        rowHeight = first?.size?.height ?: 0,
        nextRowIndex = nextRow?.index ?: ((first?.index ?: firstVisibleItemIndex) + 1),
        total = info.totalItemsCount,
        canBack = canScrollBackward,
        canForward = canScrollForward
    )
}

@Composable
private fun BoxScope.ScrollPill(
    state: LazyGridState,
    shown: Boolean,
    bottom: Dp,
    label: (Int) -> String?,
    onDragging: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var scrolling by remember { mutableStateOf<Job?>(null) }
    val resting by remember(state) { derivedStateOf { state.fraction() } }
    val report by rememberUpdatedState(onDragging)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TRACK_TOP
    AnimatedVisibility(
        shown,
        Modifier.align(Alignment.TopEnd).padding(top = top, bottom = bottom + 12.dp).fillMaxHeight(),
        enter = slideInHorizontally(tween(MOTION_MS)) { it } + fadeIn(tween(MOTION_MS)),
        exit = slideOutHorizontally(tween(MOTION_MS)) { it } + fadeOut(tween(MOTION_MS))
    ) {
        BoxWithConstraints(Modifier.fillMaxHeight()) {
            val travel = with(LocalDensity.current) { (maxHeight - PILL_HEIGHT).toPx() }.coerceAtLeast(1f)
            val currentTravel by rememberUpdatedState(travel)
            val name = if (dragged) label(state.firstVisibleItemIndex) else null
            Row(
                Modifier
                    .offset { IntOffset(0, ((if (dragged) dragFraction else resting) * travel).roundToInt()) }
                    .padding(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (name != null) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.floating(CircleShape).padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                Column(
                    Modifier
                        // Otherwise a drag from the edge of the screen means "back".
                        .systemGestureExclusion()
                        .pointerInput(state) {
                            fun end() {
                                dragged = false
                                report(false)
                            }
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragFraction = state.fraction()
                                    dragged = true
                                    report(true)
                                },
                                onDragEnd = { end() },
                                onDragCancel = { end() }
                            ) { change, amount ->
                                change.consume()
                                dragFraction = (dragFraction + amount / currentTravel).coerceIn(0f, 1f)
                                val last = state.layoutInfo.totalItemsCount - 1
                                val target = (dragFraction * last).roundToInt().coerceIn(0, last.coerceAtLeast(0))
                                // Each move replaces the one before, so they never pile up.
                                scrolling?.cancel()
                                scrolling = scope.launch { state.scrollToItem(target) }
                            }
                        }
                        .size(PILL_WIDTH, PILL_HEIGHT)
                        .floating(CircleShape),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, Modifier.size(20.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ToTopButton(state: LazyGridState, shown: Boolean, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    AnimatedVisibility(
        shown,
        modifier,
        enter = fadeIn(tween(MOTION_MS)) + scaleIn(tween(MOTION_MS)),
        exit = fadeOut(tween(MOTION_MS)) + scaleOut(tween(MOTION_MS))
    ) {
        Box(
            Modifier
                .padding(6.dp)
                .size(44.dp)
                .floating(CircleShape)
                .clickable(role = Role.Button) {
                    scope.launch {
                        if (state.firstVisibleItemIndex > GLIDE_ITEMS) state.scrollToItem(GLIDE_ITEMS)
                        state.animateScrollToItem(0)
                    }
                },
            Alignment.Center
        ) {
            Icon(
                Icons.Rounded.VerticalAlignTop,
                stringResource(R.string.scroll_to_top),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
