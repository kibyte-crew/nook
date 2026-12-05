package io.github.kibyte_crew.nook.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FailedUnlockViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    /** How many, and when the last one was; null when there is nothing to tell. */
    val failed = settings.settings
        .map { s -> (s.failedUnlocks to s.lastFailedUnlockAt).takeIf { s.failedUnlocks > 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun seen() {
        viewModelScope.launch { settings.clearFailedUnlocks() }
    }
}

/** Told once, after getting in. */
@Composable
fun FailedUnlockNotice(viewModel: FailedUnlockViewModel = hiltViewModel()) {
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val (count, at) = failed ?: return
    ConfirmSheet(
        title = pluralStringResource(R.plurals.failed_unlocks_title, count, count),
        text = stringResource(R.string.failed_unlocks_body, Format.date(at), Format.time(at)),
        confirmLabel = stringResource(R.string.action_ok),
        onConfirm = viewModel::seen,
        onDismiss = viewModel::seen
    )
}
