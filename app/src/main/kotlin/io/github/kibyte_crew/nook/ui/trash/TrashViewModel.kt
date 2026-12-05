package io.github.kibyte_crew.nook.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.ui.designsystem.asCells
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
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

    val items = trashRepository.pagedTrashed().map { it.asCells() }.cachedIn(viewModelScope)

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    fun restore(ids: Set<ItemId>, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(trashRepository.restore(ids)) }
    }

    fun deleteNow(ids: Set<ItemId>, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(trashRepository.deleteNow(ids)) }
    }
}
