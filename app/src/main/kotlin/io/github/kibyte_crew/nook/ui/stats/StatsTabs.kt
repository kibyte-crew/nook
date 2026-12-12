package io.github.kibyte_crew.nook.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.stats.OTHER_TYPE
import io.github.kibyte_crew.nook.data.stats.Resolution
import io.github.kibyte_crew.nook.data.stats.Shape
import io.github.kibyte_crew.nook.data.stats.VaultStats
import io.github.kibyte_crew.nook.ui.designsystem.FanningCards
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.VaultThumbnail
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private const val LARGEST_SLOTS = 4

@Composable
internal fun StorageTab(stats: VaultStats, thumbnail: (ItemId) -> File, onOpenItem: (ItemId) -> Unit) {
    val storage = stats.storage
    StatsSection(stringResource(R.string.stats_storage))
    StatsCard {
        val parts = listOf(
            Triple(R.string.stats_photos, storage.photoBytes, 1f),
            Triple(R.string.stats_videos, storage.videoBytes, 0.65f),
            Triple(R.string.stats_originals, storage.originalBytes, 0.42f),
            Triple(R.string.stats_trash, storage.trashBytes, 0.24f)
        ).filter { it.second > 0 }
        if (parts.isNotEmpty()) SplitBar(parts.map { it.second to it.third })
        parts.forEach { (label, bytes, alpha) -> StatRow(stringResource(label), Format.bytes(bytes), alpha) }
        BytesRow(R.string.stats_thumbnails, storage.thumbnailBytes)
        BytesRow(R.string.stats_fetched, storage.cacheBytes)
        BytesRow(R.string.stats_free_on_phone, storage.freeBytes)
        BytesRow(R.string.stats_average_photo, storage.averagePhotoBytes)
        BytesRow(R.string.stats_average_video, storage.averageVideoBytes)
    }
    if (storage.largest.isNotEmpty()) {
        StatsCard(stringResource(R.string.stats_largest)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                storage.largest.forEach { item ->
                    val size = Format.bytes(item.bytes)
                    Column(
                        Modifier.weight(1f).clickable { onOpenItem(item.id) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VaultThumbnail(item.id, thumbnail(item.id), Modifier.fillMaxWidth().aspectRatio(1f), size)
                        VoltLabel(size, maxLines = 2)
                    }
                }
                repeat(LARGEST_SLOTS - storage.largest.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
    SpaceSaved(stats)
}

@Composable
private fun BytesRow(label: Int, bytes: Long) {
    if (bytes > 0) StatRow(stringResource(label), Format.bytes(bytes))
}

@Composable
private fun CountRow(label: Int, count: Int) {
    if (count > 0) StatRow(stringResource(label), count.toString())
}

@Composable
private fun SpaceSaved(stats: VaultStats) {
    val savings = stats.savings
    if (savings.compressed == 0 && savings.keptAsIs == 0 && savings.waiting == 0) return
    StatsSection(stringResource(R.string.stats_space_saved))
    StatsCard {
        if (savings.savedBytes > 0) {
            StatRow(
                stringResource(R.string.stats_saved),
                stringResource(R.string.stats_saved_value, Format.bytes(savings.savedBytes), savings.percent)
            )
            val saved = savings.savedBytes.toFloat()
            listOf(
                R.string.stats_photos to savings.photoSavedBytes,
                R.string.stats_videos to savings.videoSavedBytes
            ).filter { it.second > 0 }.forEach { (label, bytes) ->
                StatBar(stringResource(label), Format.bytes(bytes), bytes / saved)
            }
            StatRow(
                stringResource(R.string.stats_before_after),
                stringResource(
                    R.string.stats_before_after_value,
                    Format.bytes(savings.beforeBytes),
                    Format.bytes(savings.afterBytes)
                )
            )
        }
        CountRow(R.string.stats_compressed, savings.compressed)
        CountRow(R.string.stats_kept_as_is, savings.keptAsIs)
        CountRow(R.string.stats_waiting_compress, savings.waiting)
        BytesRow(R.string.stats_biggest_saving, savings.biggestBytes)
    }
}

@Composable
internal fun TimeTab(stats: VaultStats) {
    val time = stats.time
    if (stats.photos + stats.videos == 0) {
        NothingYet()
        return
    }
    StatsSection(stringResource(R.string.stats_timeline))
    val earlier = stringResource(R.string.stats_earlier)
    ColumnChart(
        stringResource(R.string.stats_by_year),
        time.years.map { bar -> (bar.year?.let { "’%02d".format(it % 100) } ?: earlier) to bar.count }
    )
    val locale = LocalConfiguration.current.locales[0]
    ColumnChart(
        stringResource(R.string.stats_by_month),
        time.imports.map { it.month.month.getDisplayName(TextStyle.SHORT, locale) to it.count }
    )
    val busiest = time.busiestDay ?: return
    StatsCard {
        time.oldest?.let { StatRow(stringResource(R.string.stats_oldest), Format.date(it)) }
        time.newest?.let { StatRow(stringResource(R.string.stats_newest), Format.date(it)) }
        StatRow(
            stringResource(R.string.stats_busiest),
            pluralStringResource(
                R.plurals.stats_busiest_value,
                time.busiestCount,
                busiest.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                time.busiestCount
            )
        )
    }
}

@Composable
internal fun MediaTab(stats: VaultStats) {
    if (stats.photos + stats.videos == 0 && stats.organising.albums == 0) {
        NothingYet()
        return
    }
    if (stats.videos > 0) Videos(stats)
    if (stats.photos > 0) Photos(stats)
    Organising(stats)
}

@Composable
private fun Videos(stats: VaultStats) {
    val video = stats.video
    StatsSection(stringResource(R.string.stats_videos))
    if (video.totalMs > 0) {
        StatTiles(
            listOf(
                Format.duration(video.totalMs) to stringResource(R.string.stats_watch_time),
                Format.duration(video.averageMs) to stringResource(R.string.stats_average_length),
                Format.duration(video.longestMs) to stringResource(R.string.stats_longest)
            )
        )
    }
    if (video.resolutions.isNotEmpty()) {
        StatsCard(stringResource(R.string.stats_resolution)) {
            Resolution.entries.forEach { resolution ->
                video.resolutions[resolution]?.let {
                    StatBar(stringResource(resolution.label()), it.toString(), it.toFloat() / stats.videos)
                }
            }
        }
    }
}

private fun Resolution.label() = when (this) {
    Resolution.UHD -> R.string.stats_res_uhd
    Resolution.FULL_HD -> R.string.stats_res_full_hd
    Resolution.HD -> R.string.stats_res_hd
    Resolution.LOWER -> R.string.stats_res_lower
}

@Composable
private fun Photos(stats: VaultStats) {
    val photo = stats.photo
    StatsSection(stringResource(R.string.stats_photos))
    StatsCard(stringResource(R.string.stats_file_types)) {
        photo.types.forEach { (type, count) ->
            val name = if (type == OTHER_TYPE) stringResource(R.string.stats_other) else type
            StatBar(name, count.toString(), count.toFloat() / stats.photos)
        }
    }
    if (photo.shapes.isNotEmpty()) {
        val sized = photo.shapes.values.sum()
        StatsCard(stringResource(R.string.stats_shape)) {
            Shape.entries.forEach { shape ->
                photo.shapes[shape]?.let {
                    StatBar(stringResource(shape.label()), it.toString(), it.toFloat() / sized)
                }
            }
        }
    }
    if (photo.averageMegapixels > 0 || photo.withLocation > 0) {
        StatsCard {
            if (photo.averageMegapixels > 0) {
                StatRow(
                    stringResource(R.string.stats_average_size),
                    stringResource(R.string.stats_megapixels, photo.averageMegapixels)
                )
            }
            CountRow(R.string.stats_with_location, photo.withLocation)
        }
    }
}

private fun Shape.label() = when (this) {
    Shape.PORTRAIT -> R.string.stats_portrait
    Shape.LANDSCAPE -> R.string.stats_landscape
    Shape.SQUARE -> R.string.stats_square
}

@Composable
private fun Organising(stats: VaultStats) {
    val organising = stats.organising
    StatsSection(stringResource(R.string.stats_organising))
    StatTiles(
        listOf(
            organising.favourites.toString() to stringResource(R.string.stats_favourites),
            organising.albums.toString() to stringResource(R.string.stats_albums),
            organising.biggestAlbum.toString() to stringResource(R.string.stats_biggest_album),
            organising.inNoAlbum.toString() to stringResource(R.string.stats_no_album)
        )
    )
}

@Composable
internal fun BackupTab(ui: StatsUi) {
    if (!ui.backupOn) {
        Text(stringResource(R.string.stats_backup_off), color = Volt.TextDim)
        return
    }
    val backup = ui.stats.backup
    StatsSection(stringResource(R.string.stats_backup))
    StatsCard {
        if (backup.total > 0) {
            StatBar(
                stringResource(R.string.stats_backed_up),
                stringResource(R.string.stats_backed_up_value, backup.backedUp, backup.total),
                backup.backedUp.toFloat() / backup.total
            )
        }
        CountRow(R.string.stats_waiting, backup.waiting)
        CountRow(R.string.stats_failed, backup.failed)
        CountRow(R.string.stats_only_in_drive, backup.onlyInDrive)
        BytesRow(R.string.stats_freeable, ui.freeableBytes)
        StatRow(
            stringResource(R.string.stats_library_copy),
            if (ui.libraryCopyAt > 0) {
                Format.dateTime(ui.libraryCopyAt)
            } else {
                stringResource(R.string.stats_not_yet)
            }
        )
    }
}

@Composable
internal fun NothingYet() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FanningCards(72.dp)
        Text(stringResource(R.string.stats_nothing), color = Volt.TextDim, textAlign = TextAlign.Center)
    }
}
