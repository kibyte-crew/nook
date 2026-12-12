package io.github.kibyte_crew.nook.ui.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.ui.faces.shownPeople
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumsViewModel @Inject constructor(
    private val albumRepository: AlbumRepository,
    private val itemRepository: ItemRepository,
    trashRepository: TrashRepository,
    faces: FaceRepository,
    settings: SettingsRepository
) : ViewModel() {
    /** Null while loading, so the empty state doesn't flash. */
    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val trashedCount = trashRepository.observeTrashedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val people = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    /** A photo's own file, which stays sharp at the width of a cover; otherwise the thumbnail. */
    suspend fun coverFile(id: ItemId): File = itemRepository.getItems(listOf(id)).firstOrNull()
        ?.takeIf { it.kind == ItemKind.PHOTO }
        ?.let(itemRepository::localMediaFile)
        ?: thumbnailFile(id)

    fun create(name: String, onCreated: (AlbumId) -> Unit) {
        viewModelScope.launch { onCreated(albumRepository.create(name)) }
    }
}
