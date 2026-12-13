package io.github.kibyte_crew.nook.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.NetworkState
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceActivity
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.ModelSet
import io.github.kibyte_crew.nook.data.faces.ModelStore
import io.github.kibyte_crew.nook.processing.FaceScanWorker
import io.github.kibyte_crew.nook.ui.faces.shownPeople
import io.github.kibyte_crew.nook.ui.faces.shownQuestions
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AiViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val models: ModelStore,
    set: ModelSet,
    private val repository: FaceRepository,
    private val activity: FaceActivity,
    private val network: NetworkState,
    statusSource: FaceStatusSource
) : ViewModel() {
    val downloadBytes = set.files.sumOf { it.bytes }

    val status = statusSource.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), FaceStatus.Off)

    /** Everyone found who isn't hidden. */
    val people = shownPeople(repository, settings).map { found -> found.filterNot { it.hidden } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyList())

    /** How many faces there are to ask about. */
    val questions = shownQuestions(repository, settings).map { it.size }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), 0)

    /** A restore brought faces back and nobody has said yet whether to carry on. */
    val restored = settings.settings.map { it.faceRestorePrompt && !it.faceRecognition }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), false)

    fun onMobileData() = !network.isUnmetered()

    fun turnOn() {
        viewModelScope.launch {
            activity.reset()
            settings.setFaceRestorePrompt(false)
            settings.setFaceRecognition(true)
            FaceScanWorker.enqueue(context)
        }
    }

    fun retry() {
        activity.reset()
        FaceScanWorker.enqueue(context)
    }

    /** Not wanted on this phone: the restored faces go, and it stays off. */
    fun declineRestored() {
        reset()
        viewModelScope.launch { settings.setFaceRestorePrompt(false) }
    }

    /** Turns it off and removes the models and everything learned from the photos. */
    fun reset() {
        viewModelScope.launch {
            // Half a reset would leave face data behind.
            withContext(NonCancellable) {
                // Off first: a scan that is running stops writing before the data goes.
                settings.setFaceRecognition(false)
                FaceScanWorker.cancel(context)
                repository.clearAll()
                models.delete()
                settings.setFacePurgePending(true)
                activity.reset()
            }
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
