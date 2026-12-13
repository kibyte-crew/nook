package io.github.kibyte_crew.nook.ui.collage

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import io.github.kibyte_crew.nook.ui.viewer.NewPhotos
import io.github.kibyte_crew.nook.ui.viewer.decode
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The photos being put together. */
data class CollageWork(val like: Item, val photos: List<Bitmap>)

@HiltViewModel
class CollageViewModel @Inject constructor(
    private val items: ItemRepository,
    private val remote: RemoteMedia,
    private val newPhotos: NewPhotos
) : ViewModel() {
    /** Set from asking until the screen is closed. */
    var open by mutableStateOf(false)
        private set
    var work by mutableStateOf<CollageWork?>(null)
        private set
    var saving by mutableStateOf(false)
        private set

    /** [onRefused] when [ids] aren't a number of photos a collage can hold, [onFailed] if one can't be read. */
    fun start(ids: List<ItemId>, onRefused: () -> Unit, onFailed: () -> Unit) {
        viewModelScope.launch {
            val chosen = if (ids.size in
                COLLAGE_PHOTOS
            ) {
                ids.mapNotNull { items.observeItem(it).first() }
            } else {
                emptyList()
            }
            if (chosen.size != ids.size || chosen.isEmpty() || chosen.any { it.kind != ItemKind.PHOTO }) {
                onRefused()
                return@launch
            }
            open = true
            val photos = chosen.mapNotNull { item ->
                val file = items.localMediaFile(item) ?: (remote.fetch(item.id) as? Fetched.Ready)?.file
                // Smaller each when there are many, to stay within memory.
                file?.let { decode(it, if (chosen.size > FEW) SMALL else LARGE) }
            }
            if (photos.size != chosen.size) {
                close()
                onFailed()
            } else if (open) {
                work = CollageWork(chosen.first(), photos)
            }
        }
    }

    fun save(picture: Bitmap, suffix: String, onDone: (Boolean) -> Unit) {
        val like = work?.like ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                onDone(newPhotos.save(picture, like, suffix))
            } finally {
                saving = false
            }
        }
    }

    fun close() {
        open = false
        work = null
    }

    private companion object {
        const val FEW = 4
        const val LARGE = 2048
        const val SMALL = 1200
    }
}
