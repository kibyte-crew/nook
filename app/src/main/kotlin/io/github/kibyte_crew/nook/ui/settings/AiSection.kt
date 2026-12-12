package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format

/** The AI tab: the face recognition switch, and what it is doing. */
@Composable
internal fun AiSection(viewModel: AiViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val on = status != FaceStatus.Off

    Group(R.string.settings_ai) {
        SettingRow(
            Icons.Outlined.Face,
            stringResource(R.string.faces_setting),
            stringResource(R.string.faces_setting_body),
            trailing = { Switch(on, onCheckedChange = null) }
        ) { asking = true }
        if (on) {
            SettingRow(
                Icons.Outlined.Info,
                stringResource(R.string.faces_status),
                statusText(status),
                onClick = if (status == FaceStatus.DownloadFailed) viewModel::retry else null
            )
        }
    }

    if (asking && !on) {
        val size = stringResource(R.string.faces_download_body, Format.bytes(viewModel.downloadBytes))
        val mobile = stringResource(R.string.faces_download_mobile)
        ConfirmSheet(
            title = stringResource(R.string.faces_download_title),
            text = if (viewModel.onMobileData()) "$size\n\n$mobile" else size,
            confirmLabel = stringResource(R.string.faces_download_confirm),
            onConfirm = {
                asking = false
                viewModel.turnOn()
            },
            onDismiss = { asking = false }
        )
    }
    if (asking && on) {
        ConfirmSheet(
            title = stringResource(R.string.faces_reset_title),
            text = stringResource(R.string.faces_reset_body),
            confirmLabel = stringResource(R.string.faces_reset_confirm),
            onConfirm = {
                asking = false
                viewModel.reset()
            },
            onDismiss = { asking = false },
            destructive = true
        )
    }
}

@Composable
private fun statusText(status: FaceStatus): String = when (status) {
    FaceStatus.Off -> ""
    is FaceStatus.Downloading -> stringResource(R.string.faces_downloading, status.percent)
    FaceStatus.DownloadFailed -> stringResource(R.string.faces_download_failed)
    is FaceStatus.Scanning -> stringResource(R.string.faces_scanning, status.done, status.total)
    FaceStatus.Paused -> stringResource(R.string.faces_paused)
    is FaceStatus.Waiting -> pluralStringResource(R.plurals.faces_waiting, status.left, status.left)
    is FaceStatus.Ready -> pluralStringResource(R.plurals.faces_ready, status.total, status.total)
}
