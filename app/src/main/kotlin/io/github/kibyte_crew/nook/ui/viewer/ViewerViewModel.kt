package io.github.kibyte_crew.nook.ui.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.ExportRepository
import io.github.kibyte_crew.nook.data.repository.GalleryViewRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.navigation.ViewerRoute
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val albumRepository: AlbumRepository,
    private val trashRepository: TrashRepository,
    galleryView: GalleryViewRepository,
    private val exportRepository: ExportRepository,
    private val appLock: AppLock
) : ViewModel() {
    private val route = savedState.toRoute<ViewerRoute>()

    val startId = ItemId(route.itemId)

    /** Opened from Trash: the item can only be restored or deleted for good. */
    val inTrash = route.trashed

    /** Swipe order follows the screen the viewer was opened from. Null while loading. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val ids = when {
        route.trashed -> trashRepository.observeTrashedIds()
        route.albumId != null -> albumRepository.observeItemIds(AlbumId(route.albumId))
        // The same order and filter as the grid it was opened from.
        else ->
            galleryView.view
                .flatMapLatest { itemRepository.observeActiveIds(it) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeAlbumsContaining(id: ItemId): Flow<Set<AlbumId>> = albumRepository.observeAlbumsContaining(id)

    fun addToAlbum(album: AlbumId, id: ItemId) {
        viewModelScope.launch { albumRepository.addItems(album, listOf(id)) }
    }

    fun createAlbumWith(name: String, id: ItemId) {
        viewModelScope.launch { albumRepository.addItems(albumRepository.create(name), listOf(id)) }
    }

    fun observeItem(id: ItemId): Flow<Item?> = itemRepository.observeItem(id)

    fun setFavorite(id: ItemId, favorite: Boolean) {
        viewModelScope.launch { itemRepository.setFavorite(id, favorite) }
    }

    fun mediaFile(item: Item): File? = itemRepository.localMediaFile(item)

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    private val saving = mutableSetOf<ItemId>()

    /** [onDone] gets the folder saved to, or null on failure. Repeat taps while saving do nothing. */
    fun saveToPhone(item: Item, onDone: (String?) -> Unit) {
        if (!saving.add(item.id)) return
        viewModelScope.launch {
            try {
                onDone(exportRepository.saveToPhone(item))
            } finally {
                saving.remove(item.id)
            }
        }
    }

    /** [onReady] gets a temporary copy to hand over, or null if one couldn't be made. */
    fun prepareShare(item: Item, onReady: (File?) -> Unit) {
        if (!sharing.add(item.id)) return
        viewModelScope.launch {
            try {
                onReady(exportRepository.copyForSharing(item))
            } finally {
                sharing.remove(item.id)
            }
        }
    }

    /** The system's share sheet must not lock Nook. */
    fun onShareOpening() = appLock.beginExternalFlow(ExternalFlow.SHARE_SHEET)

    fun onShareClosed() = appLock.endExternalFlow()

    private val sharing = mutableSetOf<ItemId>()

    fun restore(id: ItemId) {
        viewModelScope.launch { trashRepository.restore(listOf(id)) }
    }

    fun deleteNow(id: ItemId) {
        viewModelScope.launch { trashRepository.deleteNow(listOf(id)) }
    }

    fun trash(id: ItemId) {
        viewModelScope.launch { trashRepository.trash(listOf(id)) }
    }
}
