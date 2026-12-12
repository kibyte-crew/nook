package io.github.kibyte_crew.nook.ui.albums

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.compress.CompressSheets
import io.github.kibyte_crew.nook.ui.compress.CompressViewModel
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.MenuPanel
import io.github.kibyte_crew.nook.ui.designsystem.MenuRow
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTools
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTray
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import io.github.kibyte_crew.nook.ui.designsystem.themedMenuColors
import io.github.kibyte_crew.nook.ui.gallery.SortButton
import io.github.kibyte_crew.nook.ui.share.rememberSendOut

private enum class AlbumDialog { NONE, RENAME, DELETE, REMOVE, MOVE, MOVE_NEW }

/** One album. Removing or deleting here never deletes photos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    onBack: () -> Unit,
    onOpenItem: (ItemId) -> Unit,
    onAddItems: () -> Unit,
    onSlideshow: () -> Unit,
    viewModel: AlbumDetailViewModel = hiltViewModel()
) {
    val album by viewModel.album.collectAsStateWithLifecycle()
    val model by viewModel.items.collectAsStateWithLifecycle()
    val count = model?.count ?: 0
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val selection = rememberSelectionState()
    val shut by viewModel.shut.collectAsStateWithLifecycle()
    val unlock = rememberAlbumPrompt()
    val send = rememberSendOut(onStarted = selection::clear)
    val context = LocalContext.current
    val coverSet = stringResource(R.string.album_cover_set)
    // Left Nook and came back: what was chosen is hidden again.
    var dialog by rememberSaveable { mutableStateOf(AlbumDialog.NONE) }
    LaunchedEffect(shut) {
        if (shut) {
            selection.clear()
            dialog = AlbumDialog.NONE
        }
    }

    BackHandler(enabled = selection.active) { selection.clear() }

    val grid = rememberLazyGridState()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    var sorting by rememberSaveable { mutableStateOf(false) }

    val compress: CompressViewModel = hiltViewModel()
    CompressSheets(compress)

    Scaffold(
        topBar = {
            run {
                HidingTitleBar(
                    title = if (selection.active) {
                        stringResource(R.string.select_title)
                    } else {
                        album?.name.orEmpty()
                    },
                    grid = grid.takeIf { count > 0 },
                    selection = if (selection.active) {
                        SelectionTools(
                            allSelected = selection.isFull(count),
                            onClose = selection::clear,
                            onSelectAll = { viewModel.selectAll(selection::selectAll) },
                            onClear = selection::clear
                        )
                    } else {
                        null
                    },
                    navigationIcon = {
                        if (!selection.active) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                            }
                        }
                    },
                    // An empty album asks for items in its own message, so the header has nothing to add.
                    controls = if (selection.active || shut || count == 0) {
                        null
                    } else {
                        {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VoltButton(
                                    stringResource(R.string.slideshow),
                                    onSlideshow,
                                    icon = Icons.Outlined.Slideshow
                                )
                                VoltButton(
                                    stringResource(R.string.album_add_items),
                                    onAddItems,
                                    icon = Icons.Outlined.AddPhotoAlternate
                                )
                            }
                        }
                    },
                    actions = {
                        if (!selection.active && !shut) {
                            if (count > 0) SortButton(stringResource(sort.label()), { sorting = true })
                            AlbumMenu(
                                locked = album?.locked == true,
                                canLock = viewModel.canLock,
                                hasCover = album?.coverItemId != null,
                                pinned = album?.pinned == true,
                                onPin = { viewModel.setPinned(album?.pinned != true) },
                                onRename = { dialog = AlbumDialog.RENAME },
                                onLock = {
                                    val lock = album?.locked != true
                                    // Asked either way: to prove it works, and to guard taking it off.
                                    unlock(viewModel.id) { viewModel.setLocked(lock) }
                                },
                                onResetCover = { viewModel.setCover(null) },
                                onSaveAll = { viewModel.selectAll { send.save(it.toSet()) } }.takeIf { count > 0 },
                                onDelete = { dialog = AlbumDialog.DELETE }
                            )
                        }
                    }
                )
            }
        },
        bottomBar = {
            run {
                RisingBar(selection.active) {
                    SelectionTray(
                        selection.ids.toList(),
                        viewModel::thumbnailFile,
                        listOf(
                            BarAction(Icons.Outlined.Share, stringResource(R.string.viewer_share)) {
                                send.share(selection.ids)
                            },
                            BarAction(Icons.Outlined.FileDownload, stringResource(R.string.viewer_save)) {
                                send.save(selection.ids)
                            },
                            BarAction(
                                Icons.AutoMirrored.Outlined.DriveFileMove,
                                stringResource(R.string.action_move)
                            ) {
                                dialog = AlbumDialog.MOVE
                            },
                            BarAction(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.action_remove)) {
                                dialog = AlbumDialog.REMOVE
                            }
                        ),
                        more = listOfNotNull(
                            // A cover is one photo.
                            BarAction(Icons.Outlined.Wallpaper, stringResource(R.string.album_cover)) {
                                viewModel.setCover(selection.ids.single())
                                selection.clear()
                                Toast.makeText(context.applicationContext, coverSet, Toast.LENGTH_SHORT).show()
                            }.takeIf { selection.count == 1 },
                            BarAction(Icons.Outlined.Compress, stringResource(R.string.compress_action)) {
                                compress.ask(selection.ids.toList())
                                selection.clear()
                            }
                        )
                    )
                }
            }
        }
    ) { padding ->
        val top = padding.calculateTopPadding()
        val bottom = padding.calculateBottomPadding()
        Box(Modifier.fillMaxSize()) {
            if (shut) {
                EmptyState(
                    modifier = Modifier.padding(top = top),
                    icon = Icons.Outlined.Lock,
                    message = stringResource(R.string.album_locked),
                    actionLabel = stringResource(R.string.album_unlock),
                    onAction = { unlock(viewModel.id) {} }
                )
            } else if (model?.count == 0) {
                EmptyState(
                    modifier = Modifier.padding(top = top),
                    icon = Icons.Outlined.PhotoAlbum,
                    message = stringResource(R.string.album_empty),
                    actionLabel = stringResource(R.string.album_add_items),
                    onAction = onAddItems
                )
            } else {
                MediaGrid(
                    model = model ?: GridModel.Empty,
                    columns = columns,
                    selection = selection.ids,
                    state = grid,
                    thumbnailFor = viewModel::thumbnailFile,
                    onClick = { item -> if (selection.active) selection.toggle(item.id) else onOpenItem(item.id) },
                    onLongClick = { selection.toggle(it.id) },
                    dragSelect = selection,
                    onColumnsChange = viewModel::setColumns,
                    contentPadding = PaddingValues(top = top, bottom = bottom)
                )
            }
        }
    }

    if (sorting && !shut) AlbumSortScreen(sort, viewModel::setSort, onDismiss = { sorting = false })

    val close = { dialog = AlbumDialog.NONE }
    val resources = LocalResources.current
    val tellMoved = { moved: Int ->
        val message = resources.getQuantityString(R.plurals.album_items_moved, moved, moved)
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }
    when (dialog) {
        AlbumDialog.NONE -> Unit
        AlbumDialog.RENAME -> AlbumNameSheet(
            title = stringResource(R.string.album_rename),
            confirmLabel = stringResource(R.string.action_save),
            initialName = album?.name.orEmpty(),
            onConfirm = {
                close()
                viewModel.rename(it)
            },
            onDismiss = close
        )
        AlbumDialog.DELETE -> ConfirmSheet(
            title = stringResource(R.string.album_delete_title),
            text = stringResource(R.string.album_delete_body, album?.name.orEmpty()),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                close()
                viewModel.delete(onBack)
            },
            onDismiss = close
        )
        AlbumDialog.REMOVE -> ConfirmSheet(
            title = pluralStringResource(R.plurals.album_remove_title, selection.count, selection.count),
            text = stringResource(R.string.album_remove_body),
            confirmLabel = stringResource(R.string.action_remove),
            onConfirm = {
                close()
                viewModel.remove(selection.ids)
                selection.clear()
            },
            onDismiss = close
        )
        AlbumDialog.MOVE -> {
            val albums by viewModel.albums.collectAsStateWithLifecycle()
            AlbumPickerSheet(
                albums = albums.filter { it.album.id != viewModel.id },
                thumbnailFile = viewModel::thumbnailFile,
                onPick = {
                    close()
                    viewModel.move(it, selection.ids, tellMoved)
                    selection.clear()
                },
                onNewAlbum = { dialog = AlbumDialog.MOVE_NEW },
                onDismiss = close,
                title = stringResource(R.string.album_move_title)
            )
        }
        AlbumDialog.MOVE_NEW -> AlbumNameSheet(
            title = stringResource(R.string.album_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = {
                close()
                viewModel.createAndMove(it, selection.ids, tellMoved)
                selection.clear()
            },
            onDismiss = close
        )
    }
}

@Composable
private fun AlbumMenu(
    locked: Boolean,
    canLock: Boolean,
    hasCover: Boolean,
    pinned: Boolean,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onLock: () -> Unit,
    onResetCover: () -> Unit,
    onSaveAll: (() -> Unit)?,
    onDelete: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, stringResource(R.string.album_options))
        }
        if (open) {
            MenuPanel(onDismiss = { open = false }, themedMenuColors()) {
                fun then(action: () -> Unit): () -> Unit = {
                    open = false
                    action()
                }
                MenuRow(
                    Icons.Outlined.PushPin,
                    stringResource(if (pinned) R.string.album_unpin else R.string.album_pin),
                    onClick = then(onPin)
                )
                MenuRow(Icons.Outlined.Edit, stringResource(R.string.album_rename), onClick = then(onRename))
                if (onSaveAll != null) {
                    MenuRow(
                        Icons.Outlined.FileDownload,
                        stringResource(R.string.album_save_all),
                        onClick = then(onSaveAll)
                    )
                }
                if (canLock) {
                    MenuRow(
                        if (locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        stringResource(if (locked) R.string.album_unlock_remove else R.string.album_lock),
                        onClick = then(onLock)
                    )
                }
                if (hasCover) {
                    MenuRow(
                        Icons.Outlined.Wallpaper,
                        stringResource(R.string.album_cover_reset),
                        onClick = then(onResetCover)
                    )
                }
                MenuRow(
                    Icons.Outlined.Delete,
                    stringResource(R.string.album_delete),
                    destructive = true,
                    onClick = then(onDelete)
                )
            }
        }
    }
}
