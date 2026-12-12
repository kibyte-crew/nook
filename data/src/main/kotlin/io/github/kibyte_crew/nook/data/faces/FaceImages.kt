package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.common.NetworkState
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteFetch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** The full-size picture to scan. A thumbnail never stands in for it. */
sealed interface ImageFile {
    /** [temporary] ones were fetched for this and go away again. */
    data class Ready(val file: File, val temporary: Boolean) : ImageFile

    /** It's only in Drive, and can't be fetched just now. */
    data object Waiting : ImageFile

    data object Unavailable : ImageFile
}

@Singleton
class FaceImages @Inject constructor(
    private val files: VaultFiles,
    private val remote: RemoteFetch,
    private val settings: SettingsRepository,
    private val network: NetworkState
) {
    private val dir get() = File(files.shareDir.parentFile, "face-scan")

    /** Removes whatever a run that was killed left behind. */
    fun clearTemporary() {
        dir.deleteRecursively()
    }

    /** Runs [block] with the picture of [item], deleting it afterwards if it was only fetched for this. */
    suspend fun <T> use(item: ItemEntity, block: suspend (ImageFile) -> T): T {
        val image = local(item)?.let { ImageFile.Ready(it, temporary = false) } ?: fetch(item)
        return try {
            block(image)
        } finally {
            if (image is ImageFile.Ready && image.temporary) image.file.delete()
        }
    }

    /** The kept original if it's here, else the stored photo. */
    private fun local(item: ItemEntity): File? {
        val id = ItemId(item.id)
        return item.originalExt?.takeIf { item.hasKeptOriginal }
            ?.let { files.originalFile(id, it) }?.takeIf { it.exists() }
            ?: files.presentMedia(id, item.mediaExt)
    }

    private suspend fun fetch(item: ItemEntity): ImageFile {
        val original = item.driveOriginalFileId != null
        if (!original && item.driveMediaFileId == null) return ImageFile.Unavailable
        if (!network.isUnmetered() && !settings.settings.first().backupOverMobileData) return ImageFile.Waiting
        val ext = item.originalExt.takeIf { original } ?: item.mediaExt
        return when (val got = remote.fetchTemp(ItemId(item.id), original, File(dir, "${item.id}.$ext"))) {
            is Fetched.Ready -> ImageFile.Ready(got.file, temporary = true)
            is Fetched.Failed -> when (got.why) {
                Fetched.Why.OFFLINE, Fetched.Why.NOT_CONNECTED, Fetched.Why.NO_SPACE, Fetched.Why.OTHER ->
                    ImageFile.Waiting
                // Only a file that is really not there counts against the photo.
                Fetched.Why.GONE -> ImageFile.Unavailable
            }
        }
    }
}
