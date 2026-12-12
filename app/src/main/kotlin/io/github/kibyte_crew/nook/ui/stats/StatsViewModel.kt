package io.github.kibyte_crew.nook.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.stats.StatsRepository
import io.github.kibyte_crew.nook.data.stats.VaultStats
import io.github.kibyte_crew.nook.data.sync.FreeUpSpace
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatsUi(val stats: VaultStats, val freeableBytes: Long, val backupOn: Boolean, val libraryCopyAt: Long)

@HiltViewModel
class StatsViewModel @Inject constructor(
    stats: StatsRepository,
    freeUp: FreeUpSpace,
    settings: SettingsRepository,
    private val items: ItemRepository
) : ViewModel() {
    /** Null until the first numbers are in. */
    val ui = combine(stats.observe(), freeUp.observe(), settings.settings) { vault, freeable, s ->
        StatsUi(vault, freeable.bytes, s.backupEnabled, s.libraryCopyAt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun thumbnail(id: ItemId): File = items.thumbnailFile(id)
}
