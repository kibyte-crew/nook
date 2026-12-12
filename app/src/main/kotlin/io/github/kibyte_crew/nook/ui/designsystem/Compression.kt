package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.media.KeptReason
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.CompressionProgress
import io.github.kibyte_crew.nook.data.repository.SkippedItem

/** Original or Compressed, as two cards side by side. */
@Composable
fun QualityPicker(selected: MediaQuality, onSelect: (MediaQuality) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ChoiceCard(R.string.quality_original, R.string.quality_original_body, selected == MediaQuality.ORIGINAL) {
            onSelect(MediaQuality.ORIGINAL)
        }
        ChoiceCard(R.string.quality_compressed, R.string.quality_compressed_body, selected == MediaQuality.COMPRESSED) {
            onSelect(MediaQuality.COMPRESSED)
        }
    }
}

/** High or Medium, for one run of compression. */
@Composable
fun LevelPicker(selected: CompressionLevel, onSelect: (CompressionLevel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_level), style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChoiceCard(R.string.level_high, R.string.level_high_short, selected == CompressionLevel.HIGH) {
                onSelect(CompressionLevel.HIGH)
            }
            ChoiceCard(R.string.level_medium, R.string.level_medium_short, selected == CompressionLevel.MEDIUM) {
                onSelect(CompressionLevel.MEDIUM)
            }
        }
    }
}

@Composable
private fun RowScope.ChoiceCard(title: Int, body: Int, chosen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerHighest)
            .border(2.dp, if (chosen) colors.primary else Color.Transparent, RoundedCornerShape(18.dp))
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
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
                if (progress.skipped.isNotEmpty()) StatsForNerds(progress.skipped)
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

            progress.pausedForHeat -> {
                Headline(stringResource(R.string.compression_hot))
                Detail(stringResource(R.string.compression_hot_body))
            }

            else -> {
                DrainingBars(Modifier.size(64.dp, 48.dp))
                Headline(stringResource(R.string.compression_running))
                val shown = gliding((progress.done + progress.currentFraction) / progress.total)
                LinearProgressIndicator(
                    progress = { shown },
                    modifier = Modifier.fillMaxWidth()
                )
                Detail(stringResource(R.string.compression_count, progress.done, progress.total))
                Detail(stringResource(R.string.compression_background))
            }
        }
    }
}

/** Folded away by default: each item left alone, with the reason and the numbers. */
@Composable
private fun StatsForNerds(skipped: List<SkippedItem>) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(stringResource(R.string.nerds_title))
        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
    }
    AnimatedVisibility(open) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            skipped.forEach { SkippedCard(it) }
        }
    }
}

@Composable
private fun SkippedCard(item: SkippedItem) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerHighest)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val kind = stringResource(if (item.kind == ItemKind.VIDEO) R.string.nerds_video else R.string.nerds_photo)
        Text(
            listOfNotNull(kind, item.durationMs?.let(Format::duration), Format.bytes(item.sizeBytes))
                .joinToString(" · "),
            style = MaterialTheme.typography.labelLarge
        )
        Text(skippedReason(item), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun skippedReason(item: SkippedItem): String {
    val detail = item.detail
    return when (item.reason) {
        KeptReason.NOT_NEEDED -> stringResource(
            R.string.nerds_not_needed,
            minOf(detail.width, detail.height),
            detail.bitrate / BITS_PER_MEGABIT,
            detail.bitrateLimit / BITS_PER_MEGABIT
        )

        KeptReason.NOT_SMALLER -> stringResource(
            if (item.kind == ItemKind.VIDEO) R.string.nerds_video_not_smaller else R.string.nerds_photo_not_smaller,
            Format.bytes(detail.resultBytes)
        )

        KeptReason.FORMAT -> stringResource(R.string.nerds_format)

        KeptReason.ANIMATED -> stringResource(R.string.nerds_animated)

        KeptReason.METADATA -> stringResource(R.string.nerds_metadata)

        KeptReason.UNREADABLE -> stringResource(R.string.nerds_unreadable)

        null -> stringResource(R.string.nerds_unknown)
    }
}

private const val BITS_PER_MEGABIT = 1_000_000f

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
