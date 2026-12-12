package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.AlbumSummary
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import java.io.File

/** Create or rename an album. */
@Composable
fun AlbumNameSheet(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    label: String = stringResource(R.string.album_name),
    /** Why this name can't be used, if it can't. */
    refusal: (String) -> String? = { null }
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val focus = remember { FocusRequester() }
    BottomSheet(onDismiss, title, onOpened = { focus.requestFocus() }) { close ->
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(AlbumRepository.MAX_NAME_LENGTH) },
            label = { Text(label) },
            singleLine = true,
            isError = refusal(name) != null,
            supportingText = refusal(name)?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).focusRequester(focus)
        )
        SheetActions(
            confirmLabel = confirmLabel,
            onConfirm = { close { onConfirm(name) } },
            onCancel = { close(onDismiss) },
            enabled = name.isNotBlank() && refusal(name) == null
        )
    }
}

/** Albums as tiles. Those in [containing] already hold the item, so they are ticked and disabled. */
@Composable
fun AlbumPickerSheet(
    albums: List<AlbumSummary>,
    thumbnailFile: (ItemId) -> File,
    onPick: (AlbumId) -> Unit,
    onNewAlbum: () -> Unit,
    onDismiss: () -> Unit,
    containing: Set<AlbumId> = emptySet(),
    title: String = stringResource(R.string.action_add_to_album)
) {
    BottomSheet(onDismiss, title) { close ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(PICKER_COLUMNS),
            modifier = Modifier.heightIn(max = 420.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "new") {
                PickerTile(stringResource(R.string.album_new), Icons.Outlined.Add, covers = emptyList()) {
                    close(onNewAlbum)
                }
            }
            items(albums, key = { it.album.id.value }) { summary ->
                PickerTile(
                    name = summary.album.name,
                    icon = Icons.Outlined.PhotoAlbum,
                    covers = summary.previewIds.map(thumbnailFile),
                    added = summary.album.id in containing
                ) { close { onPick(summary.album.id) } }
            }
        }
        SheetActions(onCancel = { close(onDismiss) })
    }
}

private const val PICKER_COLUMNS = 3
private const val ADDED_ALPHA = 0.4f

@Composable
private fun PickerTile(
    name: String,
    icon: ImageVector,
    covers: List<File>,
    added: Boolean = false,
    onClick: () -> Unit
) {
    val addedState = stringResource(R.string.album_already_added)
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !added, onClick = onClick)
            .semantics { if (added) stateDescription = addedState }
    ) {
        Box(Modifier.aspectRatio(1f)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(if (added) ADDED_ALPHA else 1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                Alignment.Center
            ) {
                if (covers.isEmpty()) {
                    if (!added) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    AlbumCover(covers, Modifier.fillMaxSize())
                }
            }
            // Outside the faded layer, so the tick stays bright.
            if (added) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(40.dp)
                )
            }
        }
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(if (added) ADDED_ALPHA else 1f).padding(horizontal = 4.dp, vertical = 6.dp)
        )
    }
}
