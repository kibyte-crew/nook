package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LocalAccentBrush

/** Details of one item: when, how much space it takes and what compression did, then the rest. */
@Composable
fun ItemInfoSheet(item: Item, onDismiss: () -> Unit, onCompress: (() -> Unit)? = null) {
    BottomSheet(onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Heading(item)
            // Offered only for items that are still as they were added.
            val compress = onCompress?.takeIf { item.processingState == ProcessingState.KEPT_AS_IS }
            StorageCard(item, compress?.let { action -> { close(action) } })
            Tiles(item)
            DetailsCard(item)
        }
    }
}

@Composable
private fun Heading(item: Item) {
    Column(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
        Text(Format.date(item.displayTime), style = MaterialTheme.typography.headlineSmall)
        val label = if (item.capturedAt != null) R.string.info_taken else R.string.info_added
        Text(
            stringResource(label) + " · " + Format.time(item.displayTime),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageCard(item: Item, onCompress: (() -> Unit)?) {
    val original = item.originalSizeBytes?.takeIf { item.processingState == ProcessingState.DONE }
    val colors = MaterialTheme.colorScheme
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(stringResource(R.string.info_size))
                Text(
                    Format.bytes(item.mediaSizeBytes),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            val status = when (item.processingState) {
                ProcessingState.PENDING, ProcessingState.PROCESSING -> stringResource(R.string.processing_waiting)

                ProcessingState.DONE ->
                    original
                        ?.let { stringResource(R.string.processing_percent, 100 - item.mediaSizeBytes * 100 / it) }
                        ?: stringResource(R.string.processing_done)

                ProcessingState.KEPT_AS_IS -> stringResource(R.string.processing_none)
            }
            val done = item.processingState == ProcessingState.DONE
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color = if (done) colors.onPrimary else colors.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (done) colors.primary else colors.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        if (original != null && original > 0) {
            // How much of the original size is left.
            val left = (item.mediaSizeBytes.toFloat() / original).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceContainerLow)) {
                Box(Modifier.fillMaxWidth(left).fillMaxHeight().clip(CircleShape).background(LocalAccentBrush.current))
            }
            Label(stringResource(R.string.info_was, Format.bytes(original)))
        }
        if (onCompress != null) {
            FilledTonalButton(onClick = onCompress, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.compress_action))
            }
        }
    }
}

@Composable
private fun Tiles(item: Item) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        Tile(
            R.string.info_dimensions,
            "${item.width} × ${item.height}",
            Modifier.weight(DIMENSIONS_WEIGHT).fillMaxHeight()
        )
        if (item.kind == ItemKind.VIDEO) {
            item.durationMs?.let { Tile(R.string.info_duration, Format.duration(it), tile) }
        } else {
            val megapixels = item.width.toLong() * item.height / PIXELS_PER_MEGAPIXEL
            Tile(R.string.info_resolution, stringResource(R.string.info_megapixels, megapixels), tile)
        }
        Tile(R.string.info_format, item.mediaExt.uppercase(), tile)
    }
}

@Composable
private fun Tile(label: Int, value: String, modifier: Modifier) {
    Card(modifier, padding = 12) {
        Label(stringResource(label))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun DetailsCard(item: Item) {
    Card {
        val (icon, backup) = when (item.backupState) {
            BackupState.BACKED_UP -> Icons.Outlined.CloudDone to R.string.backup_done

            BackupState.UPLOADING, BackupState.VERIFYING, BackupState.QUEUED ->
                Icons.Outlined.CloudUpload to R.string.backup_uploading

            else -> Icons.Outlined.CloudOff to R.string.backup_none
        }
        DetailRow(icon, stringResource(R.string.info_backup), stringResource(backup))
        val lat = item.latitude
        val lon = item.longitude
        if (lat != null && lon != null) {
            DetailRow(Icons.Outlined.Place, stringResource(R.string.info_location), Format.coordinates(lat, lon))
        }
        // The vault's own name. Picker sources only offer meaningless names like "20.png".
        SelectionContainer {
            DetailRow(
                Icons.Outlined.InsertDriveFile,
                stringResource(R.string.info_name),
                "${item.id}.${item.mediaExt}"
            )
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column {
            Label(label)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Card(
    modifier: Modifier = Modifier.fillMaxWidth(),
    padding: Int = 16,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(padding.dp),
        verticalArrangement = Arrangement.spacedBy(if (padding > 12) 14.dp else 4.dp),
        content = content
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private const val DIMENSIONS_WEIGHT = 1.4f
private const val PIXELS_PER_MEGAPIXEL = 1_000_000f
