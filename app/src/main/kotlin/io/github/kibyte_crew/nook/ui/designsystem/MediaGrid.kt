package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.File
import java.time.LocalDate

/**
 * Square thumbnail grid shared by Gallery, AlbumDetail and Trash. Long-press enters selection;
 * a two-finger pinch changes [columns] through [onColumnsChange].
 */
@Composable
fun MediaGrid(
    items: LazyPagingItems<GridEntry>,
    columns: Int,
    selection: Set<ItemId>,
    thumbnailFor: (ItemId) -> File,
    onClick: (GridItem, Int) -> Unit,
    onLongClick: (GridItem) -> Unit,
    modifier: Modifier = Modifier,
    onColumnsChange: ((Int) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
    showBackupBadge: Boolean = true,
    caption: ((GridItem) -> String?)? = null,
    scrollLabel: ((GridItem) -> String?)? = null,
    header: (@Composable () -> Unit)? = null,
    added: Set<ItemId> = emptySet(),
    /** Lets a long press be dragged on to choose a range. */
    dragSelect: SelectionState? = null
) {
    val zoom = rememberPinchColumns(columns)
    zoom.ground = MaterialTheme.colorScheme.surface
    val persist by rememberUpdatedState(onColumnsChange)
    // Fixed grids (no [onColumnsChange]) use [columns] as given.
    val shownColumns = if (onColumnsChange != null) zoom.columns else columns
    val pinch = if (onColumnsChange != null) zoom.detector { { persist?.invoke(it) } } else Modifier
    val behind = rememberGlassSource()
    Box(modifier.then(pinch).clipToBounds()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(shownColumns),
            state = state,
            modifier = Modifier.fillMaxSize().glassSource(behind).then(zoom.scaling).dragSelect(state, dragSelect) {
                val index = it - if (header != null) 1 else 0
                (index.takeIf { i -> i in 0 until items.itemCount }?.let(items::peek) as? GridEntry.Cell)
                    ?.item?.id?.takeIf { id -> id !in added }
            },
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
            items(
                count = items.itemCount,
                // Lets scrolled-off cells be reused by cells of the same kind.
                contentType = { index -> if (items.peek(index) is GridEntry.Day) "day" else "cell" },
                key = items.itemKey { entry ->
                    when (entry) {
                        is GridEntry.Cell -> entry.item.id.value
                        is GridEntry.Day -> "day-${entry.epochDay}"
                    }
                },
                span = { index ->
                    GridItemSpan(if (items.peek(index) is GridEntry.Day) maxLineSpan else 1)
                }
            ) { index ->
                // Cells glide to new places after a delete or restore; a pinch has its own movement.
                Box(
                    Modifier.animateItem(
                        fadeInSpec = tween(MOTION_MS),
                        placementSpec = if (zoom.pinching) null else tween(MOTION_MS),
                        fadeOutSpec = tween(MOTION_MS)
                    )
                ) {
                    when (val entry = items[index]) {
                        null -> Box(Modifier.aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceVariant))
                        is GridEntry.Day -> DayHeading(entry.epochDay)
                        is GridEntry.Cell -> {
                            val item = entry.item
                            ThumbnailCell(
                                item = item,
                                file = thumbnailFor(item.id),
                                selected = item.id in selection,
                                selectionMode = selection.isNotEmpty(),
                                showBackupBadge = showBackupBadge,
                                caption = caption?.invoke(item),
                                compact = shownColumns > COMPACT_ABOVE,
                                added = item.id in added,
                                onClick = { onClick(item, index) },
                                onLongClick = { onLongClick(item) },
                                // The grid handles the press itself when it can be dragged.
                                holds = dragSelect == null
                            )
                        }
                    }
                }
            }
        }
        zoom.OldLayout()
        CompositionLocalProvider(LocalGlassSource provides behind) {
            ScrollTools(state, contentPadding.calculateBottomPadding()) { index ->
                // The nearest photo at or after this place; a heading has no label of its own.
                val from = (index - if (header != null) 1 else 0).coerceAtLeast(0)
                val cell = (from until minOf(from + 2, items.itemCount)).firstNotNullOfOrNull {
                    items.peek(it) as? GridEntry.Cell
                }
                cell?.let { scrollLabel?.invoke(it.item) }
            }
        }
    }
}

@Composable
private fun DayHeading(epochDay: Long) {
    val today = LocalDate.now()
    val date = LocalDate.ofEpochDay(epochDay)
    val label = when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> Format.day(date, today)
    }
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() }.padding(start = 16.dp, top = 20.dp, bottom = 10.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThumbnailCell(
    item: GridItem,
    file: File,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showBackupBadge: Boolean = true,
    caption: String? = null,
    compact: Boolean = false,
    added: Boolean = false,
    holds: Boolean = true
) {
    val kindLabel = stringResource(if (item.kind == ItemKind.VIDEO) R.string.cd_video else R.string.cd_photo)
    val context = LocalContext.current
    // The decode size is stated, not measured, so a resized cell picks up a sharper copy. The old
    // one stays on screen while it loads.
    val censored = LocalCensored.current
    val cacheKey = if (censored) censoredCacheKey(item.id) else thumbnailCacheKey(item.id)
    val request = remember(file, compact, censored) {
        ImageRequest.Builder(context)
            .data(file)
            .size(if (compact) COMPACT_PIXELS else FULL_PIXELS)
            .censor(censored)
            .crossfade(MOTION_MS)
            .memoryCacheKey(cacheKey)
            .placeholderMemoryCacheKey(cacheKey)
            .build()
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics {
                contentDescription = kindLabel
                this.selected = selected
                // Still there for screen readers when the grid does the holding.
                if (!holds && !added) {
                    this.onLongClick {
                        onLongClick()
                        true
                    }
                }
            }
            .combinedClickable(enabled = !added, onClick = onClick, onLongClick = onLongClick.takeIf { holds })
    ) {
        var failed by remember(file) { mutableStateOf(false) }
        val chosenInset = if (compact) 3.dp else 6.dp
        val chosenCorner = if (compact) 10.dp else 18.dp
        val inset by animateDpAsState(if (selected) chosenInset else 0.dp, tween(MOTION_MS), label = "inset")
        val corner by animateDpAsState(if (selected) chosenCorner else 0.dp, tween(MOTION_MS), label = "corner")
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().itemTransition(
                item.id
            ).padding(inset).clip(RoundedCornerShape(corner)).censor(censored),
            onError = { failed = true }
        )
        // An accent ring and a light shade mark what is chosen.
        AnimatedVisibility(selected, Modifier.matchParentSize(), enter = fadeIn(), exit = fadeOut()) {
            val shape = RoundedCornerShape(chosenCorner)
            Box(
                Modifier
                    .padding(chosenInset)
                    .border(2.5.dp, LocalAccentBrush.current, shape)
                    .background(Color.Black.copy(alpha = SELECTED_SCRIM), shape)
            )
        }
        if (failed) {
            Icon(Icons.Outlined.BrokenImage, null, Modifier.align(Alignment.Center), MaterialTheme.colorScheme.outline)
        }
        // Tiny cells have no room for the length.
        if (!compact && item.kind == ItemKind.VIDEO && item.durationMs != null) {
            Text(
                Format.duration(item.durationMs!!),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        if (caption != null) {
            Text(
                caption,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        if (showBackupBadge) StatusBadge(item, Modifier.align(Alignment.TopEnd).padding(4.dp))
        // Same treatment as an album tile that already holds the item: dimmed, with a white tick.
        if (added) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = ADDED_SCRIM)))
            Icon(
                Icons.Rounded.Check,
                contentDescription = stringResource(R.string.album_already_added),
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(if (compact) 22.dp else 36.dp)
            )
        }
        AnimatedVisibility(
            selectionMode && !added,
            Modifier.align(Alignment.TopStart),
            enter = fadeIn(tween(MOTION_MS)) + scaleIn(tween(MOTION_MS)),
            exit = fadeOut(tween(MOTION_MS)) + scaleOut(tween(MOTION_MS))
        ) { SelectionTick(selected, compact) }
    }
}

/** The circle in a cell's corner; it fills and the tick pops in when it is chosen. */
@Composable
private fun SelectionTick(selected: Boolean, compact: Boolean) {
    val size = if (compact) 18.dp else 24.dp
    AnimatedContent(
        selected,
        modifier = Modifier.padding(if (compact) 5.dp else 10.dp),
        transitionSpec = {
            (fadeIn(tween(MOTION_MS)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), 0.5f))
                .togetherWith(fadeOut(tween(MOTION_MS)))
        },
        label = "tick"
    ) { chosen ->
        if (chosen) {
            Box(Modifier.size(size).clip(CircleShape).background(LocalAccentBrush.current), Alignment.Center) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(size * 0.7f)
                )
            }
        } else {
            Box(
                Modifier
                    .size(size)
                    .background(Color.Black.copy(alpha = 0.22f), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
            )
        }
    }
}

/**
 * Compression that is still to happen, and where an item stands with backup while that is on.
 * Nothing once it is safely in Drive.
 */
@Composable
fun StatusBadge(item: GridItem, modifier: Modifier = Modifier) {
    val waiting = !item.processingState.isTerminal
    if (!waiting && !LocalBackupBadges.current) return
    val icon = when {
        waiting -> Icons.Outlined.HourglassEmpty
        item.backupState == BackupState.BACKED_UP -> null
        item.backupState == BackupState.FAILED -> Icons.Outlined.SyncProblem
        else -> Icons.Outlined.CloudUpload
    } ?: return
    Icon(
        icon,
        contentDescription = stringResource(
            when {
                waiting -> R.string.processing_waiting
                icon == Icons.Outlined.SyncProblem -> R.string.backup_none
                else -> R.string.backup_pending
            }
        ),
        tint = if (icon == Icons.Outlined.SyncProblem) WarningAmber else Color.White,
        modifier = modifier.size(18.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape).padding(2.dp)
    )
}

/** Whether grids mark what isn't backed up yet. */
val LocalBackupBadges = staticCompositionLocalOf { false }

private const val COMPACT_ABOVE = 5
private const val ADDED_SCRIM = 0.6f
private const val SELECTED_SCRIM = 0.16f
private const val COMPACT_PIXELS = 256
private const val FULL_PIXELS = 512
