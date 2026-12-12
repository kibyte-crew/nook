package io.github.kibyte_crew.nook.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.ui.designsystem.AskNotificationPermission
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.CompressionStatus
import io.github.kibyte_crew.nook.ui.designsystem.OrbitRing
import io.github.kibyte_crew.nook.ui.designsystem.QualityPicker
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import kotlinx.coroutines.delay

/**
 * Hosts the import sheets and returns the function that starts an import: pick a quality, then
 * pick files in the system photo picker. No storage permission is needed.
 */
@Composable
fun rememberImportLauncher(
    decoy: Boolean,
    viewModel: ImportViewModel = hiltViewModel(key = if (decoy) "import-other" else "import")
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris -> viewModel.onPicked(uris) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }

    AskNotificationPermission(
        needed = (state as? ImportUiState.Compressing)?.summary?.queuedVideos == true,
        onAsking = viewModel::onPermissionAsking,
        onAnswered = viewModel::onPermissionAnswered
    )

    if (choosing) {
        QualitySheet(
            initial = defaultQuality,
            onChoose = { quality ->
                choosing = false
                viewModel.onPickerOpening(quality)
                launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
            },
            onDismiss = { choosing = false }
        )
    }
    when (val s = state) {
        ImportUiState.Idle -> Unit
        is ImportUiState.Running -> ImportProgressSheet(s, onCancel = viewModel::cancel)
        is ImportUiState.Done -> ImportSummarySheet(s.summary, onDismiss = viewModel::dismiss)
        is ImportUiState.Compressing -> CompressionSheet(s, onDismiss = viewModel::dismiss)
        is ImportUiState.OriginalsNote -> OriginalsNoteSheet(s.added, onDismiss = viewModel::dismissNote)
    }
    return { choosing = true }
}

@Composable
private fun QualitySheet(initial: MediaQuality, onChoose: (MediaQuality) -> Unit, onDismiss: () -> Unit) {
    var quality by rememberSaveable { mutableStateOf(initial) }
    BottomSheet(onDismiss, stringResource(R.string.action_import)) { close ->
        QualityPicker(quality, { quality = it }, Modifier.padding(horizontal = 24.dp))
        SheetActions(
            confirmLabel = stringResource(R.string.import_choose),
            onConfirm = { close { onChoose(quality) } },
            onCancel = { close(onDismiss) }
        )
    }
}

/** Stays while photos are compressed; closes itself only after a clean finish. */
@Composable
private fun CompressionSheet(state: ImportUiState.Compressing, onDismiss: () -> Unit) {
    // Anything skipped or failed during the import itself needs reading.
    val clean = !state.summary.hasNotes
    BottomSheet(onDismiss) { close ->
        CompressionStatus(state.progress)
        if (!clean) {
            Text(importSummaryText(state.summary), modifier = Modifier.padding(horizontal = 24.dp))
        }
        // Stays open if something wasn't compressed, so the reasons can be read.
        if (state.progress.finished && clean && state.progress.skipped.isEmpty()) {
            LaunchedEffect(Unit) {
                delay(CLOSE_AFTER_RESULT_MS)
                close(onDismiss)
            }
        }
        SheetActions(stringResource(R.string.action_close), { close(onDismiss) })
    }
}

private const val CLOSE_AFTER_RESULT_MS = 2_500L
private val RING = 96.dp

@Composable
fun ImportProgressSheet(state: ImportUiState.Running, onCancel: () -> Unit) {
    BottomSheet(onDismiss = {}, title = stringResource(R.string.import_title), dismissible = false) { _ ->
        OrbitRing(Modifier.align(Alignment.CenterHorizontally).size(RING))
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
private fun OriginalsNoteSheet(added: Int, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, pluralStringResource(R.plurals.import_added, added, added)) { close ->
        Text(stringResource(R.string.import_originals_note), modifier = Modifier.padding(horizontal = 24.dp))
        SheetActions(stringResource(R.string.action_ok), { close(onDismiss) })
    }
}

@Composable
fun importSummaryText(summary: ImportSummary): String = buildList {
    // "0 items added" only matters when there is nothing else to say.
    val nothingElse = !summary.hasNotes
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
