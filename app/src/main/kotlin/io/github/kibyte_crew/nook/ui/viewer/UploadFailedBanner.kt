package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.WarningAmber

/** Over a photo or video whose upload to Drive has failed. */
@Composable
internal fun UploadFailedBanner(reason: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.SyncProblem, null, Modifier.size(24.dp), WarningAmber)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.upload_failed_title), color = Color.White)
            Text(
                stringResource(reasonText(reason)),
                color = Color.White.copy(alpha = 0.7f),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
            )
        }
        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry), color = Color.White) }
    }
}

private fun reasonText(reason: String?) = when {
    reason == "file missing" -> R.string.upload_failed_missing
    reason?.startsWith("drive") == true -> R.string.upload_failed_drive
    else -> R.string.upload_failed_other
}
