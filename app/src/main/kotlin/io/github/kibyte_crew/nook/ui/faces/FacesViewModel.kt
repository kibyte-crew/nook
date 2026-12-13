package io.github.kibyte_crew.nook.ui.faces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.settings.FaceStatus
import io.github.kibyte_crew.nook.ui.settings.FaceStatusSource
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FacesViewModel @Inject constructor(
    private val faces: FaceRepository,
    settings: SettingsRepository,
    statusSource: FaceStatusSource
) : ViewModel() {
    /** Empty while recognition is off, and in the decoy vault. Null until read. */
    val people: StateFlow<List<PersonSummary>?> = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** How many faces there are to ask about. */
    val questions: StateFlow<Int> = shownQuestions(faces, settings)
        .map { it.size }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val status: StateFlow<FaceStatus> = statusSource.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FaceStatus.Off)

    /** All of [others] become [kept]. */
    fun merge(kept: String, others: List<String>) {
        viewModelScope.launch { others.filter { it != kept }.forEach { faces.merge(it, kept) } }
    }

    fun setHidden(ids: List<String>, hidden: Boolean) {
        viewModelScope.launch { ids.forEach { faces.setHidden(it, hidden) } }
    }
}

/** The one of [chosen] to keep when they are merged: a named one, else the one with most photos. */
internal fun keeper(chosen: List<PersonSummary>): PersonSummary? =
    chosen.maxWithOrNull(compareBy<PersonSummary> { it.name.isNotBlank() }.thenBy { it.photos })
