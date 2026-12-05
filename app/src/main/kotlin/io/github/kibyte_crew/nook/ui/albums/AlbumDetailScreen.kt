package io.github.kibyte_crew.nook.ui.albums

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.compress.CompressSheets
import io.github.kibyte_crew.nook.ui.compress.CompressViewModel
import io.github.kibyte_crew.nook.ui.designsystem.ActionBar
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.SelectAllToggle
import io.github.kibyte_crew.nook.ui.designsystem.rememberHidingHeader
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState

private enum class AlbumDialog { NONE, RENAME, DELETE, REMOVE }

/** One album. Removing or deleting here never deletes photos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    onBack: () -> Unit,
    onOpenItem: (ItemId) -> Unit,
    onAddItems: () -> Unit,
    viewModel: AlbumDetailViewModel = hiltViewModel()
) {
    val album by viewModel.album.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val selection = rememberSelectionState()
    var dialog by rememberSaveable { mutableStateOf(AlbumDialog.NONE) }

    BackHandler(enabled = selection.active) { selection.clear() }

    val header = rememberHidingHeader()

    val compress: CompressViewModel = hiltViewModel()
    CompressSheets(compress)

    Scaffold(
        modifier = Modifier.nestedScroll(header.connection),
        topBar = {
            HidingTitleBar(
                title = if (selection.active) {
                    pluralStringResource(R.plurals.selected_count, selection.count, selection.count)
                } else {
                    album?.name.orEmpty()
                },
                header = header,
                pinned = selection.active,
                navigationIcon = {
                    if (selection.active) {
                        SelectAllToggle(
                            allSelected = selection.isFull(items.itemCount),
                            onSelectAll = { viewModel.selectAll(selection::selectAll) },
                            onClear = selection::clear
                        )
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (!selection.active) {
                        IconButton(onClick = onAddItems) {
                            Icon(Icons.Outlined.AddPhotoAlternate, stringResource(R.string.album_add_items))
                        }
                        IconButton(onClick = { dialog = AlbumDialog.RENAME }) {
                            Icon(Icons.Outlined.Edit, stringResource(R.string.album_rename))
                        }
                        IconButton(onClick = { dialog = AlbumDialog.DELETE }) {
                            Icon(Icons.Outlined.Delete, stringResource(R.string.album_delete))
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selection.active) {
                ActionBar(
                    listOf(
                        BarAction(Icons.Outlined.Compress, stringResource(R.string.compress_action)) {
                            compress.ask(selection.ids.toList())
                            selection.clear()
                        },
                        BarAction(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.album_remove_items)) {
                            dialog = AlbumDialog.REMOVE
                        }
                    )
                )
            }
        }
    ) { padding ->
        val top = padding.calculateTopPadding()
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            if (items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
                EmptyState(
                    modifier = Modifier.padding(top = top),
                    icon = Icons.Outlined.PhotoAlbum,
                    message = stringResource(R.string.album_empty),
                    actionLabel = stringResource(R.string.album_add_items),
                    onAction = onAddItems
                )
            } else {
                MediaGrid(
                    items = items,
                    columns = columns,
                    selection = selection.ids,
                    thumbnailFor = viewModel::thumbnailFile,
                    onClick = { item, _ -> if (selection.active) selection.toggle(item.id) else onOpenItem(item.id) },
                    onLongClick = { selection.toggle(it.id) },
                    onColumnsChange = viewModel::setColumns,
                    contentPadding = PaddingValues(top = top)
                )
            }
        }
    }

    val close = { dialog = AlbumDialog.NONE }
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
    }
}
