package io.github.kibyte_crew.nook.ui.importer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.repository.ContentUriSource
import io.github.kibyte_crew.nook.data.repository.ImportEvent
import io.github.kibyte_crew.nook.data.repository.ImportRepository
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ImportUiState {
    data object Idle : ImportUiState

    data class Running(val done: Int, val total: Int) : ImportUiState

    data class Done(val summary: ImportSummary) : ImportUiState
}

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importRepository: ImportRepository,
    private val appLock: AppLock,
    private val dispatchers: AppDispatchers
) : ViewModel() {
    private val _state = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Leaving for the system picker must not lock the vault. */
    fun onPickerOpening() = appLock.beginExternalFlow(ExternalFlow.PHOTO_PICKER)

    fun onPicked(uris: List<Uri>, albumId: AlbumId? = null) {
        appLock.endExternalFlow()
        if (uris.isEmpty() || job?.isActive == true) return
        _state.value = ImportUiState.Running(0, uris.size)
        job = viewModelScope.launch {
            val sources = withContext(dispatchers.io) {
                uris.map { ContentUriSource.from(context, it, takePersistablePermission = true) }
            }
            importRepository.import(sources, albumId).collect { event ->
                _state.value = when (event) {
                    is ImportEvent.Progress -> ImportUiState.Running(event.done, event.total)
                    is ImportEvent.Finished -> ImportUiState.Done(event.summary)
                }
            }
        }
    }

    /** Items already imported stay in the vault. */
    fun cancel() {
        job?.cancel()
        _state.value = ImportUiState.Idle
    }

    fun dismiss() {
        _state.value = ImportUiState.Idle
    }
}
