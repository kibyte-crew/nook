package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.faces.DownloadFacesSheet
import io.github.kibyte_crew.nook.ui.faces.FaceProgress
import io.github.kibyte_crew.nook.ui.faces.fraction

/** The AI tab: a group for each feature, and what they all promise. */
@Composable
internal fun AiSection(
    onOpenFaces: () -> Unit,
    onNamePeople: () -> Unit,
    onCheckFaces: () -> Unit,
    viewModel: AiViewModel = hiltViewModel()
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val questions by viewModel.questions.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val on = status != FaceStatus.Off
    val unnamed = people.count { it.name.isBlank() }
    // Nothing to open while the models are still on their way, unless a restore brought people back.
    val fetching = status is FaceStatus.Downloading || status == FaceStatus.DownloadFailed

    Group(R.string.faces_setting) {
        SettingRow(
            Icons.Outlined.Face,
            stringResource(R.string.faces_setting),
            stringResource(R.string.faces_setting_body),
            trailing = { Switch(on, onCheckedChange = null) }
        ) { asking = true }
        Appearing(on) {
            SettingRow(
                Icons.Outlined.Info,
                stringResource(R.string.faces_status),
                statusText(status),
                below = status.fraction()?.let { { FaceProgress(it, Modifier.padding(top = 8.dp)) } },
                onClick = if (status == FaceStatus.DownloadFailed) viewModel::retry else null
            )
        }
        Appearing(on && (!fetching || people.isNotEmpty())) {
            SettingRow(
                Icons.Outlined.Group,
                stringResource(R.string.faces_open),
                peopleText(people.size, status),
                onClick = onOpenFaces
            )
        }
        Appearing(on && unnamed > 0) {
            SettingRow(
                Icons.Outlined.Edit,
                stringResource(R.string.faces_name_people),
                pluralStringResource(R.plurals.faces_without_name, unnamed, unnamed),
                onClick = onNamePeople
            )
        }
        Appearing(on && questions > 0) {
            SettingRow(
                Icons.Outlined.CheckCircle,
                stringResource(R.string.faces_check),
                pluralStringResource(R.plurals.faces_to_answer, questions, questions),
                onClick = onCheckFaces
            )
        }
    }
    Group(R.string.settings_privacy) {
        SettingRow(
            Icons.Outlined.Lock,
            stringResource(R.string.faces_local),
            stringResource(R.string.faces_local_body)
        )
    }

    if (asking && !on) DownloadFacesSheet({ asking = false }, viewModel)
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

/** A row that slides open when it has something to say, and closes when it hasn't. */
@Composable
private fun Appearing(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        enter = expandVertically(tween(MOTION_MS)) + fadeIn(tween(MOTION_MS)),
        exit = shrinkVertically(tween(MOTION_MS)) + fadeOut(tween(MOTION_MS))
    ) { content() }
}

@Composable
private fun peopleText(count: Int, status: FaceStatus): String = when {
    count == 0 -> stringResource(R.string.faces_open_body)
    status is FaceStatus.Ready -> pluralStringResource(R.plurals.faces_people, count, count)
    else -> pluralStringResource(R.plurals.faces_people_so_far, count, count)
}
