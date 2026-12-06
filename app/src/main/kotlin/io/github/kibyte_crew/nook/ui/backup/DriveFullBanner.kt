package io.github.kibyte_crew.nook.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.DriveCheck
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.ui.designsystem.LocalBackupBadges
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class DriveFullViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val full = settings.settings
        .map {
            it.backupEnabled && (it.backupProblem == DriveCheck.DRIVE_FULL || it.driveCheck == DriveCheck.DRIVE_FULL)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}

/** Says so when Drive has no room left. Nothing in the decoy vault or with backup off. */
@Composable
fun DriveFullBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DriveFullViewModel = hiltViewModel()
) {
    val full by viewModel.full.collectAsStateWithLifecycle()
    if (!full || !LocalBackupBadges.current) return
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shadowElevation = 3.dp
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.CloudOff, null, Modifier.size(22.dp))
            Text(
                stringResource(R.string.drive_full_banner),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onOpen) { Text(stringResource(R.string.drive_full_open)) }
        }
    }
}
