package io.github.kibyte_crew.nook.ui.faces

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.navigation.PersonRoute
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PersonViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val faces: FaceRepository,
    private val itemRepository: ItemRepository,
    private val albumRepository: AlbumRepository,
    private val trashRepository: TrashRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    val id = savedState.toRoute<PersonRoute>().personId

    /** Everyone shown, including this one. Null until read. */
    val people = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as List<PersonSummary>?)

    val names = faces.observeNames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val items = faces.observePersonItems(id)
        .map { GridModel.of(it, headings = true) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as GridModel?)

    /** The first and last year they were photographed. */
    val years = faces.observePersonItems(id)
        .map { list ->
            val zone = ZoneId.systemDefault()
            list.map { Instant.ofEpochMilli(it.takenAt).atZone(zone).year }
                .let { years -> years.minOrNull()?.let { it to years.max() } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val columns = settings.settings.map { it.gridColumns }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 4)

    fun thumbnailFile(item: ItemId): File = itemRepository.thumbnailFile(item)

    fun setColumns(value: Int) {
        viewModelScope.launch { settings.setGridColumns(value) }
    }

    fun selectAll(onIds: (List<ItemId>) -> Unit) {
        viewModelScope.launch { onIds(faces.observePersonItems(id).first().map { it.id }) }
    }

    fun setHidden(hidden: Boolean) {
        viewModelScope.launch { faces.setHidden(id, hidden) }
    }

    fun rename(name: String) {
        viewModelScope.launch { faces.rename(id, name) }
    }

    /** The one with a name stays; merging this one away empties its page, which then closes. */
    fun merge(other: PersonSummary, keepOther: Boolean) {
        viewModelScope.launch {
            if (keepOther) faces.merge(id, other.id) else faces.merge(other.id, id)
        }
    }

    /** Their page empties, and closes itself. */
    fun remove() {
        viewModelScope.launch { faces.removePerson(id) }
    }

    fun notThisPerson(items: Set<ItemId>) {
        viewModelScope.launch { faces.notThisPerson(id, items) }
    }

    fun useAsCover(item: ItemId, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(faces.useAsCover(id, item)) }
    }

    fun trash(ids: Set<ItemId>, onDone: () -> Unit) {
        viewModelScope.launch {
            trashRepository.trash(ids)
            onDone()
        }
    }

    fun addToAlbum(album: AlbumId, ids: Set<ItemId>, onAdded: (Int) -> Unit) {
        viewModelScope.launch { onAdded(albumRepository.addItems(album, ids)) }
    }

    fun createAndAdd(name: String, ids: Set<ItemId>, onAdded: (Int) -> Unit) {
        viewModelScope.launch { onAdded(albumRepository.addItems(albumRepository.create(name), ids)) }
    }
}
