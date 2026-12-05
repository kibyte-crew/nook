package io.github.kibyte_crew.nook.ui.compress

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.AskNotificationPermission
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.CompressionStatus
import io.github.kibyte_crew.nook.ui.designsystem.LevelPicker
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions

/** The confirmation and progress for [CompressViewModel]; shows nothing until asked. */
@Composable
fun CompressSheets(viewModel: CompressViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AskNotificationPermission(
        needed = (state as? CompressState.Running)?.videos == true,
        onAsking = viewModel::onPermissionAsking,
        onAnswered = viewModel::onPermissionAnswered
    )
    when (val s = state) {
        CompressState.Hidden -> Unit

        CompressState.Nothing -> BottomSheet(viewModel::dismiss, stringResource(R.string.compress_nothing_title)) {
            Body(stringResource(R.string.compress_nothing_body))
            SheetActions(stringResource(R.string.action_close), { it(viewModel::dismiss) })
        }

        is CompressState.Confirm -> BottomSheet(
            viewModel::dismiss,
            pluralStringResource(R.plurals.compress_title, s.ids.size, s.ids.size)
        ) { close ->
            Body(stringResource(R.string.compress_body))
            LevelPicker(s.level, viewModel::choose, Modifier.padding(horizontal = 24.dp))
            if (s.skipped > 0) Body(pluralStringResource(R.plurals.compress_skipped, s.skipped, s.skipped))
            SheetActions(
                confirmLabel = stringResource(R.string.compress_action),
                onConfirm = viewModel::confirm,
                onCancel = { close(viewModel::dismiss) }
            )
        }

        is CompressState.Running -> BottomSheet(viewModel::dismiss) { close ->
            CompressionStatus(s.progress)
            SheetActions(stringResource(R.string.action_close), { close(viewModel::dismiss) })
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp)
    )
}
