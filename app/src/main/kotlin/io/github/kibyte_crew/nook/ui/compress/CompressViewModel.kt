package io.github.kibyte_crew.nook.ui.compress

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.CompressionProgress
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.processing.ProcessingWorker
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CompressState {
    data object Hidden : CompressState

    /** None of the chosen items can be compressed again. */
    data object Nothing : CompressState

    /** [skipped] of the chosen items are already compressed or waiting. */
    data class Confirm(
        val ids: List<ItemId>,
        val skipped: Int,
        val videos: Boolean,
        val level: CompressionLevel
    ) : CompressState

    data class Running(val progress: CompressionProgress, val videos: Boolean) : CompressState
}

/** Compressing items that are already in the vault. */
@HiltViewModel
class CompressViewModel @Inject constructor(
    private val processing: ProcessingRepository,
    private val settings: SettingsRepository,
    private val appLock: AppLock,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val _state = MutableStateFlow<CompressState>(CompressState.Hidden)
    val state = _state.asStateFlow()

    private var job: Job? = null

    fun ask(ids: Collection<ItemId>) {
        val chosen = ids.toList()
        job?.cancel()
        job = viewModelScope.launch {
            val eligible = processing.compressible(chosen)
            _state.value = if (eligible.isEmpty()) {
                CompressState.Nothing
            } else {
                CompressState.Confirm(
                    ids = eligible.keys.toList(),
                    skipped = chosen.size - eligible.size,
                    videos = ItemKind.VIDEO in eligible.values,
                    level = settings.settings.first().compressionLevel
                )
            }
        }
    }

    fun choose(level: CompressionLevel) {
        _state.update { if (it is CompressState.Confirm) it.copy(level = level) else it }
    }

    fun confirm() {
        val confirmed = _state.value as? CompressState.Confirm ?: return
        job?.cancel()
        job = viewModelScope.launch {
            processing.requestCompression(confirmed.ids, confirmed.level)
            ProcessingWorker.enqueue(context)
            processing.observeProgress(confirmed.ids)
                .collect { _state.value = CompressState.Running(it, confirmed.videos) }
        }
    }

    /** Compression carries on; only the sheet goes. */
    fun dismiss() {
        job?.cancel()
        _state.value = CompressState.Hidden
    }

    fun onPermissionAsking() = appLock.beginExternalFlow(ExternalFlow.PERMISSION_REQUEST)

    fun onPermissionAnswered() = appLock.endExternalFlow()
}
