package io.github.kibyte_crew.nook.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.albums.AlbumNameSheet
import io.github.kibyte_crew.nook.ui.albums.AlbumPickerSheet
import io.github.kibyte_crew.nook.ui.compress.CompressSheets
import io.github.kibyte_crew.nook.ui.compress.CompressViewModel
import io.github.kibyte_crew.nook.ui.designsystem.ActionBar
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.SelectAllToggle
import io.github.kibyte_crew.nook.ui.designsystem.rememberHidingHeader
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private enum class GalleryDialog { NONE, PICK_ALBUM, NEW_ALBUM, CONFIRM_TRASH }

/**
 * The main grid. With [addToAlbumId] set it becomes the "pick items for this album"
 * screen: every tap toggles selection and [onDone] returns to the album.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    onOpenItem: (ItemId) -> Unit,
    addToAlbumId: String? = null,
    onDone: () -> Unit = {},
    onSelectionActive: (Boolean) -> Unit = {},
    onImport: (() -> Unit)? = null,
    viewModel: GalleryViewModel = hiltViewModel()
) {
    val picking = addToAlbumId != null
    val items = viewModel.items.collectAsLazyPagingItems()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    var sorting by rememberSaveable { mutableStateOf(false) }
    var showingActivity by rememberSaveable { mutableStateOf(false) }
    val activity by viewModel.activity.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val selection = rememberSelectionState()
    var dialog by rememberSaveable { mutableStateOf(GalleryDialog.NONE) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val openPicker = onImport.takeUnless { picking }

    // Items the album already holds can't be picked again.
    val alreadyIn by remember(addToAlbumId) { addToAlbumId?.let(viewModel::observeAlbumItems) ?: flowOf(emptySet()) }
        .collectAsStateWithLifecycle(emptySet())
    val selectAll = { viewModel.selectAll { all -> selection.selectAll(all.filterNot { it in alreadyIn }) } }

    BackHandler(enabled = selection.active && !picking) { selection.clear() }

    fun reportAdded(count: Int) {
        selection.clear()
        scope.launch { snackbar.showSnackbar(resources.getQuantityString(R.plurals.album_items_added, count, count)) }
    }

    LaunchedEffect(selection.active) { onSelectionActive(selection.active) }
    val header = rememberHidingHeader()

    val compress: CompressViewModel = hiltViewModel()
    CompressSheets(compress)

    Scaffold(
        modifier = Modifier.nestedScroll(header.connection),
        snackbarHost = {
            SnackbarHost(snackbar, Modifier.padding(bottom = if (selection.active) 0.dp else LocalTabBarInset.current))
        },
        topBar = {
            val total by viewModel.total.collectAsStateWithLifecycle()
            HidingTitleBar(
                title = when {
                    selection.active -> pluralStringResource(R.plurals.selected_count, selection.count, selection.count)
                    picking -> stringResource(R.string.gallery_pick_title)
                    else -> stringResource(R.string.gallery_title)
                },
                header = header,
                pinned = selection.active,
                navigationIcon = {
                    if (selection.active) {
                        SelectAllToggle(
                            allSelected = selection.isFull(total - alreadyIn.size),
                            onSelectAll = selectAll,
                            onClear = selection::clear
                        )
                    } else if (picking) {
                        IconButton(onClick = onDone) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    }
                },
                actions = {
                    if (picking) {
                        if (!selection.active) {
                            IconButton(onClick = selectAll) {
                                Icon(Icons.Outlined.SelectAll, stringResource(R.string.action_select_all))
                            }
                        }
                    }
                },
                controls = if (picking || selection.active) {
                    null
                } else {
                    {
                        ViewControls(view, viewModel::setView, onPickSort = { sorting = true }) {
                            if (busy) ActivityButton(activity, onClick = { showingActivity = true })
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (picking) {
                ActionBar(
                    listOf(
                        BarAction(
                            Icons.Outlined.Check,
                            stringResource(R.string.action_add_to_album),
                            enabled = selection.active
                        ) { viewModel.addToAlbum(AlbumId(addToAlbumId!!), selection.ids) { onDone() } }
                    )
                )
            } else if (selection.active) {
                ActionBar(
                    listOf(
                        BarAction(Icons.Outlined.LibraryAdd, stringResource(R.string.action_add_to_album)) {
                            dialog = GalleryDialog.PICK_ALBUM
                        },
                        BarAction(Icons.Outlined.Compress, stringResource(R.string.compress_action)) {
                            compress.ask(selection.ids.toList())
                            selection.clear()
                        },
                        BarAction(Icons.Outlined.Delete, stringResource(R.string.action_delete)) {
                            dialog = GalleryDialog.CONFIRM_TRASH
                        }
                    )
                )
            }
        }
    ) { padding ->
        // With no action bar the grid runs to the bottom edge, behind the floating tab bar.
        val actionBar = picking || selection.active
        val bottom = if (actionBar) padding.calculateBottomPadding() else 0.dp
        val underBar = if (actionBar) 0.dp else LocalTabBarInset.current
        val top = padding.calculateTopPadding()
        Box(Modifier.fillMaxSize().padding(bottom = bottom)) {
            if (items.itemCount == 0 &&
                items.loadState.refresh is LoadState.NotLoading &&
                view.filter != GalleryFilter.ALL
            ) {
                EmptyState(
                    modifier = Modifier.padding(top = top),
                    icon = Icons.Outlined.PhotoLibrary,
                    message = stringResource(
                        if (view.filter ==
                            GalleryFilter.VIDEOS
                        ) {
                            R.string.filter_no_videos
                        } else {
                            R.string.filter_no_photos
                        }
                    ),
                    actionLabel = stringResource(R.string.filter_show_all),
                    onAction = { viewModel.setView(view.copy(filter = GalleryFilter.ALL)) }
                )
            } else if (items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
                EmptyState(
                    modifier = Modifier.padding(top = top),
                    icon = Icons.Outlined.PhotoLibrary,
                    message = stringResource(R.string.gallery_empty),
                    actionLabel = openPicker?.let { stringResource(R.string.action_import) },
                    onAction = openPicker
                )
            } else {
                // A new order or filter starts again from the top.
                key(view) {
                    MediaGrid(
                        items = items,
                        columns = columns,
                        selection = selection.ids,
                        added = alreadyIn,
                        thumbnailFor = viewModel::thumbnailFile,
                        onClick = { item, _ ->
                            if (selection.active || picking) selection.toggle(item.id) else onOpenItem(item.id)
                        },
                        onLongClick = { selection.toggle(it.id) },
                        onColumnsChange = viewModel::setColumns,
                        caption = if (view.sort == GallerySort.SIZE) {
                            { Format.bytes(it.sizeBytes) }
                        } else {
                            null
                        },
                        contentPadding = PaddingValues(top = top, bottom = underBar)
                    )
                }
            }
        }
    }

    if (showingActivity) {
        ActivitySheet(activity, onDismiss = { showingActivity = false })
    }
    if (sorting) {
        SortSheet(view, viewModel::setView, onDismiss = { sorting = false })
    }

    when (dialog) {
        GalleryDialog.NONE -> Unit
        GalleryDialog.PICK_ALBUM -> AlbumPickerSheet(
            albums = albums,
            thumbnailFile = viewModel::thumbnailFile,
            onPick = { album ->
                dialog = GalleryDialog.NONE
                viewModel.addToAlbum(album, selection.ids, ::reportAdded)
            },
            onNewAlbum = { dialog = GalleryDialog.NEW_ALBUM },
            onDismiss = { dialog = GalleryDialog.NONE }
        )
        GalleryDialog.NEW_ALBUM -> AlbumNameSheet(
            title = stringResource(R.string.album_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name ->
                dialog = GalleryDialog.NONE
                viewModel.createAlbumWith(name, selection.ids, ::reportAdded)
            },
            onDismiss = { dialog = GalleryDialog.NONE }
        )
        GalleryDialog.CONFIRM_TRASH -> ConfirmSheet(
            title = pluralStringResource(R.plurals.trash_confirm_title, selection.count, selection.count),
            text = stringResource(R.string.trash_confirm_body),
            confirmLabel = stringResource(R.string.action_move_to_trash),
            destructive = true,
            onConfirm = {
                dialog = GalleryDialog.NONE
                viewModel.trash(selection.ids)
                selection.clear()
            },
            onDismiss = { dialog = GalleryDialog.NONE }
        )
    }
}
