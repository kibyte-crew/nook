package io.github.kibyte_crew.nook.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.repository.GalleryViewRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.Savings
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShorterTrash(val days: Int, val count: Int)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val config: AppConfig,
    private val settings: SettingsRepository,
    private val galleryView: GalleryViewRepository,
    private val trashRepository: TrashRepository,
    itemRepository: ItemRepository
) : ViewModel() {
    val itemCount = itemRepository.observeActiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val mediaBytes = itemRepository.observeLocalMediaBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val allowScreenshots = settings.settings.map { it.allowScreenshots }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val skipPin = settings.settings.map { it.debugSkipPin }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val accent = settings.settings.map { it.accent }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccentColor.WHITE)

    val defaultQuality = settings.settings.map { it.defaultQuality }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaQuality.COMPRESSED)

    val minBattery = settings.settings.map { it.compressMinBattery }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NookSettings.DEFAULT_COMPRESS_MIN_BATTERY)

    val savings = itemRepository.observeSavings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Savings())

    fun setDefaultQuality(value: MediaQuality) {
        viewModelScope.launch { settings.setDefaultQuality(value) }
    }

    fun setMinBattery(percent: Int) {
        viewModelScope.launch { settings.setCompressMinBattery(percent) }
    }

    val defaultSort = settings.settings.map { it.defaultSort }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GallerySort.TAKEN)

    val autoLockDelay = settings.settings.map { it.autoLockDelay }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AutoLockDelay.IMMEDIATELY)

    val compressionLevel = settings.settings.map { it.compressionLevel }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompressionLevel.HIGH)

    val trashDays = settings.settings.map { it.trashDays }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NookSettings.DEFAULT_TRASH_DAYS)

    private val _shorterTrash = MutableStateFlow<ShorterTrash?>(null)

    /** Set while a shorter period would delete items right away, until the user decides. */
    val shorterTrash = _shorterTrash.asStateFlow()

    fun setTrashDays(days: Int) {
        viewModelScope.launch {
            val count = trashRepository.countExpired(days)
            if (count > 0) _shorterTrash.value = ShorterTrash(days, count) else settings.setTrashDays(days)
        }
    }

    fun confirmShorterTrash() {
        val choice = _shorterTrash.value ?: return
        _shorterTrash.value = null
        viewModelScope.launch {
            settings.setTrashDays(choice.days)
            trashRepository.purgeExpired(choice.days)
        }
    }

    fun dismissShorterTrash() {
        _shorterTrash.value = null
    }

    fun setCompressionLevel(value: CompressionLevel) {
        viewModelScope.launch { settings.setCompressionLevel(value) }
    }

    fun setDefaultSort(value: GallerySort) {
        viewModelScope.launch {
            settings.setDefaultSort(value)
            // So the new default shows now, not after a restart.
            galleryView.reset()
        }
    }

    fun setAutoLockDelay(value: AutoLockDelay) {
        viewModelScope.launch { settings.setAutoLockDelay(value) }
    }

    fun setAccent(value: AccentColor) {
        viewModelScope.launch { settings.setAccent(value) }
    }

    fun setSkipPin(value: Boolean) {
        viewModelScope.launch { settings.setDebugSkipPin(value) }
    }

    fun setAllowScreenshots(value: Boolean) {
        viewModelScope.launch { settings.setAllowScreenshots(value) }
    }
}
