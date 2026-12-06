package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.panel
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
            LazyVerticalGrid(
                columns = GridCells.Fixed(ALBUM_COLUMNS),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 16.dp + LocalTabBarInset.current),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                    LargeTitleBar(stringResource(R.string.nav_albums), painted = false)
                }
                items(list, key = { it.album.id.value }) { summary ->
                    AlbumTile(
                        modifier = Modifier.animateItem(),
                        name = summary.album.name,
                        count = summary.itemCount,
                        icon = if (summary.album.locked) Icons.Outlined.Lock else Icons.Outlined.PhotoAlbum,
                        covers = summary.previewIds.map(viewModel::thumbnailFile),
                        onClick = {
                            val id = summary.album.id
                            if (summary.album.locked) unlock(id) { onOpenAlbum(id) } else onOpenAlbum(id)
                        }
                    )
                }
                // Always there, and never previews what was thrown away.
                item(key = "trash") {
                    AlbumTile(
                        modifier = Modifier.animateItem(),
                        name = stringResource(R.string.trash_title),
                        count = trashedCount,
                        icon = Icons.Outlined.Delete,
                        covers = emptyList(),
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

private const val ALBUM_COLUMNS = 3

@Composable
private fun AlbumTile(
    name: String,
    count: Int,
    icon: ImageVector,
    covers: List<File>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .pressDown(interaction)
            .clip(RoundedCornerShape(22.dp))
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
    ) {
        Box(
            Modifier
                .aspectRatio(1f)
                .panel(RoundedCornerShape(22.dp), MaterialTheme.colorScheme.surfaceVariant),
            Alignment.Center
        ) {
            if (covers.isEmpty()) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
            } else {
                AlbumCover(covers, Modifier.fillMaxSize())
            }
        }
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp)
        )
        Text(
            pluralStringResource(R.plurals.item_count, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}
