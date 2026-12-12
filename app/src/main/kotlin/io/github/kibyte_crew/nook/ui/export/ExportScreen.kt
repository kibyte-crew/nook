package io.github.kibyte_crew.nook.ui.export

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.export.ExportState
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.OrbitRing
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.SuccessGreen
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.settings.ChoiceSheet
import io.github.kibyte_crew.nook.ui.settings.Group
import io.github.kibyte_crew.nook.ui.settings.SettingRow

/** Pick what to take out, set a password for this one export, choose a folder, go. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(onBack: () -> Unit, viewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val count by viewModel.itemCount.collectAsStateWithLifecycle()
    var choosingSplit by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        uri?.let { chosen -> viewModel.edit { it.copy(folder = chosen) } }
    }
    val running = state is ExportState.Running
    // Leaving would not stop it, but the result would be missed.
    BackHandler(enabled = running) {}

    Scaffold(topBar = { StatusStrip() }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            LargeTitleBar(
                stringResource(R.string.export_title),
                navigationIcon = {
                    if (!running) {
                        IconButton(onClick = {
                            viewModel.finish()
                            onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                        }
                    }
                },
                painted = false
            )
            when (val now = state) {
                ExportState.Idle -> {
                    Text(
                        stringResource(R.string.export_intro),
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Group(R.string.export_what, step = 1) {
                        SettingRow(
                            Icons.Outlined.PhotoLibrary,
                            stringResource(R.string.export_everything),
                            pluralStringResource(R.plurals.export_items, count, count),
                            trailing = { RadioButton(form.everything, onClick = null) }
                        ) { viewModel.edit { it.copy(everything = true) } }
                        SettingRow(
                            Icons.Outlined.PhotoAlbum,
                            stringResource(R.string.export_albums),
                            trailing = { RadioButton(!form.everything, onClick = null) }
                        ) { viewModel.edit { it.copy(everything = false) } }
                        if (!form.everything) {
                            albums.forEach { summary ->
                                val id = summary.album.id.value
                                val on = id in form.albums
                                SettingRow(
                                    Icons.Outlined.Folder,
                                    summary.album.name,
                                    pluralStringResource(R.plurals.export_items, summary.itemCount, summary.itemCount),
                                    trailing = { Checkbox(on, onCheckedChange = null) }
                                ) {
                                    viewModel.edit { it.copy(albums = if (on) it.albums - id else it.albums + id) }
                                }
                            }
                        }
                    }
                    Group(R.string.export_where, step = 2) {
                        SettingRow(
                            Icons.Outlined.Inventory2,
                            stringResource(R.string.export_folder),
                            form.folder?.let(::folderName) ?: stringResource(R.string.export_folder_none)
                        ) { picker.launch(null) }
                        SettingRow(
                            Icons.Outlined.Splitscreen,
                            stringResource(R.string.export_split),
                            stringResource(R.string.export_split_value, form.splitGb)
                        ) { choosingSplit = true }
                    }
                    Group(R.string.export_password_group, step = 3) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PasswordField(form.password, stringResource(R.string.export_password)) { text ->
                                viewModel.edit { it.copy(password = text) }
                            }
                            PasswordField(form.confirm, stringResource(R.string.export_password_again)) { text ->
                                viewModel.edit { it.copy(confirm = text) }
                            }
                            val problem = when {
                                form.password.isNotEmpty() && !form.passwordOk ->
                                    stringResource(R.string.export_password_short, MIN_PASSWORD)
                                form.confirm.isNotEmpty() && !form.matches -> stringResource(
                                    R.string.export_password_differs
                                )
                                else -> null
                            }
                            Text(
                                problem ?: stringResource(R.string.export_password_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (problem != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    VoltButton(
                        stringResource(R.string.export_start),
                        viewModel::start,
                        Modifier.padding(vertical = 24.dp).fillMaxWidth(),
                        enabled = form.ready
                    )
                }
                is ExportState.Running -> Progress(
                    now,
                    onCancel = viewModel::cancel
                )
                is ExportState.Done -> Result(
                    success = true,
                    title = pluralStringResource(R.plurals.export_done, now.files, now.items, now.files),
                    body = stringResource(R.string.export_done_body),
                    onDone = {
                        viewModel.finish()
                        onBack()
                    }
                )
                is ExportState.Failed -> Result(
                    success = false,
                    title = stringResource(R.string.export_failed),
                    body = stringResource(
                        when (now.why) {
                            ExportState.Why.NOTHING -> R.string.export_failed_nothing
                            ExportState.Why.DOWNLOAD -> R.string.export_failed_download
                            ExportState.Why.WRITE -> R.string.export_failed_write
                            ExportState.Why.OTHER -> R.string.export_failed_other
                        }
                    ),
                    onDone = viewModel::finish
                )
            }
        }
    }

    if (choosingSplit) {
        ChoiceSheet(
            title = stringResource(R.string.export_split),
            options = SPLIT_CHOICES_GB,
            selected = form.splitGb,
            label = { stringResource(R.string.export_split_value, it) },
            note = stringResource(R.string.export_split_body),
            onSelect = { gb -> viewModel.edit { it.copy(splitGb = gb) } },
            onDismiss = { choosingSplit = false }
        )
    }
}

@Composable
private fun PasswordField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
    )
}

@Composable
private fun Progress(state: ExportState.Running, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        VoltHeading(stringResource(R.string.export_working), size = 32.sp)
        if (state.total > 0) {
            val fraction = state.done.toFloat() / state.total
            OrbitRing(Modifier.progressSemantics(fraction)) {
                // Held to the ring's size at large font settings.
                val size = PERCENT_SP / LocalDensity.current.fontScale.coerceAtLeast(1f)
                VoltHeading(
                    stringResource(R.string.export_percent, (fraction * 100).toInt()),
                    size = size.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                stringResource(R.string.export_progress, state.done, state.total),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            OrbitRing(Modifier.progressSemantics())
        }
        Text(
            stringResource(R.string.export_keep_open),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        VoltButton(stringResource(R.string.action_cancel), onCancel, Modifier.fillMaxWidth(), destructive = true)
    }
}

@Composable
private fun Result(success: Boolean, title: String, body: String, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier.size(
                88.dp
            ).clip(RoundedCornerShape(30.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            Alignment.Center
        ) {
            Icon(
                if (success) Icons.Rounded.Check else Icons.Outlined.Inventory2,
                null,
                Modifier.size(44.dp),
                if (success) SuccessGreen else MaterialTheme.colorScheme.error
            )
        }
        VoltHeading(title, size = 32.sp)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        VoltButton(stringResource(R.string.restore_continue), onDone, Modifier.fillMaxWidth())
    }
}

private const val PERCENT_SP = 56f

/** `Download/Backups` from the picker's own folder id. */
private fun folderName(tree: Uri): String =
    DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifBlank { "/" }
