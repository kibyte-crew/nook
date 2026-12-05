package io.github.kibyte_crew.nook.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val config: AppConfig,
    private val settings: SettingsRepository,
    itemRepository: ItemRepository
) : ViewModel() {
    val itemCount = itemRepository.observeActiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val mediaBytes = itemRepository.observeLocalMediaBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val allowScreenshots = settings.settings.map { it.debugAllowScreenshots }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val skipPin = settings.settings.map { it.debugSkipPin }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val accent = settings.settings.map { it.accent }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccentColor.WHITE)

    fun setAccent(value: AccentColor) {
        viewModelScope.launch { settings.setAccent(value) }
    }

    fun setSkipPin(value: Boolean) {
        viewModelScope.launch { settings.setDebugSkipPin(value) }
    }

    fun setAllowScreenshots(value: Boolean) {
        viewModelScope.launch { settings.setDebugAllowScreenshots(value) }
    }
}
