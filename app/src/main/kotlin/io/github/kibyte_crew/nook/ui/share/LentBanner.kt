package io.github.kibyte_crew.nook.ui.share

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import kotlinx.coroutines.delay

/** Says copies are out in the gallery, for how long, and takes them back. */
@Composable
fun LentBanner(modifier: Modifier = Modifier, viewModel: LendViewModel = hiltViewModel()) {
    val lent by viewModel.lent.collectAsStateWithLifecycle()
    val shown = lent ?: return
    val seconds by produceState(0L, shown) {
        while (true) {
            value = ((shown.expiresAtMillis - viewModel.now()) / 1_000).coerceAtLeast(0)
            delay(1_000)
        }
    }
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Timer, null, Modifier.size(22.dp))
            Text(
                pluralStringResource(R.plurals.lent_count, shown.count, shown.count) + " · " +
                    DateUtils.formatElapsedTime(seconds),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = viewModel::removeAll) { Text(stringResource(R.string.lent_remove)) }
        }
    }
}
