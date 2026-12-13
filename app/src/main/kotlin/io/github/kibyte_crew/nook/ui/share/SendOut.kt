package io.github.kibyte_crew.nook.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ExportRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.disguise.Disguise
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Copies being made, one after another. */
data class SendProgress(val done: Int, val total: Int)

sealed interface SendResult {
    data class Share(val files: List<File>) : SendResult

    data class Saved(val count: Int, val total: Int) : SendResult
}

/** Taking several items out of the vault: to another app, or to the phone's gallery. */
@HiltViewModel
class SendViewModel @Inject constructor(
    private val items: ItemRepository,
    private val export: ExportRepository,
    private val appLock: AppLock
) : ViewModel() {
    private val _progress = MutableStateFlow<SendProgress?>(null)
    val progress = _progress.asStateFlow()

    private val _result = MutableStateFlow<SendResult?>(null)
    val result = _result.asStateFlow()

    private var job: Job? = null

    suspend fun countOnlyInDrive(ids: List<ItemId>): Int = items.countOnlyInDrive(ids)

    fun share(ids: List<ItemId>) = run(ids.size) { step ->
        val files = items.getItems(ids).mapNotNull { export.copyForSharing(it).also { step() } }
        SendResult.Share(files)
    }

    fun save(ids: List<ItemId>) = run(ids.size) { step ->
        val saved = items.getItems(ids).count { item -> (export.saveToPhone(item) != null).also { step() } }
        SendResult.Saved(saved, ids.size)
    }

    private fun run(total: Int, work: suspend (step: () -> Unit) -> SendResult) {
        if (job?.isActive == true) return
        _progress.value = SendProgress(0, total)
        job = viewModelScope.launch {
            var done = 0
            _result.value = work { _progress.value = SendProgress(++done, total) }
            _progress.value = null
        }
    }

    fun cancel() {
        job?.cancel()
        _progress.value = null
    }

    fun handled() {
        _result.value = null
    }

    /** The system's share sheet must not lock Nook. */
    fun onShareOpening() = appLock.beginExternalFlow(ExternalFlow.SHARE_SHEET)

    fun onShareClosed() = appLock.endExternalFlow()
}

/** What a selection's Share and Save buttons call. */
class SendOut(val share: (Set<ItemId>) -> Unit, val save: (Set<ItemId>) -> Unit)

/** Confirms, shows progress and reports. [onStarted] is told once the user has said yes. */
@Composable
fun rememberSendOut(onStarted: () -> Unit, viewModel: SendViewModel = hiltViewModel()): SendOut {
    val context = LocalContext.current
    val resources = LocalResources.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var sharing by remember { mutableStateOf<List<ItemId>?>(null) }
    var saving by remember { mutableStateOf<List<ItemId>?>(null) }
    val launcher = rememberLauncherForActivityResult(StartActivityForResult()) { viewModel.onShareClosed() }
    val tooMany = stringResource(R.string.share_too_many, MAX_SHARE)

    fun tell(message: String) = Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()

    LaunchedEffect(result) {
        when (val r = result) {
            null -> return@LaunchedEffect
            is SendResult.Share -> if (r.files.isEmpty()) {
                tell(resources.getString(R.string.share_out_failed))
            } else {
                viewModel.onShareOpening()
                launcher.launch(chooser(context, r.files))
            }
            is SendResult.Saved -> tell(
                if (r.count == r.total) {
                    resources.getQuantityString(R.plurals.saved_count, r.count, r.count)
                } else {
                    resources.getString(R.string.save_partly, r.count, r.total)
                }
            )
        }
        viewModel.handled()
    }

    sharing?.let { ids ->
        ConfirmSheet(
            title = pluralStringResource(R.plurals.share_out_many, ids.size, ids.size),
            text = stringResource(R.string.share_out_body),
            confirmLabel = stringResource(R.string.viewer_share),
            onConfirm = {
                sharing = null
                viewModel.share(ids)
                onStarted()
            },
            onDismiss = { sharing = null }
        )
    }
    saving?.let { ids ->
        val away by produceState(0, ids) { value = viewModel.countOnlyInDrive(ids) }
        val download = pluralStringResource(R.plurals.save_out_download, away, away)
        ConfirmSheet(
            title = pluralStringResource(R.plurals.save_out_many, ids.size, ids.size),
            text = stringResource(R.string.save_out_body) + if (away > 0) "\n\n$download" else "",
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = {
                saving = null
                viewModel.save(ids)
                onStarted()
            },
            onDismiss = { saving = null }
        )
    }
    progress?.let { SendingDialog(it, viewModel::cancel) }

    return SendOut(
        share = { if (it.size > MAX_SHARE) tell(tooMany) else sharing = it.toList() },
        save = { saving = it.toList() }
    )
}

@Composable
internal fun SendingDialog(progress: SendProgress, onCancel: () -> Unit) {
    AlertDialog(
        // Only the button stops it, so a stray tap doesn't.
        onDismissRequest = {},
        title = { Text(stringResource(R.string.send_preparing)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.send_progress, progress.done, progress.total))
                LinearProgressIndicator(
                    progress = { progress.done.toFloat() / progress.total },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } }
    )
}

/** Android can't carry an unlimited list of files to another app. */
private const val MAX_SHARE = 100

private fun chooser(context: Context, files: List<File>): Intent {
    val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.share", it) })
    val types = uris.map { context.contentResolver.getType(it) ?: "*/*" }.distinct()
    val family = types.map { it.substringBefore('/') }.distinct().singleOrNull()
    val type = types.singleOrNull() ?: family?.let { "$it/*" } ?: "*/*"
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    send.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    // Sharing back into Nook would be pointless.
    return Intent.createChooser(send, null)
        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, Disguise.shareTargets(context))
}
