package io.github.kibyte_crew.nook.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.PresentToAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.highlights.HighlightPeriod
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.albums.AlbumNameSheet
import io.github.kibyte_crew.nook.ui.albums.AlbumPickerSheet
import io.github.kibyte_crew.nook.ui.backup.DriveFullBanner
import io.github.kibyte_crew.nook.ui.collage.rememberCollageStarter
import io.github.kibyte_crew.nook.ui.compress.CompressSheets
import io.github.kibyte_crew.nook.ui.compress.CompressViewModel
import io.github.kibyte_crew.nook.ui.designsystem.ActionBar
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.LocalDestinationScope
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTools
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTray
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import io.github.kibyte_crew.nook.ui.share.LentBanner
import io.github.kibyte_crew.nook.ui.share.rememberLendOut
import io.github.kibyte_crew.nook.ui.share.rememberSendOut
import io.github.kibyte_crew.nook.ui.show.rememberShowStarter
import io.github.kibyte_crew.nook.ui.trash.LocalOfferUndo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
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
    onOpenBackup: () -> Unit = {},
    onOpenHighlight: (HighlightPeriod) -> Unit = {},
    /** Each value scrolls the library back to its start. */
    toTop: Flow<Unit> = emptyFlow(),
    viewModel: GalleryViewModel = hiltViewModel()
) {
    val picking = addToAlbumId != null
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
    val offerUndo = LocalOfferUndo.current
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
    // The grid on screen; the title follows it.
    var grid by remember { mutableStateOf<LazyGridState?>(null) }
    LaunchedEffect(toTop) { toTop.collect { grid?.animateScrollToItem(0) } }

    val compress: CompressViewModel = hiltViewModel()
    CompressSheets(compress)
    val send = rememberSendOut(onStarted = selection::clear)
    val lend = rememberLendOut(onStarted = selection::clear)
    val show = rememberShowStarter()
    val collage = rememberCollageStarter()

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbar, Modifier.padding(bottom = if (selection.active) 0.dp else LocalTabBarInset.current))
        },
        topBar = {
            run {
                val total by viewModel.total.collectAsStateWithLifecycle()
                HidingTitleBar(
                    title = when {
                        selection.active -> stringResource(R.string.select_title)
                        picking -> stringResource(R.string.gallery_pick_title)
                        else -> stringResource(R.string.gallery_title)
                    },
                    grid = grid,
                    selection = if (picking || selection.active) {
                        SelectionTools(
                            allSelected = selection.isFull(total - alreadyIn.size),
                            onClose = { if (picking) onDone() else selection.clear() },
                            onSelectAll = selectAll,
                            onClear = selection::clear
                        )
                    } else {
                        null
                    },
                    actions = {
                        if (!picking && !selection.active) {
                            CensorButton(LocalCensored.current, viewModel::setCensored)
                            Spacer(Modifier.width(8.dp))
                            SortButton(
                                order = stringResource(view.sort.label()),
                                onClick = { sorting = true },
                                hiddenFilter = view.filter.takeIf {
                                    it !in BAR_FILTERS
                                }?.let { stringResource(it.label()) }
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                    },
                    controls = if (picking || selection.active) {
                        null
                    } else {
                        {
                            ViewControls(view, viewModel::setView) {
                                AnimatedVisibility(
                                    busy,
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut() + scaleOut()
                                ) { ActivityButton(activity, onClick = { showingActivity = true }) }
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            run {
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
                } else {
                    RisingBar(selection.active) {
                        SelectionTray(
                            selection.ids.toList(),
                            viewModel::thumbnailFile,
                            listOf(
                                BarAction(Icons.Outlined.LibraryAdd, stringResource(R.string.viewer_album)) {
                                    dialog = GalleryDialog.PICK_ALBUM
                                },
                                BarAction(Icons.Outlined.Share, stringResource(R.string.viewer_share)) {
                                    send.share(selection.ids)
                                },
                                BarAction(Icons.Outlined.FileDownload, stringResource(R.string.viewer_save)) {
                                    send.save(selection.ids)
                                },
                                BarAction(
                                    Icons.Outlined.Delete,
                                    stringResource(R.string.action_delete),
                                    destructive = true
                                ) {
                                    dialog = GalleryDialog.CONFIRM_TRASH
                                }
                            ),
                            more = listOf(
                                BarAction(Icons.Outlined.Timer, stringResource(R.string.lend_action)) {
                                    lend(selection.ids)
                                },
                                BarAction(Icons.Outlined.Dashboard, stringResource(R.string.collage_action)) {
                                    viewModel.inViewOrder(selection.ids, collage)
                                    selection.clear()
                                },
                                BarAction(Icons.Outlined.PresentToAll, stringResource(R.string.show_action)) {
                                    viewModel.inViewOrder(selection.ids, show)
                                    selection.clear()
                                },
                                BarAction(Icons.Outlined.Compress, stringResource(R.string.compress_action)) {
                                    compress.ask(selection.ids.toList())
                                    selection.clear()
                                }
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        // The grid runs to the bottom edge, behind whichever bar floats there.
        val actionBar = picking || selection.active
        // Kept the same whichever bar is up, so choosing a photo at the end of the grid doesn't slide it.
        val tabBar = LocalTabBarInset.current
        val underBar = if (actionBar) maxOf(padding.calculateBottomPadding(), tabBar) else tabBar
        val top = padding.calculateTopPadding()
        val destination = LocalDestinationScope.current
        // A new order or filter cross-fades to a whole new grid, which starts from the top.
        AnimatedContent(
            view,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)) },
            label = "view"
        ) { shown ->
            val model by remember(shown) { viewModel.items(shown) }.collectAsStateWithLifecycle()
            val count = model?.count ?: 0
            val state = rememberLazyGridState()
            SideEffect { if (shown == view) grid = state.takeIf { count > 0 } }
            // The grid fading out must not claim the same shared photos as the one fading in.
            CompositionLocalProvider(LocalDestinationScope provides destination.takeIf { shown == view }) {
                Box(Modifier.fillMaxSize()) {
                    if (!picking && !selection.active) {
                        Column(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = LocalTabBarInset.current + 8.dp)
                                .zIndex(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LentBanner()
                            DriveFullBanner(onOpenBackup)
                        }
                    }
                    if (model?.count == 0 &&
                        shown.filter != GalleryFilter.ALL
                    ) {
                        EmptyState(
                            modifier = Modifier.padding(top = top, bottom = underBar),
                            message = stringResource(
                                when (shown.filter) {
                                    GalleryFilter.VIDEOS -> R.string.filter_no_videos
                                    GalleryFilter.FAVOURITES -> R.string.filter_no_favourites
                                    GalleryFilter.UNSORTED -> R.string.filter_no_unsorted
                                    else -> R.string.filter_no_photos
                                }
                            ),
                            actionLabel = stringResource(R.string.filter_show_all),
                            onAction = { viewModel.setView(view.copy(filter = GalleryFilter.ALL)) }
                        )
                    } else if (model?.count == 0) {
                        EmptyState(
                            modifier = Modifier.padding(top = top, bottom = underBar),
                            message = stringResource(R.string.gallery_empty),
                            actionLabel = openPicker?.let { stringResource(R.string.action_import) },
                            onAction = openPicker
                        )
                    } else {
                        MediaGrid(
                            model = model ?: GridModel.Empty,
                            columns = columns,
                            state = state,
                            selection = selection.ids,
                            added = alreadyIn,
                            leaving = viewModel.leaving,
                            thumbnailFor = viewModel::thumbnailFile,
                            onClick = { item ->
                                if (selection.active || picking) selection.toggle(item.id) else onOpenItem(item.id)
                            },
                            onLongClick = { selection.toggle(it.id) },
                            dragSelect = selection,
                            // Only over the whole library by date, which is what they are drawn from.
                            header = if (!picking &&
                                shown.filter == GalleryFilter.ALL &&
                                shown.sort == GallerySort.TAKEN
                            ) {
                                { HighlightsRow(enabled = !selection.active, onOpen = onOpenHighlight) }
                            } else {
                                null
                            },
                            onColumnsChange = viewModel::setColumns,
                            caption = if (shown.sort == GallerySort.SIZE) {
                                { Format.bytes(it.sizeBytes) }
                            } else {
                                null
                            },
                            scrollLabel = {
                                when (shown.sort) {
                                    GallerySort.TAKEN -> Format.month(it.takenAt)
                                    GallerySort.SIZE -> Format.bytes(it.sizeBytes)
                                    GallerySort.ADDED -> null
                                }
                            },
                            contentPadding = PaddingValues(top = top, bottom = underBar)
                        )
                    }
                }
            }
        }
    }

    if (showingActivity) {
        ActivitySheet(activity, onDismiss = { showingActivity = false })
    }
    if (sorting) {
        SortScreen(view, viewModel::setView, onDismiss = { sorting = false })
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
                offerUndo(selection.ids)
                selection.clear()
            },
            onDismiss = { dialog = GalleryDialog.NONE }
        )
    }
}
