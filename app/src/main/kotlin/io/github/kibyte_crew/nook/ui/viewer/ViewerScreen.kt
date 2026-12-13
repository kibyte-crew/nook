package io.github.kibyte_crew.nook.ui.viewer

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Size
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PhotoFace
import io.github.kibyte_crew.nook.data.faces.TapResult
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.ui.albums.AlbumNameSheet
import io.github.kibyte_crew.nook.ui.albums.AlbumPickerSheet
import io.github.kibyte_crew.nook.ui.compress.CompressSheets
import io.github.kibyte_crew.nook.ui.compress.CompressViewModel
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LocalBackupBadges
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.aboveItemTransition
import io.github.kibyte_crew.nook.ui.designsystem.censoredCacheKey
import io.github.kibyte_crew.nook.ui.designsystem.isInTransition
import io.github.kibyte_crew.nook.ui.designsystem.itemTransition
import io.github.kibyte_crew.nook.ui.designsystem.pop
import io.github.kibyte_crew.nook.ui.designsystem.shrinkAway
import io.github.kibyte_crew.nook.ui.designsystem.thumbnailCacheKey
import io.github.kibyte_crew.nook.ui.share.LentBanner
import io.github.kibyte_crew.nook.ui.share.rememberLendOut
import io.github.kibyte_crew.nook.ui.trash.LocalOfferUndo
import kotlinx.coroutines.launch
import me.saket.telephoto.ExperimentalTelephotoApi
import me.saket.telephoto.zoomable.Viewport
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.spatial.CoordinateSpace

private const val FRAMES_BEFORE_FULL_IMAGE = 2
private const val ZOOMED_FRACTION = 0.01f

/** Full-screen photo and video pager. Tap toggles the bars; swipe down closes. */
@Composable
fun ViewerScreen(
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: ViewerViewModel = hiltViewModel()
) {
    Viewer(onBack, onOpenPerson, onOpenAlbum, viewModel)
}

@Composable
private fun Viewer(
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: ViewerViewModel
) {
    val ids by viewModel.ids.collectAsStateWithLifecycle()
    // Everything in view was removed (e.g. the last item moved to Trash).
    if (ids?.isEmpty() == true) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var currentId by rememberSaveable { mutableStateOf(viewModel.startId.value) }
    // The tapped photo is a page from the first frame. The pager follows it by key when the rest
    // arrive, so the opening animation is never restarted by a new layout.
    val list = ids ?: listOf(ItemId(currentId))
    val pager = rememberPagerState(initialPage = list.indexOf(ItemId(currentId)).coerceAtLeast(0)) { list.size }
    // Key tracking only finds items within ~130 of the first page, so a photo deeper in the list
    // would be left behind at page 0. Jump to it explicitly once, when the full list arrives.
    var positioned by remember { mutableStateOf(false) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(ids) {
        val all = ids ?: return@LaunchedEffect
        if (positioned) return@LaunchedEffect
        positioned = true
        val target = all.indexOf(ItemId(currentId))
        if (target >= 0 && target != pager.currentPage) pager.scrollToPage(target)
        placed = true
    }
    var barsVisible by rememberSaveable { mutableStateOf(true) }
    var videoPlayer by remember { mutableStateOf<Player?>(null) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var editingDate by rememberSaveable { mutableStateOf(false) }
    var cropping by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmTrash by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val offerUndo = LocalOfferUndo.current
    // Moved only by a tap on the heart, never by arriving at a favourite.
    val heart = remember { Animatable(1f) }
    val heartScope = rememberCoroutineScope()
    var pickAlbum by rememberSaveable { mutableStateOf(false) }
    var newAlbum by rememberSaveable { mutableStateOf(false) }
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val compress: CompressViewModel = hiltViewModel()
    CompressSheets(compress)

    val transitioning = isInTransition()
    val page = pager.settledPage.coerceIn(0, list.lastIndex)
    val shownId = list[page]
    LaunchedEffect(shownId, ids) { if (ids != null) currentId = shownId.value }
    val shownItem by remember(shownId) { viewModel.observeItem(shownId) }.collectAsStateWithLifecycle(null)

    // Collected before the picker opens, so its ticks are there from the first frame.
    val albumsWithItem by remember(shownId) { viewModel.observeAlbumsContaining(shownId) }
        .collectAsStateWithLifecycle(emptySet())

    val context = LocalContext.current
    val saveFailed = stringResource(R.string.save_failed)
    val resources = LocalResources.current
    fun saveToPhone(item: Item) = viewModel.saveToPhone(item) { folder ->
        val message = folder?.let { resources.getString(R.string.save_done, it) } ?: saveFailed
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    val share = rememberShareOut(viewModel)
    val lend = rememberLendOut()
    val frameSuffix = stringResource(R.string.new_frame_suffix)
    val editSuffix = stringResource(R.string.new_edit_suffix)
    val savedNew = stringResource(R.string.new_saved)
    fun saidSaved(saved: Boolean) {
        Toast.makeText(context.applicationContext, if (saved) savedNew else saveFailed, Toast.LENGTH_SHORT).show()
    }

    val swipes = rememberVerticalSwipes()
    // Sideways there is little height, so the actions move up into the top bar.
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var zoomed by remember { mutableStateOf(false) }

    val tagger: FaceTagViewModel = hiltViewModel()
    val canTag by tagger.available.collectAsStateWithLifecycle()
    val people by tagger.people.collectAsStateWithLifecycle()
    val faces by remember(shownId) { tagger.observeFaces(shownId) }.collectAsStateWithLifecycle(emptyList())
    // The photo whose faces are being shown, if any.
    var facesFor by rememberSaveable { mutableStateOf<String?>(null) }
    var tappedFace by rememberSaveable { mutableStateOf<String?>(null) }
    var addingPerson by rememberSaveable { mutableStateOf(false) }
    val tapped by tagger.tapped.collectAsStateWithLifecycle()
    val searching by tagger.searching.collectAsStateWithLifecycle()
    val showFaces = canTag && facesFor == shownId.value
    // Boxes belong to one page. Zooming stays in the face view, to get at a small face.
    LaunchedEffect(shownId) { if (facesFor != shownId.value) facesFor = null }
    LaunchedEffect(showFaces) { if (!showFaces) tagger.clearTap() }
    BackHandler(enabled = showFaces) { facesFor = null }
    val unreadable = stringResource(R.string.faces_unreadable)
    LaunchedEffect(tapped) {
        when (val result = tapped) {
            is TapResult.Existing -> {
                tappedFace = result.faceId
                tagger.clearTap()
            }
            is TapResult.Unreadable -> {
                Toast.makeText(context.applicationContext, unreadable, Toast.LENGTH_SHORT).show()
                tagger.clearTap()
            }
            else -> Unit
        }
    }
    val newFace = (tapped as? TapResult.New)?.takeIf { it.item == shownId }

    SystemBars(visible = barsVisible)
    RestoreOrientationOnLeave()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(swipes.detector(enabled = { !zoomed }, onDown = onBack)) {
            HorizontalPager(
                state = pager,
                key = { list.getOrNull(it)?.value ?: it },
                // Moved by layout, not by drawing, so the closing animation starts where the photo is.
                modifier = Modifier.offset { IntOffset(0, swipes.offsetY) }
            ) { index ->
                val id = list.getOrNull(index) ?: return@HorizontalPager
                val item by remember(id) { viewModel.observeItem(id) }.collectAsStateWithLifecycle(null)
                ViewerPage(
                    id = id,
                    item = item,
                    // Only the page on screen is linked to the grid; neighbours must not fly out of cells.
                    linked = index == pager.currentPage,
                    active = index == page,
                    transitioning = transitioning,
                    // Out again on entering, and to show the box of a face just pointed at.
                    unzoomFor = if (showFaces && index == page) newFace ?: Unit else null,
                    viewModel = viewModel,
                    onTap = { barsVisible = !barsVisible },
                    onMark = if (showFaces && index == page) {
                        { tap -> tagger.tap(id, tap, item?.let { it.width.toFloat() / it.height } ?: 1f) }
                    } else {
                        null
                    },
                    onZoomChanged = { zoomed = it },
                    onAttachPlayer = { videoPlayer = it },
                    onDetachPlayer = { if (videoPlayer === it) videoPlayer = null }
                )
            }
        }
        Box(Modifier.fillMaxSize().aboveItemTransition()) {
            if (showFaces && !transitioning) {
                val aspect = rememberAspectRatio(shownId, shownItem)
                // The box being named is shown before it is saved.
                val pending = newFace?.let { PhotoFace("", it.box, null, "") }
                // Boxes are placed over the whole photo, so there are none while zoomed.
                val shown = if (zoomed) emptyList() else faces
                FaceBoxes(shown + listOfNotNull(pending), aspect) { if (it.id.isNotEmpty()) tappedFace = it.id }
            }
            val favorite = shownItem?.favorite == true
            val actions = if (viewModel.inTrash) {
                listOf(
                    BarAction(Icons.Outlined.RestoreFromTrash, stringResource(R.string.trash_restore)) {
                        viewModel.restore(shownId)
                    },
                    BarAction(
                        Icons.Outlined.DeleteForever,
                        stringResource(R.string.trash_delete_now),
                        destructive = true
                    ) {
                        confirmDelete = true
                    }
                )
            } else {
                listOf(
                    BarAction(Icons.Outlined.LibraryAdd, stringResource(R.string.viewer_album)) {
                        pickAlbum = true
                    },
                    BarAction(
                        if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        stringResource(if (favorite) R.string.viewer_favourited else R.string.viewer_favourite),
                        highlighted = favorite,
                        iconScale = { heart.value }
                    ) {
                        if (!favorite) heartScope.launch { heart.pop() }
                        viewModel.setFavorite(shownId, !favorite)
                    },
                    BarAction(
                        Icons.Outlined.Delete,
                        stringResource(R.string.action_delete),
                        destructive = true
                    ) {
                        confirmTrash = true
                    }
                )
            }
            // Taking a copy out of Nook is a step further away.
            val tagFaces = BarAction(Icons.Outlined.Face, stringResource(R.string.faces_title)) {
                facesFor = shownId.value
                barsVisible = true
            }
            val menu = if (viewModel.inTrash) {
                emptyList()
            } else {
                listOfNotNull(
                    tagFaces.takeIf { canTag && shownItem?.kind == ItemKind.PHOTO },
                    BarAction(Icons.Outlined.Crop, stringResource(R.string.crop_title)) {
                        cropping = shownId.value
                    }.takeIf {
                        shownItem?.let { it.kind == ItemKind.PHOTO && viewModel.mediaFile(it) != null } == true
                    },
                    BarAction(Icons.Outlined.Share, stringResource(R.string.viewer_share)) {
                        shownItem?.let(share)
                    },
                    BarAction(Icons.Outlined.FileDownload, stringResource(R.string.action_save_to_phone)) {
                        shownItem?.let(::saveToPhone)
                    },
                    BarAction(Icons.Outlined.Timer, stringResource(R.string.lend_action)) {
                        shownItem?.let { lend(setOf(it.id)) }
                    }
                )
            }
            AnimatedVisibility(
                barsVisible,
                Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(MOTION_MS)) + slideInVertically(tween(MOTION_MS)) { -it },
                exit = fadeOut(tween(MOTION_MS)) + slideOutVertically(tween(MOTION_MS)) { -it }
            ) {
                ViewerTopBar(
                    title = shownItem?.let { Format.date(it.displayTime) }.orEmpty(),
                    subtitle = shownItem?.let { Format.time(it.displayTime) }.orEmpty(),
                    back = {
                        ViewerButton(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            stringResource(R.string.action_back),
                            onClick = onBack
                        )
                    },
                    actions = {
                        val video = shownItem?.kind == ItemKind.VIDEO
                        // Sideways there is room for these.
                        if (wide) {
                            val accent = MaterialTheme.colorScheme.primary
                            actions.forEach {
                                ViewerButton(
                                    it.icon,
                                    it.label,
                                    tint = if (it.highlighted) accent else Color.White,
                                    iconScale = it.iconScale,
                                    onClick = it.onClick
                                )
                            }
                        }
                        ViewerButton(Icons.Outlined.Info, stringResource(R.string.viewer_info)) { showInfo = true }
                        // Sideways, loop is already among the video controls.
                        ViewerMenu(menu, !video, videoPlayer.takeIf { video && !wide })
                    }
                )
            }
            AnimatedVisibility(
                barsVisible,
                Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(MOTION_MS)) + slideInVertically(tween(MOTION_MS)) { it },
                exit = fadeOut(tween(MOTION_MS)) + slideOutVertically(tween(MOTION_MS)) { it }
            ) {
                val video = shownItem?.kind == ItemKind.VIDEO
                Column {
                    LentBanner(Modifier.padding(bottom = 8.dp))
                    ViewerBottomBar(
                        // The face view has its own controls here.
                        actions.takeUnless { wide || showFaces },
                        strip = if (stripShown(wide, list.size, placed) && !showFaces) {
                            {
                                ThumbnailStrip(list, page, viewModel::thumbnailFile)
                            }
                        } else {
                            null
                        }
                    ) {
                        videoPlayer?.let { player ->
                            VideoControls(
                                player,
                                wide,
                                onSaveFrame = if (viewModel.inTrash) {
                                    null
                                } else {
                                    { at -> shownItem?.let { viewModel.saveFrame(it, at, frameSuffix, ::saidSaved) } }
                                }
                            )
                        }
                        if (showFaces) {
                            FaceControls(faces, searching, { facesFor = null }, tagger::remove) { addingPerson = true }
                        }
                    }
                }
            }
        }
    }

    if (showFaces) {
        FaceSheets(shownId, faces.firstOrNull { it.id == tappedFace }, addingPerson, newFace, tagger, people) {
            tappedFace = null
            addingPerson = false
            tagger.clearTap()
        }
    }
    val peopleHere by remember(shownId) { tagger.observePeopleOn(shownId) }.collectAsStateWithLifecycle(emptyList())
    if (showInfo) {
        shownItem?.let { item ->
            val links = InfoLinks(
                // Tagging is for photos, and only while face recognition is on.
                people = peopleHere.takeIf { canTag && item.kind == ItemKind.PHOTO },
                albums = albums.filter { it.album.id in albumsWithItem },
                thumbnailFor = viewModel::thumbnailFile,
                onOpenPerson = {
                    showInfo = false
                    onOpenPerson(it)
                },
                onAddPerson = {
                    showInfo = false
                    facesFor = item.id.value
                    barsVisible = true
                },
                onOpenAlbum = {
                    showInfo = false
                    onOpenAlbum(it)
                },
                onAddAlbum = {
                    showInfo = false
                    pickAlbum = true
                }
            )
            ItemInfoSheet(
                item,
                onDismiss = { showInfo = false },
                links = links.takeUnless { viewModel.inTrash },
                onEditDate = if (viewModel.inTrash) {
                    null
                } else {
                    {
                        showInfo = false
                        editingDate = true
                    }
                },
                onCompress = if (viewModel.inTrash) {
                    null
                } else {
                    {
                        showInfo = false
                        compress.ask(listOf(item.id))
                    }
                }
            )
        }
    }
    val cropped = shownItem?.takeIf { it.id.value == cropping }
    val croppedFile = cropped?.let(viewModel::mediaFile)
    if (cropped != null && croppedFile != null) {
        CropScreen(
            file = croppedFile,
            saving = viewModel.making,
            onSave = { bitmap ->
                viewModel.saveNew(bitmap, cropped, editSuffix) {
                    saidSaved(it)
                    if (it) cropping = null
                }
            },
            onDismiss = { cropping = null }
        )
    }
    val dated = shownItem
    if (editingDate && dated != null) {
        EditDateSheet(
            current = dated.displayTime,
            onSave = {
                editingDate = false
                viewModel.setTakenAt(dated.id, it)
            },
            onDismiss = { editingDate = false }
        )
    }
    if (pickAlbum) {
        AlbumPickerSheet(
            albums = albums,
            thumbnailFile = viewModel::thumbnailFile,
            containing = albumsWithItem,
            onPick = {
                pickAlbum = false
                viewModel.addToAlbum(it, shownId)
            },
            onNewAlbum = {
                pickAlbum = false
                newAlbum = true
            },
            onDismiss = { pickAlbum = false }
        )
    }
    if (newAlbum) {
        AlbumNameSheet(
            title = stringResource(R.string.album_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = {
                newAlbum = false
                viewModel.createAlbumWith(it, shownId)
            },
            onDismiss = { newAlbum = false }
        )
    }
    if (confirmDelete) {
        ConfirmSheet(
            title = stringResource(R.string.trash_delete_title),
            text = pluralStringResource(R.plurals.trash_delete_body, 1, 1),
            confirmLabel = stringResource(R.string.trash_delete_confirm),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.deleteNow(shownId)
            },
            onDismiss = { confirmDelete = false }
        )
    }
    if (confirmTrash) {
        ConfirmSheet(
            title = stringResource(R.string.viewer_trash_confirm_title),
            text = stringResource(R.string.trash_confirm_body),
            confirmLabel = stringResource(R.string.action_move_to_trash),
            destructive = true,
            onConfirm = {
                confirmTrash = false
                viewModel.trash(shownId)
                offerUndo(listOf(shownId))
            },
            onDismiss = { confirmTrash = false }
        )
    }
}

/** Hides the status and navigation bars along with the viewer's own bars. */
@Composable
internal fun SystemBars(visible: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    LaunchedEffect(visible) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val bars = WindowInsetsCompat.Type.systemBars()
        if (visible) controller.show(bars) else controller.hide(bars)
    }
    DisposableEffect(controller) {
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@OptIn(ExperimentalTelephotoApi::class)
@Composable
private fun ViewerPage(
    id: ItemId,
    item: Item?,
    linked: Boolean,
    active: Boolean,
    transitioning: Boolean,
    unzoomFor: Any?,
    viewModel: ViewerViewModel,
    onTap: () -> Unit,
    /** While set, a tap on the photo points at a face. */
    onMark: ((FaceTap) -> Unit)?,
    onZoomChanged: (Boolean) -> Unit,
    onAttachPlayer: (Player) -> Unit,
    onDetachPlayer: (Player) -> Unit
) {
    val download = viewModel.downloads[id]
    val file = remember(item?.id, item?.mediaExt, item?.mediaSizeBytes, download == Download.Done) {
        item?.let(viewModel::mediaFile)
    }
    // Only the one being looked at is fetched.
    val missing = file == null && item?.residency == Residency.THUMB_ONLY
    LaunchedEffect(missing, active) {
        if (missing && active && download !is Download.Failed) viewModel.download(id)
    }
    val video = item?.kind == ItemKind.VIDEO && file != null
    val imageState = rememberZoomableImageState()
    val mark by rememberUpdatedState(onMark)
    val tapped by rememberUpdatedState(onTap)
    var viewport by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    // The full-resolution viewer is costly to set up. Leaving it out of the first frames lets the
    // opening animation start the moment the photo is tapped.
    var settingUp by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        repeat(FRAMES_BEFORE_FULL_IMAGE) { withFrameNanos {} }
        settingUp = false
    }
    // Each photo is met unzoomed: leaving it puts it back.
    LaunchedEffect(active, video) {
        if (!active) {
            imageState.zoomableState.resetZoom(snap())
        } else {
            snapshotFlow { !video && (imageState.zoomableState.zoomFraction ?: 0f) > ZOOMED_FRACTION }
                .collect { onZoomChanged(it) }
        }
    }
    LaunchedEffect(unzoomFor) { if (unzoomFor != null) imageState.zoomableState.resetZoom() }
    val fullImageShown = !video && !transitioning && imageState.isImageDisplayed

    Box(Modifier.fillMaxSize().shrinkAway(viewModel.leaving == id), Alignment.Center) {
        // Shaped like the photo itself, so the grid's square crop opens out into the whole picture.
        // It stays underneath until the full image is up, and is what travels back to the grid.
        Thumbnail(
            viewModel,
            id,
            Modifier
                .aspectRatio(rememberAspectRatio(id, item))
                .itemTransition(id, enabled = linked)
                .alpha(if (fullImageShown) 0f else 1f)
        )
        if (item == null) return@Box
        if (video) {
            // A video surface can't animate, so the player only exists once things are still.
            if (active && !transitioning) {
                VideoPlayer(
                    file!!,
                    onAttachPlayer,
                    onDetachPlayer,
                    onTap,
                    Modifier.fillMaxSize(),
                    aspect = rememberAspectRatio(id, item),
                    startAt = remember(id) { viewModel.resume.get(id) },
                    onLeft = { at, length -> viewModel.resume.save(id, at, length) },
                    cover = { Thumbnail(viewModel, id, Modifier.aspectRatio(rememberAspectRatio(id, item))) }
                )
            }
        } else if (!settingUp) {
            ZoomableAsyncImage(
                model = file ?: viewModel.thumbnailFile(item.id),
                contentDescription = stringResource(
                    if (item.kind == ItemKind.VIDEO) R.string.cd_video else R.string.cd_photo
                ),
                state = imageState,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewport = it.toSize() }
                    .alpha(if (transitioning) 0f else 1f),
                onClick = { at ->
                    val marking = mark
                    if (marking == null) {
                        tapped()
                    } else {
                        val space = imageState.zoomableState.coordinateSystem
                        val shown = with(space) { contentBounds(false).rectIn(CoordinateSpace.Viewport) }
                        photoPoint(at, shown)?.let { marking(FaceTap(it.x, it.y, zoomOf(shown, viewport))) }
                    }
                }
            )
        }
        if (item?.backupState == BackupState.FAILED && active && LocalBackupBadges.current) {
            UploadFailedBanner(
                reason = item.lastError,
                onRetry = { viewModel.retryBackup(id) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (missing && active && !transitioning) DownloadStatus(download, onRetry = { viewModel.download(id) })
    }
}

/** Width over height, known on the first frame from the grid's cached thumbnail. */
@Composable
private fun rememberAspectRatio(id: ItemId, item: Item?): Float {
    val context = LocalContext.current
    val cached = remember(id) {
        val cache = SingletonImageLoader.get(context).memoryCache
        // Either copy has the right shape.
        listOf(thumbnailCacheKey(id), censoredCacheKey(id)).firstNotNullOfOrNull {
            cache?.get(MemoryCache.Key(it))
        }?.image
    }
    return when {
        cached != null && cached.width > 0 && cached.height > 0 -> cached.width.toFloat() / cached.height
        item != null && item.width > 0 && item.height > 0 -> item.width.toFloat() / item.height
        else -> 1f
    }
}

@Composable
private fun Thumbnail(viewModel: ViewerViewModel, id: ItemId, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(id) {
        ImageRequest.Builder(context)
            .data(viewModel.thumbnailFile(id))
            .placeholderMemoryCacheKey(thumbnailCacheKey(id))
            // The size changes every frame while it animates; always decode the whole thumbnail.
            .size(Size.ORIGINAL)
            .build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}
