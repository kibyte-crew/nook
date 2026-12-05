package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import kotlin.math.roundToInt

private val TITLE_AREA_HEIGHT = 168.dp
private val BUTTON_ROW_HEIGHT = 64.dp

/**
 * A tall title area with the title centred in it. With a [scrollBehavior] it shrinks to the button
 * row as the content scrolls, carrying the title up between the buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeTitleBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior?,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    controls: (@Composable () -> Unit)? = null
) {
    val state = scrollBehavior?.state
    val collapsible = with(LocalDensity.current) { (TITLE_AREA_HEIGHT - BUTTON_ROW_HEIGHT).toPx() }
    SideEffect { state?.heightOffsetLimit = -collapsible }
    Surface(color = Color.Black, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .clipToBounds()
                .layout { measurable, constraints ->
                    val offset = state?.heightOffset?.roundToInt() ?: 0
                    val height = TITLE_AREA_HEIGHT.roundToPx() + offset
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
        ) {
            Text(
                title,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // Equal room on both sides keeps it truly centred and clear of the buttons.
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp).semantics { heading() }
            )
            Row(
                Modifier.fillMaxWidth().height(BUTTON_ROW_HEIGHT).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationIcon()
                Spacer(Modifier.weight(1f))
                actions()
            }
            // In the room under the centred title, so the header is no taller for having them.
            if (controls != null) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)) { controls() }
            }
        }
    }
}

/** Scroll position of a [HidingTitleBar]. Attach [connection] to the screen. */
class HidingHeader
@OptIn(ExperimentalMaterial3Api::class)
constructor(val state: TopAppBarState) {
    /** Follows the grid's own movement and consumes nothing, so scrolling is never interfered with. */
    @OptIn(ExperimentalMaterial3Api::class)
    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            state.heightOffset += consumed.y + available.y.coerceAtLeast(0f)
            return Offset.Zero
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberHidingHeader(): HidingHeader {
    val state = rememberTopAppBarState()
    return remember(state) { HidingHeader(state) }
}

/**
 * The title area of a photo grid. It floats over the grid, which pads its content by this height,
 * and slides away as the grid scrolls down, leaving the status bar strip. [pinned] keeps it in view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HidingTitleBar(
    title: String,
    header: HidingHeader,
    pinned: Boolean,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    controls: (@Composable () -> Unit)? = null
) {
    val state = header.state
    LaunchedEffect(pinned) { if (pinned) state.heightOffset = 0f }
    Column {
        Spacer(Modifier.fillMaxWidth().background(Color.Black).windowInsetsTopHeight(WindowInsets.statusBars))
        Box(Modifier.clipToBounds()) {
            Box(
                Modifier
                    .onSizeChanged { state.heightOffsetLimit = -it.height.toFloat() }
                    .graphicsLayer { translationY = if (pinned) 0f else state.heightOffset }
            ) {
                LargeTitleBar(title, null, navigationIcon, actions, WindowInsets(0), controls)
            }
        }
    }
}

/** The "All" toggle shown at the start of the title bar while selecting. */
@Composable
fun SelectAllToggle(allSelected: Boolean, onSelectAll: () -> Unit, onClear: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { if (allSelected) onClear() else onSelectAll() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            if (allSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = stringResource(R.string.action_select_all),
            tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
        Text(stringResource(R.string.action_all), style = MaterialTheme.typography.labelSmall)
    }
}

data class BarAction(val icon: ImageVector, val label: String, val enabled: Boolean = true, val onClick: () -> Unit)

/** Bottom row of labelled actions, used by selection mode and the viewer. */
@Composable
fun ActionBar(
    actions: List<BarAction>,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Black,
    showLabels: Boolean = true
) {
    Row(
        modifier.fillMaxWidth().background(containerColor).navigationBarsPadding().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        actions.forEach { action ->
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = action.enabled, onClick = action.onClick)
                    .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(action.icon, if (showLabels) null else action.label, tint = Color.White)
                if (!showLabels) return@Column
                Text(
                    action.label,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.38f
