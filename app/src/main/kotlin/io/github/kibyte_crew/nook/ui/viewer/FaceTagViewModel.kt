package io.github.kibyte_crew.nook.ui.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.FaceTapper
import io.github.kibyte_crew.nook.data.faces.PhotoFace
import io.github.kibyte_crew.nook.data.faces.TapResult
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FaceTagViewModel @Inject constructor(
    private val repository: FaceRepository,
    private val tapper: FaceTapper,
    settings: SettingsRepository,
    space: VaultSpace
) : ViewModel() {
    /** Tagging is offered at all. */
    val available = combine(settings.settings, space.decoy) { now, decoy -> now.faceRecognition && !decoy }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), false)

    val people = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyList())

    val names = repository.observeNames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyList())

    fun observeFaces(item: ItemId) = repository.observeFaces(item)

    suspend fun looksLike(tapped: TapResult.New) = repository.looksLike(tapped.embedding)

    suspend fun looksLike(face: PhotoFace) = repository.looksLikeFace(face.id)

    fun observePeopleOn(item: ItemId) = repository.observePeopleOn(item)

    private val mutableTapped = MutableStateFlow<TapResult?>(null)
    private val mutableSearching = MutableStateFlow(false)

    /** What the last tap led to, until it is dealt with. */
    val tapped = mutableTapped.asStateFlow()
    val searching = mutableSearching.asStateFlow()
    private var search: Job? = null

    fun tap(item: ItemId, at: FaceTap, aspect: Float) {
        if (mutableSearching.value) return
        mutableSearching.value = true
        search = viewModelScope.launch {
            try {
                mutableTapped.value = tapper.find(item, at.x, at.y, aspect, at.zoom)
            } finally {
                mutableSearching.value = false
            }
        }
    }

    fun clearTap() {
        search?.cancel()
        mutableTapped.value = null
    }

    fun addTapped(face: TapResult.New, personId: String) {
        viewModelScope.launch { repository.addTapped(face.item, face.box, face.embedding, personId) }
    }

    fun addTappedNew(face: TapResult.New, name: String) {
        viewModelScope.launch { repository.addTappedNew(face.item, face.box, face.embedding, name) }
    }

    fun assign(face: PhotoFace, personId: String) {
        viewModelScope.launch { repository.assign(face.id, personId) }
    }

    /** A first name for an unnamed group names all of it; over a name it means this is someone else. */
    fun name(face: PhotoFace, name: String) {
        viewModelScope.launch {
            val person = face.personId
            if (person != null && face.name.isBlank()) {
                repository.rename(person, name)
            } else {
                repository.assignNew(face.id, name)
            }
        }
    }

    fun add(item: ItemId, personId: String) {
        viewModelScope.launch { repository.addByHand(item, personId) }
    }

    fun addNew(item: ItemId, name: String) {
        viewModelScope.launch { repository.addByHandNew(item, name) }
    }

    fun notThisPerson(face: PhotoFace, item: ItemId) {
        val person = face.personId ?: return
        viewModelScope.launch { repository.notThisPerson(person, listOf(item)) }
    }

    fun remove(face: PhotoFace) {
        viewModelScope.launch { repository.removeFace(face.id) }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
