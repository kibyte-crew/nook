package io.github.kibyte_crew.nook.ui.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.AlbumSortRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.navigation.AlbumDetailRoute
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val albumRepository: AlbumRepository,
    private val itemRepository: ItemRepository,
    private val settings: SettingsRepository,
    private val sorts: AlbumSortRepository
) : ViewModel() {
    private val albumId = AlbumId(savedState.toRoute<AlbumDetailRoute>().albumId)

    val album = albumRepository.observeAlbum(albumId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val id: AlbumId get() = albumId

    fun setPinned(pinned: Boolean) {
        viewModelScope.launch { albumRepository.setPinned(albumId, pinned) }
    }

    fun setCover(item: ItemId?) {
        viewModelScope.launch { albumRepository.setCover(albumId, item) }
    }

    val sort = sorts.observe(albumId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumSort.NEWEST)

    @OptIn(ExperimentalCoroutinesApi::class)
    val items = sorts.observe(albumId)
        .flatMapLatest { sort ->
            // Headings only make sense in date order.
            val headings = sort == AlbumSort.NEWEST || sort == AlbumSort.OLDEST
            albumRepository.observeItems(albumId, sort).map { GridModel.of(it, headings) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as GridModel?)

    val columns = settings.settings.map { it.gridColumns }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 4)

    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [ids], or the whole album when empty, in the album's order. */
    fun inAlbumOrder(ids: Set<ItemId>, onReady: (List<ItemId>) -> Unit) {
        val chosen = ids.toSet()
        viewModelScope.launch {
            val all = albumRepository.observeItemIds(albumId, sorts.observe(albumId).first()).first()
            onReady(if (chosen.isEmpty()) all else all.filter { it in chosen })
        }
    }

    fun move(to: AlbumId, ids: Set<ItemId>, onMoved: (Int) -> Unit) {
        if (ids.isEmpty()) return
        viewModelScope.launch { onMoved(albumRepository.move(albumId, to, ids)) }
    }

    fun createAndMove(name: String, ids: Set<ItemId>, onMoved: (Int) -> Unit) {
        // Nothing to move means no empty album either.
        if (ids.isEmpty()) return
        viewModelScope.launch { onMoved(albumRepository.move(albumId, albumRepository.create(name), ids)) }
    }

    fun setSort(value: AlbumSort) {
        viewModelScope.launch { sorts.set(albumId, value) }
    }

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    fun setColumns(value: Int) {
        viewModelScope.launch { settings.setGridColumns(value) }
    }

    fun selectAll(onIds: (List<ItemId>) -> Unit) {
        viewModelScope.launch { onIds(albumRepository.observeItemIds(albumId, sorts.observe(albumId).first()).first()) }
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
