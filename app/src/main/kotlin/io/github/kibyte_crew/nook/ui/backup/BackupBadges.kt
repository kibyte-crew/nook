package io.github.kibyte_crew.nook.ui.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.ui.designsystem.LocalBackupBadges
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class BackupBadgesViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val on = settings.settings.map { it.backupEnabled && it.backupAccount != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}

/** Turns backup badges on in [content]. Never in the decoy vault, which has no backup. */
@Composable
fun WithBackupBadges(
    decoy: Boolean,
    viewModel: BackupBadgesViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
    val on by viewModel.on.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalBackupBadges provides (on && !decoy), content = content)
}
