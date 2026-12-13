package io.github.kibyte_crew.nook.ui.faces

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.faces.nameTaken
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.albums.AlbumNameSheet
import io.github.kibyte_crew.nook.ui.albums.AlbumPickerSheet
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.MenuPanel
import io.github.kibyte_crew.nook.ui.designsystem.MenuRow
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTools
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTray
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import io.github.kibyte_crew.nook.ui.designsystem.themedMenuColors
import io.github.kibyte_crew.nook.ui.share.rememberLendOut
import io.github.kibyte_crew.nook.ui.share.rememberSendOut
import io.github.kibyte_crew.nook.ui.trash.LocalOfferUndo

private enum class PersonSheet { NONE, RENAME, MERGE, REMOVE, TRASH, ALBUM, NEW_ALBUM }

/** One person: their face, what can be done about them, and their photos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(
    onBack: () -> Unit,
    onOpenItem: (ItemId) -> Unit,
    onSlideshow: () -> Unit,
    onTogether: () -> Unit,
    viewModel: PersonViewModel = hiltViewModel()
) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val model by viewModel.items.collectAsStateWithLifecycle()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val years by viewModel.years.collectAsStateWithLifecycle()
    val count = model?.count ?: 0
    // Someone unnamed with one photo left isn't listed, but their page stays until it is empty.
    val person = people?.firstOrNull { it.id == viewModel.id } ?: PersonSummary(viewModel.id, "", count, null, null)
    val selection = rememberSelectionState()
    val send = rememberSendOut(onStarted = selection::clear)
    val lend = rememberLendOut(onStarted = selection::clear)
    val context = LocalContext.current
    val offerUndo = LocalOfferUndo.current
    var sheet by rememberSaveable { mutableStateOf(PersonSheet.NONE) }
    var mergeWith by rememberSaveable { mutableStateOf<String?>(null) }
    // Waiting for a tap on the photo to use as their picture.
    var choosingCover by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val coverSet = stringResource(R.string.faces_cover_set)
    val coverNone = stringResource(R.string.faces_cover_none)
    val others = people.orEmpty().filter { it.id != viewModel.id }

    fun say(text: String) = Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
    fun cover(item: ItemId) = viewModel.useAsCover(item) { say(if (it) coverSet else coverNone) }

    BackHandler(enabled = selection.active) { selection.clear() }
    BackHandler(enabled = choosingCover) { choosingCover = false }
    // Merged away, removed, or every photo taken off them.
    LaunchedEffect(model?.count) { if (model?.count == 0) onBack() }

    val grid = rememberLazyGridState()
    Scaffold(
        topBar = {
            HidingTitleBar(
                title = if (selection.active) stringResource(R.string.select_title) else "",
                grid = grid,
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
                actions = {
                    if (!selection.active) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Outlined.MoreVert, stringResource(R.string.faces_options))
                            }
                            if (menu) {
                                PersonMenu(
                                    hidden = person.hidden,
                                    canMerge = others.isNotEmpty(),
                                    onDismiss = { menu = false },
                                    onRename = { sheet = PersonSheet.RENAME },
                                    onCover = { choosingCover = true },
                                    onHide = { viewModel.setHidden(!person.hidden) },
                                    onMerge = { sheet = PersonSheet.MERGE },
                                    onRemove = { sheet = PersonSheet.REMOVE }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            RisingBar(selection.active) {
                SelectionTray(
                    selection.ids.toList(),
                    viewModel::thumbnailFile,
                    listOf(
                        BarAction(Icons.Outlined.Share, stringResource(R.string.viewer_share)) {
                            send.share(selection.ids)
                        },
                        BarAction(Icons.Outlined.PhotoAlbum, stringResource(R.string.faces_to_album)) {
                            sheet = PersonSheet.ALBUM
                        },
                        BarAction(Icons.Outlined.Delete, stringResource(R.string.faces_delete), destructive = true) {
                            sheet = PersonSheet.TRASH
                        }
                    ),
                    more = listOfNotNull(
                        BarAction(Icons.Outlined.Timer, stringResource(R.string.lend_action)) {
                            lend(selection.ids)
                        },
                        BarAction(Icons.Outlined.FileDownload, stringResource(R.string.viewer_save)) {
                            send.save(selection.ids)
                        },
                        BarAction(Icons.Outlined.PersonRemove, stringResource(R.string.faces_not_person)) {
                            viewModel.notThisPerson(selection.ids)
                            selection.clear()
                        },
                        BarAction(Icons.Outlined.Wallpaper, stringResource(R.string.faces_picture)) {
                            cover(selection.ids.single())
                            selection.clear()
                        }.takeIf { selection.count == 1 }
                    )
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            MediaGrid(
                model = model ?: GridModel.Empty,
                columns = columns,
                selection = selection.ids,
                state = grid,
                thumbnailFor = viewModel::thumbnailFile,
                onClick = { item ->
                    when {
                        choosingCover -> {
                            choosingCover = false
                            cover(item.id)
                        }
                        selection.active -> selection.toggle(item.id)
                        else -> onOpenItem(item.id)
                    }
                },
                onLongClick = { selection.toggle(it.id) },
                dragSelect = selection,
                onColumnsChange = viewModel::setColumns,
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding()
                ),
                header = {
                    PersonHeader(
                        person,
                        count,
                        years,
                        choosingCover = choosingCover,
                        onSlideshow = onSlideshow,
                        onTogether = onTogether.takeIf { others.isNotEmpty() }
                    )
                }
            )
        }
    }

    val names by viewModel.names.collectAsStateWithLifecycle()
    val close = { sheet = PersonSheet.NONE }
    val added = stringResource(R.string.faces_added_to_album)
    val addToAlbum = { count: Int -> say(added.format(count)) }
    val unnamed = stringResource(R.string.faces_unnamed)
    when (sheet) {
        PersonSheet.NONE -> Unit
        PersonSheet.RENAME -> {
            val used = stringResource(R.string.faces_name_taken)
            AlbumNameSheet(
                title = stringResource(R.string.faces_rename),
                confirmLabel = stringResource(R.string.action_save),
                initialName = person.name,
                label = stringResource(R.string.faces_name),
                refusal = { typed -> used.takeIf { nameTaken(typed, names - person.name) } },
                onConfirm = {
                    close()
                    viewModel.rename(it)
                },
                onDismiss = close
            )
        }
        PersonSheet.MERGE -> PersonPicker(
            others,
            onPick = {
                close()
                mergeWith = it
            },
            onNew = {},
            onDismiss = close,
            title = stringResource(R.string.faces_merge_title),
            allowNew = false
        )
        PersonSheet.REMOVE -> ConfirmSheet(
            title = stringResource(R.string.faces_remove_title, person.name.ifBlank { unnamed }),
            text = stringResource(R.string.faces_remove_body),
            confirmLabel = stringResource(R.string.action_remove),
            onConfirm = {
                close()
                viewModel.remove()
            },
            onDismiss = close,
            destructive = true
        )
        PersonSheet.TRASH -> ConfirmSheet(
            title = pluralStringResource(R.plurals.trash_confirm_title, selection.count, selection.count),
            text = stringResource(R.string.trash_confirm_body),
            confirmLabel = stringResource(R.string.faces_delete),
            onConfirm = {
                close()
                val moved = selection.ids.toSet()
                viewModel.trash(moved) { offerUndo(moved) }
                selection.clear()
            },
            onDismiss = close,
            destructive = true
        )
        PersonSheet.ALBUM -> {
            val albums by viewModel.albums.collectAsStateWithLifecycle()
            AlbumPickerSheet(
                albums = albums,
                thumbnailFile = viewModel::thumbnailFile,
                onPick = {
                    close()
                    viewModel.addToAlbum(it, selection.ids.toSet(), addToAlbum)
                    selection.clear()
                },
                onNewAlbum = { sheet = PersonSheet.NEW_ALBUM },
                onDismiss = close
            )
        }
        PersonSheet.NEW_ALBUM -> AlbumNameSheet(
            title = stringResource(R.string.album_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = {
                close()
                viewModel.createAndAdd(it, selection.ids.toSet(), addToAlbum)
                selection.clear()
            },
            onDismiss = close
        )
    }
    val other = people?.firstOrNull { it.id == mergeWith }
    if (other != null) {
        // The named one of the two stays; with two names, the one that was picked.
        val keepOther = other.name.isNotBlank() || person.name.isBlank()
        val kept = if (keepOther) other.name else person.name
        MergeSheet(
            from = if (keepOther) person else other,
            into = if (keepOther) other else person,
            kept = kept.ifBlank { unnamed },
            onConfirm = {
                mergeWith = null
                viewModel.merge(other, keepOther)
            },
            onDismiss = { mergeWith = null }
        )
    }
}

@Composable
private fun PersonMenu(
    hidden: Boolean,
    canMerge: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onCover: () -> Unit,
    onHide: () -> Unit,
    onMerge: () -> Unit,
    onRemove: () -> Unit
) {
    MenuPanel(onDismiss, themedMenuColors()) {
        fun then(action: () -> Unit): () -> Unit = {
            onDismiss()
            action()
        }
        MenuRow(Icons.Outlined.Edit, stringResource(R.string.faces_rename), onClick = then(onRename))
        MenuRow(Icons.Outlined.Wallpaper, stringResource(R.string.faces_change_picture), onClick = then(onCover))
        MenuRow(
            if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            stringResource(if (hidden) R.string.faces_unhide else R.string.faces_hide),
            onClick = then(onHide)
        )
        if (canMerge) {
            MenuRow(
                Icons.AutoMirrored.Outlined.MergeType,
                stringResource(R.string.faces_merge),
                onClick = then(onMerge)
            )
        }
        MenuRow(
            Icons.Outlined.PersonRemove,
            stringResource(R.string.faces_remove_person),
            destructive = true,
            onClick = then(onRemove)
        )
    }
}

@Composable
private fun PersonHeader(
    person: PersonSummary,
    count: Int,
    years: Pair<Int, Int>?,
    choosingCover: Boolean,
    onSlideshow: () -> Unit,
    onTogether: (() -> Unit)?
) {
    Column(
        Modifier.fillMaxWidth().animateContentSize().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RingedFace(person, Modifier.landing(0))
        AnimatedContent(
            person.name,
            transitionSpec = {
                (fadeIn(tween(MOTION_MS)) + slideInVertically(tween(MOTION_MS)) { it / 2 })
                    .togetherWith(fadeOut(tween(MOTION_MS)))
            },
            label = "name",
            modifier = Modifier.landing(1)
        ) { name ->
            VoltHeading(name.ifBlank { stringResource(R.string.faces_unnamed) }, size = 36.sp, maxLines = 2)
        }
        val photos = pluralStringResource(R.plurals.item_count, count, count)
        val range = years?.let { (first, last) -> if (first == last) "$first" else "$first – $last" }
        VoltLabel(listOfNotNull(photos, range).joinToString(" · "), Modifier.landing(2))
        if (choosingCover) {
            VoltLabel(
                stringResource(R.string.faces_tap_picture),
                Modifier.landing(0),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2
            )
        }
        // Wraps rather than clipping when the text is large.
        FlowRow(
            Modifier.landing(3),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoltButton(stringResource(R.string.faces_through_years), onSlideshow, icon = Icons.Outlined.PlayArrow)
            if (onTogether != null) {
                VoltButton(stringResource(R.string.faces_with_others), onTogether, icon = Icons.Outlined.Group)
            }
        }
    }
}

/** Their picture, inside a ring that draws itself round when the page opens. */
@Composable
private fun RingedFace(person: PersonSummary, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(RING_MS)) }
    Box(modifier.size(128.dp), Alignment.Center) {
        PersonFace(person, Modifier.size(112.dp))
        Canvas(Modifier.size(124.dp)) {
            drawArc(
                accent,
                startAngle = -90f,
                sweepAngle = 360f * sweep.value,
                useCenter = false,
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

private const val RING_MS = 600
