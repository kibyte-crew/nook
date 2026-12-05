package io.github.kibyte_crew.nook.ui.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.navigation.AlbumDetailRoute
import io.github.kibyte_crew.nook.ui.designsystem.asCells
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val albumRepository: AlbumRepository,
    private val itemRepository: ItemRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    private val albumId = AlbumId(savedState.toRoute<AlbumDetailRoute>().albumId)

    val album = albumRepository.observeAlbum(albumId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val items = albumRepository.pagedItems(albumId).map { it.asCells() }.cachedIn(viewModelScope)

    val columns = settings.settings.map { it.gridColumns }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 4)

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    fun setColumns(value: Int) {
        viewModelScope.launch { settings.setGridColumns(value) }
    }

    fun selectAll(onIds: (List<ItemId>) -> Unit) {
        viewModelScope.launch { onIds(albumRepository.observeItemIds(albumId).first()) }
    }

    fun rename(name: String) {
        viewModelScope.launch { albumRepository.rename(albumId, name) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            albumRepository.delete(albumId)
            onDeleted()
        }
    }

    fun remove(ids: Set<ItemId>) {
        viewModelScope.launch { albumRepository.removeItems(albumId, ids) }
    }
}
