package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppTheme

private const val HEADER_SCALE = 1.2f
private val TITLE_AREA_HEIGHT = 168.dp * HEADER_SCALE
private val BUTTON_ROW_HEIGHT = 64.dp

/**
 * A tall title area with the title centred in it. It is part of what scrolls: nothing here stays
 * on screen unless the caller keeps it there.
 */
@Composable
fun LargeTitleBar(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    controls: (@Composable () -> Unit)? = null,
    /**
     * Whether it draws the screen's background. Not where it is inset within a page: the glow is
     * sized to what draws it, so a narrower copy shows as a box.
     */
    painted: Boolean = true
) {
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (painted) Modifier.backdrop() else Modifier)
                .height(TITLE_AREA_HEIGHT)
        ) {
            AnimatedContent(
                title,
                // Equal room on both sides keeps it truly centred and clear of the buttons.
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp),
                transitionSpec = { fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)) },
                contentAlignment = Alignment.Center,
                label = "title"
            ) { shown ->
                Text(
                    shown,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineMedium.let {
                        it.copy(fontSize = it.fontSize * HEADER_SCALE, lineHeight = it.lineHeight * HEADER_SCALE)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            }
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

/** Keeps content that scrolls from running under the clock and icons. */
@Composable
fun StatusStrip() {
    Spacer(Modifier.fillMaxWidth().backdrop().windowInsetsTopHeight(WindowInsets.statusBars))
}

/** Set for controls shown over photos, which need a body and a shadow of their own. */
val LocalFloatingControls = compositionLocalOf { false }

/** The look of anything that floats over photos: glass under the glass theme, otherwise solid. */
@Composable
fun Modifier.floating(shape: Shape): Modifier = lift().then(
    if (LocalAppTheme.current == AppTheme.GLASS) {
        Modifier.glass(shape)
    } else {
        Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
)

/**
 * The title area of a photo grid. It moves with the top of [grid] and is only back when the grid is
 * at its start. Away from the start, scrolling up brings the [controls] back on their own, with
 * nothing behind them. While choosing items, [selection] keeps its buttons at the top.
 */
@Composable
fun HidingTitleBar(
    title: String,
    grid: LazyGridState?,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    controls: (@Composable () -> Unit)? = null,
    selection: SelectionTools? = null
) {
    var height by remember { mutableIntStateOf(0) }

    // Read while drawing, so scrolling moves the bar without recomposing it.
    fun offset(): Float {
        val first = grid?.layoutInfo?.visibleItemsInfo?.firstOrNull()
        return when {
            first == null -> 0f
            first.index == 0 -> first.offset.y.coerceIn(-height, 0).toFloat()
            else -> -height.toFloat()
        }
    }
    val gone by remember(grid) { derivedStateOf { height > 0 && offset() <= -height } }
    // Kept while the buttons animate away.
    var lastSelection by remember { mutableStateOf(selection) }
    if (selection != null) lastSelection = selection
    Column {
        StatusStrip()
        Box(Modifier.clipToBounds()) {
            Box(Modifier.onSizeChanged { height = it.height }.graphicsLayer { translationY = offset() }) {
                LargeTitleBar(title, navigationIcon, actions, controls)
            }
            if (controls != null) {
                androidx.compose.animation.AnimatedVisibility(
                    gone && grid?.lastScrolledBackward == true,
                    Modifier.align(Alignment.TopCenter),
                    enter = slideInVertically(tween(MOTION_MS)) { -it } + fadeIn(tween(MOTION_MS)),
                    exit = slideOutVertically(tween(MOTION_MS)) { -it } + fadeOut(tween(MOTION_MS))
                ) {
                    Box(Modifier.padding(vertical = 8.dp)) {
                        CompositionLocalProvider(LocalFloatingControls provides true, content = controls)
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                selection != null,
                Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(MOTION_MS)) + slideInVertically(tween(MOTION_MS)) { -it / 2 },
                exit = fadeOut(tween(MOTION_MS)) + slideOutVertically(tween(MOTION_MS)) { -it / 2 }
            ) {
                lastSelection?.let { SelectionRow(it, title.takeIf { gone }) }
            }
        }
    }
}

/** What can be done with the choice as a whole. */
class SelectionTools(
    val allSelected: Boolean,
    val onClose: () -> Unit,
    val onSelectAll: () -> Unit,
    val onClear: () -> Unit
)

/** Close, how many (once the big title has scrolled off) and select all, floating over the photos. */
@Composable
private fun SelectionRow(tools: SelectionTools, count: String?) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(BUTTON_ROW_HEIGHT).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).floating(CircleShape).clickable(role = Role.Button, onClick = tools.onClose),
            Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
        }
        if (count != null) {
            Text(
                count,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                modifier = Modifier.floating(CircleShape).padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        val fill = LocalAccentBrush.current
        Row(
            Modifier
                .height(44.dp)
                .floating(CircleShape)
                .then(if (tools.allSelected) Modifier.background(fill) else Modifier)
                .toggleable(tools.allSelected, role = Role.Checkbox) {
                    if (it) tools.onSelectAll() else tools.onClear()
                }
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val content = if (tools.allSelected) colors.onPrimary else colors.onSurface
            Icon(Icons.Rounded.DoneAll, contentDescription = null, Modifier.size(20.dp), tint = content)
            Text(
                stringResource(R.string.action_select_all),
                style = MaterialTheme.typography.labelLarge,
                color = content
            )
        }
    }
}

data class BarAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * The actions for what is chosen, in a capsule floating over the photos. A single action is one
 * wide button.
 */
@Composable
fun ActionBar(actions: List<BarAction>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        Alignment.Center
    ) {
        val single = actions.singleOrNull()
        if (single != null) {
            Button(
                onClick = single.onClick,
                enabled = single.enabled,
                // Solid behind the faded disabled colour, so photos don't show through it.
                modifier = Modifier.widthIn(max = BAR_WIDTH).fillMaxWidth().floating(CircleShape).height(56.dp)
            ) {
                Icon(single.icon, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(single.label, style = MaterialTheme.typography.titleMedium)
            }
            return@Box
        }
        Row(Modifier.widthIn(max = BAR_WIDTH).fillMaxWidth().bar().padding(6.dp)) {
            actions.forEach { action ->
                val tint = if (action.destructive) colors.error else colors.onSurface
                Column(
                    Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(action.icon, contentDescription = null, tint = tint)
                    Text(action.label, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

private val BAR_WIDTH = 480.dp
private const val DISABLED_ALPHA = 0.38f
