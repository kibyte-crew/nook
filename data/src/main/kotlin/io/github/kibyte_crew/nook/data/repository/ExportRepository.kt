package io.github.kibyte_crew.nook.data.repository

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * Puts a copy of a vault item in the phone's shared storage, where the gallery and other apps can
 * see it. Only ever on the user's request; the item stays in the vault. Needs no permission.
 */
class ExportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultFiles: VaultFiles,
    private val remote: RemoteMedia,
    private val dispatchers: AppDispatchers
) : LendSource {
    override suspend fun copyFor(item: Item): File? = copyForSharing(item)

    /**
     * A temporary copy for another app to read, kept the same way as a saved one: the original if
     * there is one. Null if it couldn't be made.
     */
    suspend fun copyForSharing(item: Item): File? = withContext(dispatchers.io) {
        val source = bestCopy(item) ?: return@withContext null
        // A folder of its own, so the name can stay readable.
        val folder = File(vaultFiles.shareDir, UUID.randomUUID().toString())
        val name = item.sourceName.substringBeforeLast('.').ifBlank { item.id.value }
        // Names come from other apps, so nothing that could leave the folder.
        val target = File(folder, "${name.replace('/', '_')}.${source.extension}")
        try {
            vaultFiles.requireSpaceFor(source.length())
            source.copyTo(target)
        } catch (_: IOException) {
            folder.deleteRecursively()
            null
        }
    }

    /** Fetched from Drive if it isn't on this phone. */
    private suspend fun bestCopy(item: Item): File? {
        val original = item.originalExt?.let { vaultFiles.originalFile(item.id, it) }?.takeIf { it.exists() }
        return original
            ?: vaultFiles.presentMedia(item.id, item.mediaExt)
            ?: (remote.fetch(item.id) as? Fetched.Ready)?.file
    }

    /** Returns the folder the copy went to, such as `Pictures/Nook`, or null if it couldn't be saved. */
    suspend fun saveToPhone(item: Item): String? = withContext(dispatchers.io) {
        val source = bestCopy(item) ?: return@withContext null

        val video = item.kind == ItemKind.VIDEO
        val folder = (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/" + FOLDER
        val collection = if (video) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            // The stored file may be a different type from what was imported, or the original of it.
            val name = item.sourceName.substringBeforeLast('.').ifBlank { item.id.value }
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.${source.extension}")
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(source.extension.lowercase()) ?: item.mime
            )
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            // Hidden from other apps until the copy is complete.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        folder.takeIf { write(source, collection, values) }
    }

    private fun write(source: File, collection: Uri, values: ContentValues): Boolean {
        val resolver: ContentResolver = context.contentResolver
        var target: Uri? = null
        var saved = false
        try {
            target = resolver.insert(collection, values) ?: return false
            val output = resolver.openOutputStream(target) ?: return false
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            saved = resolver.update(target, published, null, null) > 0
        } catch (_: IOException) {
            // Most likely no space left. Reported by the return value.
        } catch (_: IllegalArgumentException) {
            // The phone's media store doesn't accept this type.
        } catch (_: IllegalStateException) {
            // No free name, or shared storage is unavailable.
        } finally {
            if (!saved) target?.let { resolver.delete(it, null, null) }
        }
        return saved
    }

    private companion object {
        const val FOLDER = "Nook"
    }
}
