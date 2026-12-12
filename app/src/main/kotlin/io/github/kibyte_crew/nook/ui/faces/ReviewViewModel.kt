package io.github.kibyte_crew.nook.ui.faces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceQuestion
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.faces.QuestionKind
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReviewState {
    data object Loading : ReviewState

    /** [picture] is the full-size photo if it is on the phone, else its thumbnail. */
    data class Asking(val round: ReviewRound, val picture: File) : ReviewState

    data object Done : ReviewState
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val faces: FaceRepository,
    private val items: ItemRepository,
    settings: SettingsRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow<ReviewState>(ReviewState.Loading)
    val state = mutableState.asStateFlow()

    val people = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<PersonSummary>())

    val names = faces.observeNames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { show(ReviewRound.start(faces.observeReview().first())) }
    }

    fun yes(question: FaceQuestion) = answer(question) { faces.assign(question.faceId, question.personId) }

    fun someoneElse(question: FaceQuestion, personId: String) = answer(question) {
        takeOff(question)
        faces.assign(question.faceId, personId)
    }

    fun newName(question: FaceQuestion, name: String) = answer(question) {
        takeOff(question)
        faces.assignNew(question.faceId, name)
    }

    fun dontKnow(question: FaceQuestion) = answer(question) { takeOff(question) }

    fun notAFace(question: FaceQuestion) = answer(question) { faces.removeFace(question.faceId) }

    /** Records that it isn't them; one already under their name is taken off it. */
    private suspend fun takeOff(question: FaceQuestion) = when (question.kind) {
        QuestionKind.DOUBTFUL -> faces.notThisPerson(question.personId, listOf(question.item))
        QuestionKind.SUGGESTION -> faces.reject(question.faceId, question.personId)
    }

    private fun answer(question: FaceQuestion, write: suspend () -> Unit) {
        val asking = mutableState.value as? ReviewState.Asking ?: return
        val busy = asking.round.begin(question) ?: return
        mutableState.value = asking.copy(round = busy)
        viewModelScope.launch {
            write()
            show(busy.next(faces.observeReview().first()))
        }
    }

    private suspend fun show(round: ReviewRound?) {
        mutableState.value = if (round == null) {
            ReviewState.Done
        } else {
            ReviewState.Asking(round, picture(round.current.item))
        }
    }

    private suspend fun picture(id: ItemId): File =
        items.getItems(listOf(id)).firstOrNull()?.let(items::localMediaFile) ?: items.thumbnailFile(id)
}
