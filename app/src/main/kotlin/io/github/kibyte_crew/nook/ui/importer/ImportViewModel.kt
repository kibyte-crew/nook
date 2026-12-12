package io.github.kibyte_crew.nook.ui.importer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.repository.CompressionProgress
import io.github.kibyte_crew.nook.data.repository.ContentUriSource
import io.github.kibyte_crew.nook.data.repository.ImportEvent
import io.github.kibyte_crew.nook.data.repository.ImportRepository
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ImportUiState {
    data object Idle : ImportUiState

    data class Running(val done: Int, val total: Int) : ImportUiState

    data class Done(val summary: ImportSummary) : ImportUiState

    data class Compressing(val summary: ImportSummary, val progress: CompressionProgress) : ImportUiState

    /** Said once, after the first import that added something. */
    data class OriginalsNote(val added: Int) : ImportUiState
}

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importRepository: ImportRepository,
    private val processingRepository: ProcessingRepository,
    private val savedState: SavedStateHandle,
    private val settings: SettingsRepository,
    private val appLock: AppLock,
    private val dispatchers: AppDispatchers
) : ViewModel() {
    private val _state = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** How many were added, while the note about the originals is waiting for the sheet to close. */
    private var noteDue: Int? = null

    val defaultQuality = settings.settings.map { it.defaultQuality }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MediaQuality.COMPRESSED)

    /** Leaving for the system picker must not lock the vault. */
    fun onPickerOpening(quality: MediaQuality) {
        // Saved: the system may close Nook while the picker is in front.
        savedState[QUALITY] = quality.name
        appLock.beginExternalFlow(ExternalFlow.PHOTO_PICKER)
    }

    fun onPicked(uris: List<Uri>, albumId: AlbumId? = null) {
        appLock.endExternalFlow()
        if (uris.isEmpty() || job?.isActive == true) return
        _state.value = ImportUiState.Running(0, uris.size)
        job = viewModelScope.launch {
            val sources = withContext(dispatchers.io) {
                uris.map { ContentUriSource.from(context, it, takePersistablePermission = true) }
            }
            val quality = savedState.get<String>(QUALITY)?.let(MediaQuality::valueOf) ?: defaultQuality.value
            var finished: ImportSummary? = null
            importRepository.import(sources, albumId, quality).collect { event ->
                when (event) {
                    is ImportEvent.Progress -> _state.value = ImportUiState.Running(event.done, event.total)
                    is ImportEvent.Finished -> finished = event.summary
                }
            }
            val summary = finished ?: return@launch
            noteDue = summary.added.takeIf { it > 0 && !settings.settings.first().originalsNoteShown }
            if (summary.queuedIds.isEmpty()) {
                _state.value = ImportUiState.Done(summary)
            } else {
                processingRepository.observeProgress(summary.queuedIds)
                    .collect { _state.value = ImportUiState.Compressing(summary, it) }
            }
        }
    }

    /** The permission dialog must not lock the vault. */
    fun onPermissionAsking() = appLock.beginExternalFlow(ExternalFlow.PERMISSION_REQUEST)

    fun onPermissionAnswered() = appLock.endExternalFlow()

    /** Items already imported stay in the vault. */
    fun cancel() {
        job?.cancel()
        _state.value = ImportUiState.Idle
    }

    /** Closes the sheet, or follows it with the note if one is due. Compression carries on without it. */
    fun dismiss() {
        job?.cancel()
        _state.value = noteDue?.let(ImportUiState::OriginalsNote) ?: ImportUiState.Idle
        noteDue = null
    }

    fun dismissNote() {
        _state.value = ImportUiState.Idle
        viewModelScope.launch { settings.setOriginalsNoteShown() }
    }

    private companion object {
        const val QUALITY = "quality"
    }
}
