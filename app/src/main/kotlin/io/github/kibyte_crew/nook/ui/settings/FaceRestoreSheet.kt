package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions

/** Asked after a restore that brought faces back. Closing it leaves the question for next time. */
@Composable
fun FaceRestoreSheet(viewModel: AiViewModel = hiltViewModel()) {
    val restored by viewModel.restored.collectAsStateWithLifecycle()
    var closed by rememberSaveable { mutableStateOf(false) }
    if (!restored || closed) return
    BottomSheet({ closed = true }, stringResource(R.string.faces_restore_title)) { close ->
        Text(
            stringResource(R.string.faces_restore_body, Format.bytes(viewModel.downloadBytes)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        SheetActions(
            confirmLabel = stringResource(R.string.faces_restore_allow),
            onConfirm = { close(viewModel::turnOn) },
            onCancel = { close(viewModel::declineRestored) },
            cancelLabel = stringResource(R.string.faces_restore_decline)
        )
    }
}
