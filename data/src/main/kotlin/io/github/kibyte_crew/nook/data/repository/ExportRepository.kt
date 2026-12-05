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
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * Puts a copy of a vault item in the phone's shared storage, where the gallery and other apps can
 * see it. Only ever on the user's request; the item stays in the vault. Needs no permission.
 */
class ExportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultFiles: VaultFiles,
    private val dispatchers: AppDispatchers
) {
    /** Returns the folder the copy went to, such as `Pictures/Nook`, or null if it couldn't be saved. */
    suspend fun saveToPhone(item: Item): String? = withContext(dispatchers.io) {
        val source = item.originalExt
            ?.let { vaultFiles.originalFile(item.id, it) }
            ?.takeIf { it.exists() }
            ?: vaultFiles.mediaFile(item.id, item.mediaExt)
        if (!source.exists()) return@withContext null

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
