package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.AlbumSummary
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.ui.designsystem.BigNumberHeader
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.VaultThumbnail
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.faces.PersonTile
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The people and albums an item is linked to, and where tapping them goes. */
data class InfoLinks(
    /** Null where faces aren't offered, which hides the section. */
    val people: List<PersonSummary>?,
    val albums: List<AlbumSummary>,
    val thumbnailFor: (ItemId) -> File,
    val onOpenPerson: (String) -> Unit,
    val onAddPerson: () -> Unit,
    val onOpenAlbum: (AlbumId) -> Unit,
    val onAddAlbum: () -> Unit
)

/**
 * Details of one item: when it was taken, who and which albums, then a tile for every fact.
 * [links] and [onEditDate] are null for something in Trash.
 */
@Composable
fun ItemInfoSheet(
    item: Item,
    onDismiss: () -> Unit,
    links: InfoLinks? = null,
    onEditDate: (() -> Unit)? = null,
    onCompress: (() -> Unit)? = null
) {
    BottomSheet(onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            When(item)
            if (links != null) {
                links.people?.let { people ->
                    VoltLabel(stringResource(R.string.faces_title), color = Volt.TextDim, size = 11.sp)
                    PeopleTiles(people, { close { links.onOpenPerson(it) } }, { close(links.onAddPerson) })
                }
                VoltLabel(stringResource(R.string.nav_albums), color = Volt.TextDim, size = 11.sp)
                AlbumTiles(links, { close { links.onOpenAlbum(it) } }, { close(links.onAddAlbum) })
            }
            Facts(item)
            // Offered only for items that are still as they were added.
            val compress = onCompress?.takeIf { item.processingState == ProcessingState.KEPT_AS_IS }
            Row(Modifier.padding(top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onEditDate != null) {
                    VoltButton(stringResource(R.string.info_edit_date), { close(onEditDate) }, Modifier.weight(1f))
                }
                if (compress != null) {
                    VoltButton(stringResource(R.string.compress_action), { close(compress) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PeopleTiles(people: List<PersonSummary>, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        people.forEach { person -> PersonTile(person, FACE_SIZE) { onOpen(person.id) } }
        AddTile(stringResource(R.string.info_add_person), CircleShape, Modifier.size(FACE_SIZE), onAdd)
    }
}

@Composable
private fun AlbumTiles(links: InfoLinks, onOpen: (AlbumId) -> Unit, onAdd: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        links.albums.forEach { summary ->
            Box(
                Modifier.size(ALBUM_WIDTH, ALBUM_HEIGHT).clip(shape).background(Volt.Surface)
                    .clickable(role = Role.Button) { onOpen(summary.album.id) },
                Alignment.BottomStart
            ) {
                summary.previewIds.firstOrNull()?.let {
                    VaultThumbnail(it, links.thumbnailFor(it), Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
                }
                VoltHeading(summary.album.name, Modifier.padding(10.dp), size = 16.sp, maxLines = 2)
            }
        }
        AddTile(stringResource(R.string.info_add_album), shape, Modifier.size(ALBUM_HEIGHT), onAdd)
    }
}

@Composable
private fun AddTile(label: String, shape: Shape, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(shape).border(1.5.dp, Volt.Outline, shape).clickable(role = Role.Button, onClick = onClick),
        Alignment.Center
    ) {
        Icon(Icons.Outlined.Add, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
    }
}

private val FACE_SIZE = 64.dp
private val ALBUM_WIDTH = 116.dp
private val ALBUM_HEIGHT = 84.dp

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
    val original = item.originalSizeBytes?.takeIf { item.processingState == ProcessingState.DONE && it > 0 }
    val saving = when (item.processingState) {
        ProcessingState.PENDING, ProcessingState.PROCESSING -> stringResource(R.string.processing_waiting)
        ProcessingState.DONE ->
            original?.let { stringResource(R.string.processing_percent, 100 - item.mediaSizeBytes * 100 / it) }
                ?: stringResource(R.string.processing_done)
        ProcessingState.KEPT_AS_IS -> stringResource(R.string.processing_none)
    }
    val backup = when (item.backupState) {
        BackupState.BACKED_UP -> R.string.backup_done
        BackupState.UPLOADING, BackupState.VERIFYING, BackupState.QUEUED -> R.string.backup_uploading
        else -> R.string.backup_none
    }
    val duration = item.durationMs?.takeIf { item.kind == ItemKind.VIDEO }
    TileRow(
        stringResource(R.string.info_size) to Format.bytes(item.mediaSizeBytes),
        if (duration != null) {
            stringResource(R.string.info_duration) to Format.duration(duration)
        } else {
            val megapixels = item.width.toLong() * item.height / PIXELS_PER_MEGAPIXEL
            stringResource(R.string.info_resolution) to stringResource(R.string.info_megapixels, megapixels)
        }
    )
    TileRow(
        stringResource(R.string.info_backup) to stringResource(backup),
        stringResource(R.string.info_format) to item.mediaExt.uppercase()
    )
    TileRow(
        stringResource(R.string.info_compression) to saving,
        original?.let { stringResource(R.string.info_was_label) to Format.bytes(it) }
    )
    Tile(stringResource(R.string.info_dimensions), "${item.width} × ${item.height}", Modifier.fillMaxWidth())
    val lat = item.latitude
    val lon = item.longitude
    if (lat != null && lon != null) {
        Tile(stringResource(R.string.info_location), Format.coordinates(lat, lon), Modifier.fillMaxWidth())
    }
    // The name it had when it was added, if it is still kept. The vault's own file name is an id.
    item.sourceName.takeIf { it.isNotBlank() }?.let {
        SelectionContainer { Tile(stringResource(R.string.info_name), it, Modifier.fillMaxWidth()) }
    }
}

/** Two tiles level with each other; one takes the whole row. */
@Composable
private fun TileRow(first: Pair<String, String>, second: Pair<String, String>?) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOfNotNull(first, second).forEach { (label, value) ->
            Tile(label, value, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(TILE)
            .padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        VoltLabel(label, color = Volt.TextDim, size = 11.sp)
        Text(value, style = MaterialTheme.typography.titleMedium, color = Volt.Text)
    }
}

/** A step lighter than the sheet, which is itself the surface colour. */
private val TILE = Volt.Outline.copy(alpha = 0.6f)
private const val PIXELS_PER_MEGAPIXEL = 1_000_000f
