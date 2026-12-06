package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.sync.Fetched

/** A file on its way from Drive, or why it didn't come. */
sealed interface Download {
    data class Running(val progress: Float) : Download

    data class Failed(val why: Fetched.Why) : Download

    data object Done : Download
}

/** Over the thumbnail while the full file isn't here. */
@Composable
internal fun DownloadStatus(download: Download?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (download == Download.Done) return
    Column(
        modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (download is Download.Failed) {
            Text(stringResource(download.why.message()), color = Color.White, textAlign = TextAlign.Center)
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry), color = Color.White) }
        } else {
            val progress = (download as? Download.Running)?.progress ?: 0f
            if (progress > 0f) {
                CircularProgressIndicator(progress = { progress }, Modifier.size(40.dp), color = Color.White)
            } else {
                CircularProgressIndicator(Modifier.size(40.dp), color = Color.White)
            }
            Text(stringResource(R.string.download_running), color = Color.White)
        }
    }
}

private fun Fetched.Why.message() = when (this) {
    Fetched.Why.OFFLINE -> R.string.download_offline
    Fetched.Why.NOT_CONNECTED -> R.string.download_not_connected
    Fetched.Why.GONE -> R.string.download_gone
    Fetched.Why.NO_SPACE -> R.string.download_no_space
    Fetched.Why.OTHER -> R.string.download_failed
}
