package io.github.kibyte_crew.nook.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val trashRepository: TrashRepository,
    private val itemRepository: ItemRepository,
    settings: SettingsRepository
) : ViewModel() {
    val trashDays = settings.settings.map { it.trashDays }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val items = trashDays
        .flatMapLatest { days -> trashRepository.observeTrashed(oldestFirst = days > 0).map { days to it } }
        .map { (days, items) ->
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            GridModel(
                trashEntries(items, days, now, zone, shaped = true),
                trashEntries(items, days, now, zone, shaped = false),
                items.size
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as GridModel?)

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    fun restore(ids: Set<ItemId>, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(trashRepository.restore(ids)) }
    }

    fun deleteNow(ids: Set<ItemId>, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(trashRepository.deleteNow(ids)) }
    }
}
