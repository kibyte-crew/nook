package io.github.kibyte_crew.nook.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions

/**
 * Hosts the import progress sheet and returns a function that opens the system photo picker.
 * No storage permission is needed.
 */
@Composable
fun rememberImportLauncher(viewModel: ImportViewModel = hiltViewModel()): () -> Unit {
    val launcher = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris -> viewModel.onPicked(uris) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val s = state) {
        ImportUiState.Idle -> Unit
        is ImportUiState.Running -> ImportProgressSheet(s, onCancel = viewModel::cancel)
        is ImportUiState.Done -> ImportSummarySheet(s.summary, onDismiss = viewModel::dismiss)
    }
    return {
        viewModel.onPickerOpening()
        launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
    }
}

@Composable
fun ImportProgressSheet(state: ImportUiState.Running, onCancel: () -> Unit) {
    BottomSheet(onDismiss = {}, title = stringResource(R.string.import_title), dismissible = false) { _ ->
        LinearProgressIndicator(
            progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        Text(
            stringResource(R.string.import_progress, (state.done + 1).coerceAtMost(state.total), state.total),
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        SheetActions(onCancel = onCancel)
    }
}

@Composable
fun ImportSummarySheet(summary: ImportSummary, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.import_complete_title)) { close ->
        Text(importSummaryText(summary), modifier = Modifier.padding(horizontal = 24.dp))
        SheetActions(stringResource(R.string.action_ok), { close(onDismiss) })
    }
}

@Composable
fun importSummaryText(summary: ImportSummary): String = buildList {
    // "0 items added" only matters when there is nothing else to say.
    val nothingElse = summary.copy(added = 0, addedIds = emptyList()) == ImportSummary()
    if (summary.added > 0 || nothingElse) {
        add(pluralStringResource(R.plurals.import_added, summary.added, summary.added))
    }
    if (summary.alreadyInVault > 0) {
        add(pluralStringResource(R.plurals.import_duplicates, summary.alreadyInVault, summary.alreadyInVault))
    }
    if (summary.inTrash > 0) add(pluralStringResource(R.plurals.import_in_trash, summary.inTrash, summary.inTrash))
    if (summary.failed > 0) add(pluralStringResource(R.plurals.import_failed, summary.failed, summary.failed))
    if (summary.unsupported > 0) {
        add(pluralStringResource(R.plurals.import_unsupported, summary.unsupported, summary.unsupported))
    }
    if (summary.stoppedForSpace) add(stringResource(R.string.import_out_of_space))
}.joinToString("\n")
