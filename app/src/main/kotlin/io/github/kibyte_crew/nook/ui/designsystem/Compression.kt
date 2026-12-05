package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.repository.CompressionProgress

/** Original or Compressed, as two cards side by side. */
@Composable
fun QualityPicker(selected: MediaQuality, onSelect: (MediaQuality) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QualityCard(
            MediaQuality.ORIGINAL,
            R.string.quality_original,
            R.string.quality_original_body,
            selected,
            onSelect
        )
        QualityCard(
            MediaQuality.COMPRESSED,
            R.string.quality_compressed,
            R.string.quality_compressed_body,
            selected,
            onSelect
        )
    }
}

@Composable
private fun RowScope.QualityCard(
    quality: MediaQuality,
    title: Int,
    body: Int,
    selected: MediaQuality,
    onSelect: (MediaQuality) -> Unit
) {
    val chosen = quality == selected
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerHighest)
            .border(2.dp, if (chosen) colors.primary else Color.Transparent, RoundedCornerShape(18.dp))
            .selectable(selected = chosen, role = Role.RadioButton) { onSelect(quality) }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/**
 * What a sheet shows while photos are compressed: progress, the battery notice or the result.
 * The caller provides the buttons.
 */
@Composable
fun CompressionStatus(progress: CompressionProgress) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val battery = progress.waitingForBattery
        when {
            progress.finished -> {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Headline(
                    stringResource(R.string.compression_result, progress.compressed, progress.total)
                )
                val kept = progress.total - progress.compressed
                if (progress.savedBytes > 0) {
                    Detail(stringResource(R.string.compression_saved, Format.bytes(progress.savedBytes)))
                }
                if (kept > 0) Detail(pluralStringResource(R.plurals.compression_kept, kept, kept))
            }

            battery != null -> {
                Icon(
                    Icons.Outlined.BatteryAlert,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(48.dp)
                )
                Headline(stringResource(R.string.compression_battery_low))
                Detail(stringResource(R.string.compression_battery_body, battery))
            }

            else -> {
                Headline(stringResource(R.string.compression_running))
                LinearProgressIndicator(
                    progress = { progress.done.toFloat() / progress.total },
                    modifier = Modifier.fillMaxWidth()
                )
                Detail(stringResource(R.string.compression_count, progress.done, progress.total))
                Detail(stringResource(R.string.compression_background))
            }
        }
    }
}

@Composable
private fun Headline(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

@Composable
private fun Detail(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}
