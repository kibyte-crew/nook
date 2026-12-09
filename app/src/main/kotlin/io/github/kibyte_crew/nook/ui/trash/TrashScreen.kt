package io.github.kibyte_crew.nook.ui.trash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.SHAPED_COLUMNS
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTools
import io.github.kibyte_crew.nook.ui.designsystem.SelectionTray
import io.github.kibyte_crew.nook.ui.designsystem.rememberSelectionState
import kotlinx.coroutines.launch

/** Trash. Tap previews an item, long-press selects. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    onOpenItem: (ItemId) -> Unit,
    viewModel: TrashViewModel = hiltViewModel()
) {
    val trashDays by viewModel.trashDays.collectAsStateWithLifecycle()
    val model by viewModel.items.collectAsStateWithLifecycle()
    val count = model?.count ?: 0
    val selection = rememberSelectionState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    fun report(plural: Int, count: Int) {
        scope.launch { snackbar.showSnackbar(resources.getQuantityString(plural, count, count)) }
    }

    BackHandler(enabled = selection.active) { selection.clear() }

    val grid = rememberLazyGridState()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            run {
                HidingTitleBar(
                    title = if (selection.active) {
                        stringResource(R.string.select_title)
                    } else {
                        stringResource(R.string.trash_title)
                    },
                    grid = grid.takeIf { count > 0 },
                    selection = if (selection.active) {
                        SelectionTools(
                            allSelected = selection.isFull(count),
                            onClose = selection::clear,
                            onSelectAll = {
                                selection.selectAll(model?.allIds().orEmpty())
                            },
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
            }
        },
        bottomBar = {
            run {
                RisingBar(selection.active) {
                    SelectionTray(
                        selection.ids.toList(),
                        viewModel::thumbnailFile,
                        listOf(
                            BarAction(Icons.Outlined.RestoreFromTrash, stringResource(R.string.trash_restore)) {
                                viewModel.restore(selection.ids) { report(R.plurals.trash_restored, it) }
                                selection.clear()
                            },
                            BarAction(
                                Icons.Outlined.DeleteForever,
                                stringResource(R.string.trash_delete_now),
                                destructive = true
                            ) {
                                confirmDelete = true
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
            if (model?.count == 0) {
                EmptyState(Icons.Outlined.Delete, stringResource(R.string.trash_empty), Modifier.padding(top = top))
            } else {
                MediaGrid(
                    model = model ?: GridModel.Empty,
                    columns = SHAPED_COLUMNS,
                    selection = selection.ids,
                    dragSelect = selection,
                    state = grid,
                    thumbnailFor = viewModel::thumbnailFile,
                    onClick = { item -> if (selection.active) selection.toggle(item.id) else onOpenItem(item.id) },
                    onLongClick = { selection.toggle(it.id) },
                    showBackupBadge = false,
                    contentPadding = PaddingValues(top = top, bottom = bottom),
                    header = {
                        Text(
                            if (trashDays == 0) {
                                stringResource(R.string.trash_retention)
                            } else {
                                pluralStringResource(R.plurals.trash_retention_days, trashDays, trashDays)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmSheet(
            title = stringResource(R.string.trash_delete_title),
            text = pluralStringResource(R.plurals.trash_delete_body, selection.count, selection.count),
            confirmLabel = stringResource(R.string.trash_delete_confirm),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.deleteNow(selection.ids) { report(R.plurals.trash_deleted, it) }
                selection.clear()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
