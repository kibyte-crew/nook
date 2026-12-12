package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import java.io.File

private const val HEADER_SCALE = 1.2f
private const val TITLE_SP = 36f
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
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (painted) Modifier.background(Volt.Background) else Modifier)
        ) {
            // The title on the left, with the buttons on its row.
            Row(
                Modifier.fillMaxWidth().heightIn(min = BUTTON_ROW_HEIGHT).padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationIcon()
                AnimatedContent(
                    title,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 6.dp).rise(),
                    transitionSpec = { fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)) },
                    label = "title"
                ) { shown ->
                    VoltHeading(
                        shown,
                        Modifier.semantics { heading() },
                        size = (TITLE_SP * HEADER_SCALE).sp,
                        maxLines = 1
                    )
                }
                actions()
            }
            if (controls != null) {
                Box(Modifier.fillMaxWidth(), Alignment.Center) { controls() }
            }
        }
    }
}

/** Keeps content that scrolls from running under the clock and icons. */
@Composable
fun StatusStrip() {
    Spacer(Modifier.fillMaxWidth().background(Volt.Background).windowInsetsTopHeight(WindowInsets.statusBars))
}

/** The look of anything that floats over photos: a solid raised surface. */
@Composable
fun Modifier.floating(shape: Shape): Modifier = lift().then(
    Modifier.clip(shape).background(Volt.Surface)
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
    // Any of the header is off screen. Pinned from there, so it joins the returning header rather than flickering.
    val scrolledAway by remember(grid) { derivedStateOf { height > 0 && offset() < 0f } }
    // Kept while the buttons animate away.
    var lastSelection by remember { mutableStateOf(selection) }
    if (selection != null) lastSelection = selection
    // The controls are drawn once, below. Here is only the room they take, so they can scroll away with
    // the header and come back pinned to the top without a second copy.
    var controlsHeight by remember { mutableIntStateOf(0) }
    val controlsDp = with(LocalDensity.current) { controlsHeight.toDp() }
    val pinned = scrolledAway && grid?.lastScrolledBackward == true
    val topGap = with(LocalDensity.current) { PINNED_GAP.toPx() }
    val pin by animateFloatAsState(
        if (pinned) topGap else -controlsHeight.toFloat(),
        tween(MOTION_MS),
        label = "pin"
    )
    Column {
        StatusStrip()
        Box(Modifier.clipToBounds()) {
            Box(Modifier.onSizeChanged { height = it.height }.graphicsLayer { translationY = offset() }) {
                LargeTitleBar(title, navigationIcon, actions, controls?.let { { Spacer(Modifier.height(controlsDp)) } })
            }
            if (controls != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { controlsHeight = it.height }
                        .graphicsLayer {
                            // Where it sits in the header, unless the pin holds it lower down the screen.
                            translationY = maxOf(height - controlsHeight + offset(), pin)
                        }
                        .padding(bottom = PINNED_GAP),
                    Alignment.Center
                ) { controls() }
            }
            androidx.compose.animation.AnimatedVisibility(
                selection != null,
                Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(MOTION_MS)) + slideInVertically(tween(MOTION_MS)) { -it / 2 },
                exit = fadeOut(tween(MOTION_MS)) + slideOutVertically(tween(MOTION_MS)) { -it / 2 }
            ) {
                lastSelection?.let { SelectionRow(it) }
            }
        }
    }
}

/** The gap between the pinned controls and the top, and below them in the header. */
private val PINNED_GAP = 8.dp

/** What can be done with the choice as a whole. */
class SelectionTools(
    val allSelected: Boolean,
    val onClose: () -> Unit,
    val onSelectAll: () -> Unit,
    val onClear: () -> Unit
)

/** Back and select all, floating over the photos. */
@Composable
private fun SelectionRow(tools: SelectionTools) {
    Row(
        // Opaque, so the title of the header underneath does not show through.
        Modifier.fillMaxWidth().background(Volt.Background).height(BUTTON_ROW_HEIGHT).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).floating(CircleShape).clickable(role = Role.Button, onClick = tools.onClose),
            Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_cancel))
        }
        Spacer(Modifier.weight(1f))
        val fill = accentBrush()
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
            val content = if (tools.allSelected) Color.Black else Volt.Text
            Icon(Icons.Rounded.DoneAll, contentDescription = null, Modifier.size(20.dp), tint = content)
            VoltLabel(stringResource(R.string.action_select_all), color = content, size = 12.sp)
        }
    }
}

data class BarAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    /** Its icon takes the accent; only the viewer's bars draw this and [iconScale]. */
    val highlighted: Boolean = false,
    val iconScale: () -> Float = { 1f },
    val onClick: () -> Unit
)

/**
 * The actions for what is chosen, in a panel at the foot of the screen. A single action is one wide
 * button.
 */
@Composable
fun ActionBar(actions: List<BarAction>, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        Alignment.Center
    ) {
        val single = actions.singleOrNull()
        if (single != null) {
            VoltButton(
                single.label,
                single.onClick,
                Modifier.widthIn(max = BAR_WIDTH).fillMaxWidth(),
                icon = single.icon,
                enabled = single.enabled,
                destructive = single.destructive
            )
            return@Box
        }
        ActionRow(
            actions,
            Modifier.widthIn(max = BAR_WIDTH).fillMaxWidth().trayPanel()
        )
    }
}

@Composable
private fun ActionRow(actions: List<BarAction>, modifier: Modifier, more: List<BarAction> = emptyList()) {
    Row(modifier.padding(6.dp)) {
        actions.forEach { ActionTile(it, Modifier.weight(1f)) }
        if (more.isNotEmpty()) MoreTile(more, Modifier.weight(1f))
    }
}

@Composable
private fun ActionTile(action: BarAction, modifier: Modifier) {
    val tint = if (action.destructive) Volt.Destructive else Volt.Text
    Column(
        modifier
            .clip(RoundedCornerShape(ACTION_RADIUS))
            .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
            .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(action.icon, contentDescription = null, tint = tint)
        VoltLabel(action.label, color = tint, size = 11.sp)
    }
}

/** The actions there isn't room for, in a menu above their button. */
@Composable
private fun MoreTile(actions: List<BarAction>, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        val more = BarAction(Icons.Outlined.MoreHoriz, stringResource(R.string.action_more)) { open = true }
        ActionTile(more, Modifier.fillMaxWidth())
        if (open) {
            MenuPanel(onDismiss = { open = false }, themedMenuColors(), upward = true) {
                actions.forEach { action ->
                    MenuRow(action.icon, action.label, destructive = action.destructive) {
                        open = false
                        action.onClick()
                    }
                }
            }
        }
    }
}

/**
 * What is chosen, at the foot of the screen: a row of thumbnails, how many, and the [actions]. Used by
 * the library, albums and Trash.
 */
@Composable
fun SelectionTray(
    ids: List<ItemId>,
    thumbnailFor: (ItemId) -> File,
    actions: List<BarAction>,
    modifier: Modifier = Modifier,
    more: List<BarAction> = emptyList()
) {
    Column(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .trayPanel()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ids, key = { it.value }) { id ->
                    VaultThumbnail(id, thumbnailFor(id), Modifier.size(THUMB_SIZE))
                }
            }
            VoltHeading(ids.size.toString(), size = 40.sp, color = MaterialTheme.colorScheme.primary)
        }
        ActionRow(actions, Modifier.fillMaxWidth(), more)
    }
}

private val THUMB_SIZE = 44.dp

/** The corners of an action inside a tray: the tray's, less the room around it. */
private val ACTION_RADIUS = 22.dp
private val BAR_WIDTH = 480.dp
private const val DISABLED_ALPHA = 0.38f
