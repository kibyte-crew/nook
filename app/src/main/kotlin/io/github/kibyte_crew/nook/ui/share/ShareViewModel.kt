package io.github.kibyte_crew.nook.ui.share

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.CompressionProgress
import io.github.kibyte_crew.nook.data.repository.ContentUriSource
import io.github.kibyte_crew.nook.data.repository.ImportEvent
import io.github.kibyte_crew.nook.data.repository.ImportRepository
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.repository.StagedBatch
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ShareState {
    data object Starting : ShareState

    /** No PIN yet: there is no vault to add to. */
    data object NotSetUp : ShareState

    data class Copying(val done: Int, val total: Int) : ShareState

    /** Nothing shared was a readable photo or video. */
    data class NothingToAdd(val failed: Int) : ShareState

    /** Copied and waiting for the user's fingerprint. */
    data class Ready(val batch: StagedBatch) : ShareState

    data class Importing(val done: Int, val total: Int) : ShareState

    data class Finished(val summary: ImportSummary) : ShareState

    /** [videoStarted]: a video is being compressed, so the work carries on once this closes. */
    data class Compressing(
        val summary: ImportSummary,
        val progress: CompressionProgress,
        val videoStarted: Boolean
    ) : ShareState
}

/**
 * Copy first (the sender's read grant dies with the activity), then confirm with the phone's
 * authentication. This only ever adds: it never unlocks the app or shows what is already stored.
 * Anything not imported is deleted when the activity finishes.
 */
@HiltViewModel
class ShareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importRepository: ImportRepository,
    private val lockSetup: LockSetupRepository,
    private val processingRepository: ProcessingRepository,
    private val appLock: AppLock,
    settings: SettingsRepository,
    private val dispatchers: AppDispatchers
) : ViewModel() {
    private val _state = MutableStateFlow<ShareState>(ShareState.Starting)
    val state: StateFlow<ShareState> = _state.asStateFlow()

    /** The permission dialog must not lock Nook. */
    fun onPermissionAsking() = appLock.beginExternalFlow(ExternalFlow.PERMISSION_REQUEST)

    fun onPermissionAnswered() = appLock.endExternalFlow()

    private var job: Job? = null
    private var pendingBatch: String? = null

    val defaultQuality = settings.settings.map { it.defaultQuality }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MediaQuality.COMPRESSED)

    fun start(uris: List<Uri>) {
        if (job != null) return
        job = viewModelScope.launch {
            if (!lockSetup.setup.first().onboarded) {
                _state.value = ShareState.NotSetUp
                return@launch
            }
            val sources = withContext(dispatchers.io) {
                uris.map { ContentUriSource.from(context, it, takePersistablePermission = false) }
            }
            _state.value = ShareState.Copying(0, sources.size)
            val batch = importRepository.stageInbox(sources) { done, total, _ ->
                _state.value = ShareState.Copying(done, total)
            }
            pendingBatch = batch.batchId
            _state.value = if (batch.entries.isEmpty()) {
                ShareState.NothingToAdd(batch.failed)
            } else {
                ShareState.Ready(batch)
            }
        }
    }

    /** Call only after the user has confirmed. */
    fun add(quality: MediaQuality) {
        val batch = (_state.value as? ShareState.Ready)?.batch ?: return
        _state.value = ShareState.Importing(0, batch.entries.size)
        job = viewModelScope.launch {
            var finished: ImportSummary? = null
            importRepository.importInbox(batch, albumId = null, quality).collect { event ->
                when (event) {
                    is ImportEvent.Progress -> _state.value = ShareState.Importing(event.done, event.total)
                    is ImportEvent.Finished -> finished = event.summary
                }
            }
            val summary = finished ?: return@launch
            if (summary.queuedIds.isEmpty()) {
                _state.value = ShareState.Finished(summary)
            } else {
                var videoStarted = false
                combine(
                    processingRepository.observeProgress(summary.queuedIds),
                    processingRepository.observeActivity()
                ) { progress, activity -> progress to (activity.current == ItemKind.VIDEO) }
                    .collect { (progress, video) ->
                        videoStarted = videoStarted || video
                        _state.value = ShareState.Compressing(summary, progress, videoStarted)
                    }
            }
        }
    }

    override fun onCleared() {
        pendingBatch?.let(importRepository::discardInbox)
    }
}
