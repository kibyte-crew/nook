package io.github.kibyte_crew.nook.ui.viewer

import android.graphics.Bitmap
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.repository.ImportEvent
import io.github.kibyte_crew.nook.data.repository.ImportRepository
import io.github.kibyte_crew.nook.data.repository.ImportSource
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Adds a picture made inside Nook to the vault, dated like the item it came from. */
class NewPhotos @Inject constructor(
    private val imports: ImportRepository,
    private val items: ItemRepository,
    private val files: VaultFiles,
    private val dispatchers: AppDispatchers
) {
    /** False if it couldn't be saved. The bitmap is written to a short-lived file and imported like any other. */
    suspend fun save(bitmap: Bitmap, like: Item, suffix: String): Boolean {
        val file = File(files.shareDir, "${UUID.randomUUID()}.jpg")
        return try {
            withContext(dispatchers.io) {
                files.shareDir.mkdirs()
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) }
            }
            val name = like.sourceName.substringBeforeLast('.') + " ($suffix).jpg"
            val source = object : ImportSource {
                override val displayName = name
                override val mime = "image/jpeg"
                override val sizeBytes = file.length()
                override val uriString: String? = null
                override val sourceDeletable = false

                override fun open(): InputStream = file.inputStream()
            }
            val done = imports.import(listOf(source), albumId = null).filterIsInstance<ImportEvent.Finished>().first()
            done.summary.addedIds.forEach { items.setTakenAt(it, like.displayTime) }
            // The same picture saved twice is already there.
            done.summary.added + done.summary.alreadyInVault > 0
        } catch (e: java.io.IOException) {
            false
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val QUALITY = 95
    }
}
