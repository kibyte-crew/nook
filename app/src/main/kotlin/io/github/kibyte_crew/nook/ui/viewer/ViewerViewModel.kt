package io.github.kibyte_crew.nook.ui.viewer

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.backup.BackupWorker
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.AlbumSortRepository
import io.github.kibyte_crew.nook.data.repository.ExportRepository
import io.github.kibyte_crew.nook.data.repository.GalleryViewRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.sync.BackupRepository
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import io.github.kibyte_crew.nook.navigation.ViewerRoute
import io.github.kibyte_crew.nook.ui.designsystem.GONE_MS
import io.github.kibyte_crew.nook.ui.designsystem.SHRINK_MS
import io.github.kibyte_crew.nook.ui.faces.inAll
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val albumRepository: AlbumRepository,
    albumSorts: AlbumSortRepository,
    private val trashRepository: TrashRepository,
    galleryView: GalleryViewRepository,
    private val exportRepository: ExportRepository,
    private val remote: RemoteMedia,
    private val appLock: AppLock,
    private val backup: BackupRepository,
    private val settings: SettingsRepository,
    faces: FaceRepository,
    @ApplicationContext private val context: Context,
    private val newPhotos: NewPhotos,
    val resume: ResumePositions
) : ViewModel() {
    /** True while a new picture is being written. */
    var making by mutableStateOf(false)
        private set

    /** Keeps [bitmap] as a new photo beside [like]. */
    fun saveNew(bitmap: Bitmap, like: Item, suffix: String, onDone: (Boolean) -> Unit) {
        if (making) return
        making = true
        viewModelScope.launch {
            try {
                onDone(newPhotos.save(bitmap, like, suffix))
            } finally {
                making = false
            }
        }
    }

    /** Keeps the frame of a video at [position] as a photo. */
    fun saveFrame(item: Item, position: Long, suffix: String, onDone: (Boolean) -> Unit) {
        val file = mediaFile(item) ?: return
        viewModelScope.launch {
            val frame = withContext(Dispatchers.IO) {
                runCatching {
                    MediaMetadataRetriever().use {
                        it.setDataSource(file.path)
                        it.getFrameAtTime(position * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                    }
                }.getOrNull()
            }
            if (frame == null) onDone(false) else saveNew(frame, item, suffix, onDone)
        }
    }

    private val route = savedState.toRoute<ViewerRoute>()

    val startId = ItemId(route.itemId)

    /** Opened from Trash: the item can only be restored or deleted for good. */
    val inTrash = route.trashed

    /** Swipe order follows the screen the viewer was opened from. Null while loading. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val ids = when {
        // The same order as the Trash grid, which counts down from the oldest when items expire.
        route.trashed -> settings.settings.map { it.trashDays > 0 }.distinctUntilChanged()
            .flatMapLatest { trashRepository.observeTrashedIds(oldestFirst = it) }
        route.albumId != null -> albumSorts.observe(AlbumId(route.albumId))
            .flatMapLatest { albumRepository.observeItemIds(AlbumId(route.albumId), it) }
        route.personId != null -> faces.observePersonItems(route.personId).map { items -> items.map { it.id } }
        route.together != null -> combine(route.together.split(',').map(faces::observePersonItems)) { people ->
            inAll(people.toList()).map { it.id }
        }
        // The same order and filter as the grid it was opened from.
        else ->
            galleryView.view
                .flatMapLatest { itemRepository.observeActiveIds(it) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val albums = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeAlbumsContaining(id: ItemId): Flow<Set<AlbumId>> = albumRepository.observeAlbumsContaining(id)

    fun addToAlbum(album: AlbumId, id: ItemId) {
        viewModelScope.launch { albumRepository.addItems(album, listOf(id)) }
    }

    fun createAlbumWith(name: String, id: ItemId) {
        viewModelScope.launch { albumRepository.addItems(albumRepository.create(name), listOf(id)) }
    }

    fun setTakenAt(id: ItemId, takenAt: Long) {
        viewModelScope.launch { itemRepository.setTakenAt(id, takenAt) }
    }

    fun observeItem(id: ItemId): Flow<Item?> = itemRepository.observeItem(id)

    fun setFavorite(id: ItemId, favorite: Boolean) {
        viewModelScope.launch { itemRepository.setFavorite(id, favorite) }
    }

    fun mediaFile(item: Item): File? = itemRepository.localMediaFile(item)

    /** Files being brought back from Drive. */
    val downloads = mutableStateMapOf<ItemId, Download>()

    fun download(id: ItemId) {
        if (downloads[id] is Download.Running) return
        downloads[id] = Download.Running(0f)
        viewModelScope.launch {
            val result = remote.fetch(id) { downloads[id] = Download.Running(it) }
            downloads[id] = if (result is Fetched.Failed) Download.Failed(result.why) else Download.Done
        }
    }

    /** Tries this item's upload again without waiting out the pause. */
    fun retryBackup(id: ItemId) {
        viewModelScope.launch {
            backup.retryOne(id)
            BackupWorker.enqueue(context, settings.settings.first(), replace = true)
        }
    }

    fun thumbnailFile(id: ItemId): File = itemRepository.thumbnailFile(id)

    private val saving = mutableSetOf<ItemId>()

    /** [onDone] gets the folder saved to, or null on failure. Repeat taps while saving do nothing. */
    fun saveToPhone(item: Item, onDone: (String?) -> Unit) {
        if (!saving.add(item.id)) return
        viewModelScope.launch {
            try {
                onDone(exportRepository.saveToPhone(item))
            } finally {
                saving.remove(item.id)
            }
        }
    }

    /** [onReady] gets a temporary copy to hand over, or null if one couldn't be made. */
    fun prepareShare(item: Item, onReady: (File?) -> Unit) {
        if (!sharing.add(item.id)) return
        viewModelScope.launch {
            try {
                onReady(exportRepository.copyForSharing(item))
            } finally {
                sharing.remove(item.id)
            }
        }
    }

    /** The system's share sheet must not lock Nook. */
    fun onShareOpening() = appLock.beginExternalFlow(ExternalFlow.SHARE_SHEET)

    fun onShareClosed() = appLock.endExternalFlow()

    private val sharing = mutableSetOf<ItemId>()

    fun restore(id: ItemId) {
        viewModelScope.launch { trashRepository.restore(listOf(id)) }
    }

    fun deleteNow(id: ItemId) {
        viewModelScope.launch { trashRepository.deleteNow(listOf(id)) }
    }

    /** The item shrinking away on its way to Trash. */
    var leaving by mutableStateOf<ItemId?>(null)
        private set

    fun trash(id: ItemId) {
        leaving = id
        viewModelScope.launch {
            delay(SHRINK_MS.toLong())
            trashRepository.trash(listOf(id))
            delay(GONE_MS)
            if (leaving == id) leaving = null
        }
    }
}
