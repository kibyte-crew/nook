package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.CompressionActivity
import io.github.kibyte_crew.nook.data.repository.GalleryViewRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.ui.designsystem.GONE_MS
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.SHRINK_MS
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

private const val BUSY_AFTER_MS = 1_500L

@HiltViewModel
class GalleryViewModel @Inject constructor(
    processingRepository: ProcessingRepository,
    private val itemRepository: ItemRepository,
    private val albumRepository: AlbumRepository,
    private val trashRepository: TrashRepository,
    private val settings: SettingsRepository,
    private val galleryView: GalleryViewRepository,
    savedState: SavedStateHandle
) : ViewModel() {
    // Picking items for an album always shows the whole library by date.
    private val picking = savedState.contains("albumId")

    private val shownView = if (picking) flowOf(GalleryView()) else galleryView.view

    val activity = processingRepository.observeActivity()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompressionActivity())

    /** Only for work that takes a moment, so a quick photo doesn't flash the indicator. */
    val busy = processingRepository.observeActivity()
        .map { it.pending > 0 }
        .distinctUntilChanged()
        .transformLatest {
            if (it) delay(BUSY_AFTER_MS)
            emit(it)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val view = shownView
        .stateIn(viewModelScope, SharingStarted.Eagerly, GalleryView())

    private val itemsByView = mutableMapOf<GalleryView, StateFlow<GridModel?>>()

    /**
     * One stream per view, kept for the life of the screen. A grid on its way out goes on showing
     * its own items instead of receiving the next view's.
     */
    fun items(view: GalleryView): StateFlow<GridModel?> = itemsByView.getOrPut(view) {
        // Headings only make sense in date order.
        itemRepository.observeActive(view)
            .map { items -> GridModel.of(items, headings = view.sort != GallerySort.SIZE) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
    }

    val columns = settings.settings.map { it.gridColumns }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 4)

    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val total = view.flatMapLatest { itemRepository.observeActiveCount(it.filter) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    fun observeAlbumItems(albumId: String): Flow<Set<ItemId>> =
        albumRepository.observeItemIds(AlbumId(albumId)).map { it.toSet() }

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    fun setCensored(value: Boolean) {
        viewModelScope.launch { settings.setCensorThumbnails(value) }
    }

    fun setColumns(value: Int) {
        viewModelScope.launch { settings.setGridColumns(value) }
    }

    fun selectAll(onIds: (List<ItemId>) -> Unit) {
        viewModelScope.launch { onIds(itemRepository.observeActiveIds(view.value).first()) }
    }

    fun setView(value: GalleryView) {
        galleryView.choose(value)
    }

    /** Items shrinking out of the grid on their way to Trash. */
    var leaving by mutableStateOf(emptySet<ItemId>())
        private set

    /** [ids] in the order the library shows them. */
    fun inViewOrder(ids: Set<ItemId>, onReady: (List<ItemId>) -> Unit) {
        val chosen = ids.toSet()
        viewModelScope.launch {
            onReady(itemRepository.observeActiveIds(galleryView.view.first()).first().filter { it in chosen })
        }
    }

    fun trash(ids: Set<ItemId>) {
        val moved = ids.toSet()
        leaving += moved
        viewModelScope.launch {
            delay(SHRINK_MS.toLong())
            trashRepository.trash(moved)
            // Kept small until the grid has dropped them, then forgotten, so Undo shows them again.
            delay(GONE_MS)
            leaving -= moved
        }
    }

    fun addToAlbum(album: AlbumId, ids: Set<ItemId>, onAdded: (Int) -> Unit = {}) {
        viewModelScope.launch { onAdded(albumRepository.addItems(album, ids)) }
    }

    fun createAlbumWith(name: String, ids: Set<ItemId>, onAdded: (Int) -> Unit) {
        viewModelScope.launch {
            val album = albumRepository.create(name)
            onAdded(albumRepository.addItems(album, ids))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
