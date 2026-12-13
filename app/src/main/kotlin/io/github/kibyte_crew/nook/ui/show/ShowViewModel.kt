package io.github.kibyte_crew.nook.ui.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ShowViewModel @Inject constructor(
    private val session: ShowSession,
    private val items: ItemRepository,
    private val remote: RemoteMedia,
    private val appLock: AppLock,
    lockSetup: LockSetupRepository
) : ViewModel() {
    /** Null until known. Without a lock there is nothing to stop someone leaving the show. */
    val canShow = lockSetup.setup.map { it.required }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun start(ids: List<ItemId>, pin: Boolean) = session.start(ids, pin)

    fun lock() = appLock.lock()

    fun observeItem(id: ItemId): Flow<Item?> = items.observeItem(id)

    fun thumbnailFile(id: ItemId): File = items.thumbnailFile(id)

    /** The item's file, brought back from Drive if need be. */
    suspend fun mediaFile(item: Item): File? = items.localMediaFile(item)
        ?: (remote.fetch(item.id) as? Fetched.Ready)?.file
}
