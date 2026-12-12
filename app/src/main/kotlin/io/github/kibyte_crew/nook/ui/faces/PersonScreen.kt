package io.github.kibyte_crew.nook.ui.faces

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTools
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTray
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import io.github.kibyte_crew.nook.ui.share.rememberSendOut

/** One person: their face, what can be done about them, and their photos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(onBack: () -> Unit, onOpenItem: (ItemId) -> Unit, viewModel: PersonViewModel = hiltViewModel()) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val model by viewModel.items.collectAsStateWithLifecycle()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val count = model?.count ?: 0
    // Someone unnamed with one photo left isn't listed, but their page stays until it is empty.
    val person = people?.firstOrNull { it.id == viewModel.id } ?: PersonSummary(viewModel.id, "", count, null, null)
    val selection = rememberSelectionState()
    val send = rememberSendOut(onStarted = selection::clear)
    val context = LocalContext.current
    var renaming by rememberSaveable { mutableStateOf(false) }
    var merging by rememberSaveable { mutableStateOf(false) }
    var mergeWith by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = selection.active) { selection.clear() }
    // Merged away, or every photo taken off them.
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
                }
            )
        },
        bottomBar = {
            RisingBar(selection.active) {
                val set = stringResource(R.string.faces_cover_set)
                val none = stringResource(R.string.faces_cover_none)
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
                        BarAction(Icons.Outlined.PersonRemove, stringResource(R.string.faces_not_person)) {
                            viewModel.notThisPerson(selection.ids)
                            selection.clear()
                        }
                    ),
                    more = listOfNotNull(
                        BarAction(Icons.Outlined.Wallpaper, stringResource(R.string.album_cover)) {
                            viewModel.useAsCover(selection.ids.single()) { done ->
                                Toast.makeText(context.applicationContext, if (done) set else none, Toast.LENGTH_SHORT)
                                    .show()
                            }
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
                onClick = { item -> if (selection.active) selection.toggle(item.id) else onOpenItem(item.id) },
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
                        onRename = { renaming = true },
                        onHide = { viewModel.setHidden(!person.hidden) },
                        onMerge = { merging = true }.takeIf { people.orEmpty().any { it.id != viewModel.id } }
                    )
                }
            )
        }
    }

    val names by viewModel.names.collectAsStateWithLifecycle()
    if (renaming) {
        val used = stringResource(R.string.faces_name_taken)
        AlbumNameSheet(
            title = stringResource(R.string.faces_rename),
            confirmLabel = stringResource(R.string.action_save),
            initialName = person.name,
            label = stringResource(R.string.faces_name),
            refusal = { typed -> used.takeIf { nameTaken(typed, names - person.name) } },
            onConfirm = {
                renaming = false
                viewModel.rename(it)
            },
            onDismiss = { renaming = false }
        )
    }
    if (merging) {
        PersonPicker(
            people.orEmpty().filter { it.id != viewModel.id },
            onPick = {
                merging = false
                mergeWith = it
            },
            onNew = {},
            onDismiss = { merging = false },
            title = stringResource(R.string.faces_merge_title),
            allowNew = false
        )
    }
    val other = people?.firstOrNull { it.id == mergeWith }
    if (other != null) {
        // The named one of the two stays; with two names, the one that was picked.
        val keepOther = other.name.isNotBlank() || person.name.isBlank()
        val kept = if (keepOther) other.name else person.name
        ConfirmSheet(
            title = stringResource(R.string.faces_merge_confirm_title),
            text = stringResource(
                R.string.faces_merge_body,
                kept.ifBlank { stringResource(R.string.faces_unnamed) }
            ),
            confirmLabel = stringResource(R.string.faces_merge),
            onConfirm = {
                mergeWith = null
                viewModel.merge(other, keepOther)
            },
            onDismiss = { mergeWith = null }
        )
    }
}

@Composable
private fun PersonHeader(
    person: PersonSummary,
    count: Int,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onMerge: (() -> Unit)?
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PersonFace(person, Modifier.size(112.dp))
        VoltHeading(
            person.name.ifBlank { stringResource(R.string.faces_unnamed) },
            size = 36.sp,
            maxLines = 2
        )
        VoltLabel(pluralStringResource(R.plurals.item_count, count, count))
        // Wraps rather than clipping when the text is large.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoltButton(stringResource(R.string.faces_rename), onRename, icon = Icons.Outlined.Edit)
            VoltButton(
                stringResource(if (person.hidden) R.string.faces_unhide else R.string.faces_hide),
                onHide,
                icon = if (person.hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
            )
            if (onMerge != null) {
                VoltButton(stringResource(R.string.faces_merge), onMerge, icon = Icons.AutoMirrored.Outlined.MergeType)
            }
        }
    }
}
