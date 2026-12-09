package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.ui.designsystem.BigNumberHeader
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Details of one item: when it was taken, then a row for every fact, then Compress. */
@Composable
fun ItemInfoSheet(item: Item, onDismiss: () -> Unit, onCompress: (() -> Unit)? = null) {
    BottomSheet(onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            When(item)
            Facts(item)
            // Offered only for items that are still as they were added.
            val compress = onCompress?.takeIf { item.processingState == ProcessingState.KEPT_AS_IS }
            if (compress != null) {
                VoltButton(
                    stringResource(R.string.compress_action),
                    { close(compress) },
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)
                )
            }
        }
    }
}

/** The day in big numbers, the month, year and weekday, and the time. */
@Composable
private fun When(item: Item) {
    val locale = LocalLocale.current.platformLocale
    val date = Instant.ofEpochMilli(item.displayTime).atZone(ZoneId.systemDefault()).toLocalDate()
    val pattern = if (date.year == LocalDate.now().year) "MMMM · EEEE" else "MMMM yyyy · EEEE"
    val label = if (item.capturedAt != null) R.string.info_taken else R.string.info_added
    BigNumberHeader(
        "%02d".format(date.dayOfMonth),
        DateTimeFormatter.ofPattern(pattern, locale).format(date),
        stringResource(label) + " · " + Format.time(item.displayTime),
        Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun Facts(item: Item) {
    val original = item.originalSizeBytes?.takeIf { item.processingState == ProcessingState.DONE }
    Fact(stringResource(R.string.info_size), Format.bytes(item.mediaSizeBytes))
    val saving = when (item.processingState) {
        ProcessingState.PENDING, ProcessingState.PROCESSING -> stringResource(R.string.processing_waiting)

        ProcessingState.DONE ->
            original
                ?.takeIf { it > 0 }
                ?.let { stringResource(R.string.processing_percent, 100 - item.mediaSizeBytes * 100 / it) }
                ?: stringResource(R.string.processing_done)

        ProcessingState.KEPT_AS_IS -> stringResource(R.string.processing_none)
    }
    Fact(stringResource(R.string.info_compression), saving)
    if (original != null && original > 0) Fact(stringResource(R.string.info_was_label), Format.bytes(original))
    Fact(stringResource(R.string.info_dimensions), "${item.width} × ${item.height}")
    if (item.kind == ItemKind.VIDEO) {
        item.durationMs?.let { Fact(stringResource(R.string.info_duration), Format.duration(it)) }
    } else {
        val megapixels = item.width.toLong() * item.height / PIXELS_PER_MEGAPIXEL
        Fact(stringResource(R.string.info_resolution), stringResource(R.string.info_megapixels, megapixels))
    }
    Fact(stringResource(R.string.info_format), item.mediaExt.uppercase())
    val backup = when (item.backupState) {
        BackupState.BACKED_UP -> R.string.backup_done
        BackupState.UPLOADING, BackupState.VERIFYING, BackupState.QUEUED -> R.string.backup_uploading
        else -> R.string.backup_none
    }
    Fact(stringResource(R.string.info_backup), stringResource(backup))
    val lat = item.latitude
    val lon = item.longitude
    if (lat != null && lon != null) {
        Fact(stringResource(R.string.info_location), Format.coordinates(lat, lon))
    }
    // The name it had when it was added, if it is still kept. The vault's own file name is an id.
    item.sourceName.takeIf { it.isNotBlank() }?.let {
        SelectionContainer { Fact(stringResource(R.string.info_name), it) }
    }
}

/** A small label with its value at the other end, over a hairline. */
@Composable
private fun Fact(label: String, value: String) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoltLabel(label, color = Volt.TextDim, size = 11.sp, maxLines = 1)
            // Long values, like a file name, wrap instead of running into the label.
            VoltLabel(value, Modifier.weight(1f), color = Volt.Text, size = 13.sp, maxLines = 3, align = TextAlign.End)
        }
        androidx.compose.material3.HorizontalDivider(color = Volt.Divider)
    }
}

private const val PIXELS_PER_MEGAPIXEL = 1_000_000f
