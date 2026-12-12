package io.github.kibyte_crew.nook.ui.faces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class FacesViewModel @Inject constructor(faces: FaceRepository, settings: SettingsRepository) : ViewModel() {
    /** Empty while recognition is off, and in the decoy vault. */
    val people: StateFlow<List<PersonSummary>> = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** There is something to ask about. */
    val canReview: StateFlow<Boolean> = shownQuestions(faces, settings)
        .map { it.isNotEmpty() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}
