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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.ui.designsystem.FanningCards
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.faces.DownloadFacesSheet
import io.github.kibyte_crew.nook.ui.faces.FacesOffer
import io.github.kibyte_crew.nook.ui.faces.FacesRow
import io.github.kibyte_crew.nook.ui.faces.PeopleFilter
import io.github.kibyte_crew.nook.ui.faces.fraction
import io.github.kibyte_crew.nook.ui.faces.matching
import io.github.kibyte_crew.nook.ui.settings.FaceStatus

/**
 * Albums as wide covers, ending in a Trash row. [creating] is owned by the caller because the button
 * that starts a new album sits in the floating bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    onOpenAlbum: (AlbumId) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenPeople: () -> Unit,
    creating: Boolean,
    onCreate: () -> Unit,
    onCreatingDone: () -> Unit,
    viewModel: AlbumsViewModel = hiltViewModel()
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val trashedCount by viewModel.trashedCount.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val faceStatus by viewModel.faceStatus.collectAsStateWithLifecycle()
    val offerFaces by viewModel.offerFaces.collectAsStateWithLifecycle()
    var turningOn by rememberSaveable { mutableStateOf(false) }
    val scanning = (faceStatus as? FaceStatus.Scanning)?.let {
        faceStatus.fraction()!! to stringResource(R.string.faces_scanning, it.done, it.total)
    }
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
                if (offerFaces) {
                    item(key = "offer") {
                        FacesOffer(
                            onTurnOn = { turningOn = true },
                            onDismiss = viewModel::dismissFacesOffer,
                            modifier = Modifier.animateItem().padding(horizontal = 16.dp)
                        )
                    }
                }
                if (people.isNotEmpty() || scanning != null) {
                    item(key = "faces") {
                        FacesRow(
                            people.matching(PeopleFilter.ALL),
                            onOpenPerson,
                            onOpenPeople,
                            Modifier.animateItem(),
                            scanning
                        )
                    }
                }
                if (list.isEmpty()) {
                    item(key = "none") { NoAlbums(onCreate) }
                }
                itemsIndexed(list, key = { _, album -> album.album.id.value }) { index, summary ->
                    AlbumHero(
                        modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        name = summary.album.name,
                        count = summary.itemCount,
                        pinned = summary.album.pinned,
                        previews = summary.previewIds,
                        // Neighbours change at different moments.
                        order = index,
                        coverFile = viewModel::coverFile,
                        onClick = { onOpenAlbum(summary.album.id) }
                    )
                }
                // Always there, and never previews what was thrown away.
                item(key = "trash") {
                    TrashRow(trashedCount, onOpenTrash, Modifier.animateItem().padding(horizontal = 16.dp))
                }
            }
        }
    }

    if (turningOn) DownloadFacesSheet({ turningOn = false })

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

@Composable
private fun NoAlbums(onCreate: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FanningCards(EMPTY_ART_HEIGHT)
        VoltHeading(stringResource(R.string.albums_empty_title), size = 28.sp)
        Text(stringResource(R.string.albums_empty_body), color = Volt.TextDim, textAlign = TextAlign.Center)
        VoltButton(stringResource(R.string.album_new), onCreate)
    }
}

/** A slim row, so the covers stay the main thing on the screen. */
@Composable
private fun TrashRow(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressDown(interaction)
            .clip(RoundedCornerShape(18.dp))
            .background(Volt.Surface)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VoltHeading(stringResource(R.string.trash_title), size = 22.sp, modifier = Modifier.weight(1f))
        VoltLabel(pluralStringResource(R.plurals.item_count, count, count))
    }
}

private val EMPTY_ART_HEIGHT = 100.dp
