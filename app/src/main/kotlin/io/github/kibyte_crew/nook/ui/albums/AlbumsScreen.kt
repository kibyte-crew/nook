package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.VaultThumbnail
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import java.io.File

/**
 * Album grid, ending in a fixed Trash tile. [creating] is owned by the caller because the button
 * that starts a new album sits in the floating bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    onOpenAlbum: (AlbumId) -> Unit,
    onOpenTrash: () -> Unit,
    creating: Boolean,
    onCreatingDone: () -> Unit,
    viewModel: AlbumsViewModel = hiltViewModel()
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val trashedCount by viewModel.trashedCount.collectAsStateWithLifecycle()
    val unlock = rememberAlbumPrompt()
    Scaffold(
        topBar = { StatusStrip() }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            val list = albums ?: return@Box
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp + LocalTabBarInset.current),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "title") { LargeTitleBar(stringResource(R.string.nav_albums), painted = false) }
                items(list, key = { it.album.id.value }) { summary ->
                    AlbumBlock(
                        modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        name = summary.album.name,
                        count = summary.itemCount,
                        locked = summary.album.locked,
                        pinned = summary.album.pinned,
                        previews = summary.previewIds,
                        chosenCover = summary.chosenCover,
                        thumbnailFor = viewModel::thumbnailFile,
                        onClick = {
                            val id = summary.album.id
                            if (summary.album.locked) unlock(id) { onOpenAlbum(id) } else onOpenAlbum(id)
                        }
                    )
                }
                // Always there, and never previews what was thrown away.
                item(key = "trash") {
                    AlbumBlock(
                        modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        name = stringResource(R.string.trash_title),
                        count = trashedCount,
                        locked = false,
                        previews = emptyList(),
                        chosenCover = false,
                        thumbnailFor = viewModel::thumbnailFile,
                        onClick = onOpenTrash
                    )
                }
            }
        }
    }

    if (creating) {
        AlbumNameSheet(
            title = stringResource(R.string.album_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name ->
                onCreatingDone()
                viewModel.create(name, onOpenAlbum)
            },
            onDismiss = onCreatingDone
        )
    }
}

private const val STRIP_COUNT = 4
private const val COVER_ASPECT = 2.4f

/** A large count, the name, and up to four recent items; a chosen cover is one wide picture instead. */
@Composable
private fun AlbumBlock(
    name: String,
    count: Int,
    locked: Boolean,
    previews: List<ItemId>,
    chosenCover: Boolean,
    thumbnailFor: (ItemId) -> File,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pinned: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val items = pluralStringResource(R.plurals.item_count, count, count)
    val description = listOfNotNull(name, items, stringResource(R.string.album_pinned).takeIf { pinned })
        .joinToString()
    Column(
        modifier
            .pressDown(interaction)
            .clip(RoundedCornerShape(22.dp))
            .background(Volt.Surface)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            VoltHeading(count.toString(), size = 56.sp, color = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                VoltHeading(name, size = 24.sp, maxLines = 2)
                VoltLabel(items)
            }
            if (pinned) Icon(Icons.Outlined.PushPin, contentDescription = null, tint = Volt.TextDim)
            if (locked) Icon(Icons.Outlined.Lock, contentDescription = null, tint = Volt.TextDim)
        }
        // A locked album shows no pictures, and neither does an empty one.
        if (!locked && previews.isNotEmpty()) {
            if (chosenCover) {
                VaultThumbnail(
                    previews.first(),
                    thumbnailFor(previews.first()),
                    Modifier.fillMaxWidth().aspectRatio(COVER_ASPECT)
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    previews.take(STRIP_COUNT).forEach {
                        VaultThumbnail(it, thumbnailFor(it), Modifier.weight(1f).aspectRatio(1f))
                    }
                    repeat(STRIP_COUNT - previews.size.coerceAtMost(STRIP_COUNT)) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
