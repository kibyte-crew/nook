package io.github.kibyte_crew.nook.data.sync

import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.ThumbPackDao
import io.github.kibyte_crew.nook.data.database.ThumbPackEntity
import io.github.kibyte_crew.nook.data.database.ThumbPackEntryEntity
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveLayout
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.PackId
import io.github.kibyte_crew.nook.data.model.ThumbPackState
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class PackedThumb(val itemId: String, val sizeBytes: Long, val removed: Boolean = false)

@Serializable
private data class PackIndex(
    val packId: String,
    val entryCount: Int,
    val entries: List<PackedThumb>,
    val schema: String
)

/**
 * Thumbnails go to Drive in uncompressed ZIPs, so that restoring needn't fetch them one by one.
 * A pack holding anything since permanently deleted is built again without it.
 */
@Singleton
class ThumbPacks @Inject constructor(
    private val db: NookDatabase,
    private val dao: BackupDao,
    private val packs: ThumbPackDao,
    private val drive: DriveFiles,
    private val files: VaultFiles,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    suspend fun sync(token: String) {
        val stale = dao.stalePacks()
        val new = dao.unpacked().filter { files.thumbFile(ItemId(it)).exists() }
        // A small pack is rebuilt along with new thumbnails, so packs don't pile up.
        val small = if (new.isEmpty()) null else dao.smallPack(SMALL_PACK)?.takeIf { it !in stale }
        val replaced = stale + listOfNotNull(small)
        val kept = if (replaced.isEmpty()) emptyList() else dao.membersOf(replaced)
        (kept + new).distinct()
            .filter { files.thumbFile(ItemId(it)).exists() }
            .chunked(PACK_SIZE)
            .forEach { send(token, it) }
        // Only once their replacements are in Drive.
        if (replaced.isNotEmpty()) dao.supersede(replaced)
        dao.superseded().forEach { old ->
            old.driveFileId?.let { drive.delete(token, it) }
            dao.deletePack(old.id)
            logger.i(TAG, "Removed an old thumbnail pack")
        }
    }

    private suspend fun send(token: String, itemIds: List<String>) {
        val id = UUID.randomUUID().toString()
        val zip = File(files.shareDir.parentFile, "pack_$id.zip")
        try {
            val md5 = withContext(dispatchers.io) {
                write(zip, id, itemIds)
                files.computeMd5(zip)
            }
            val props = mapOf(
                "packId" to id,
                "entryCount" to itemIds.size.toString(),
                DriveLayout.Props.SCHEMA to DriveLayout.APP_PROPERTIES_SCHEMA
            )
            val driveId = drive.upload(token, DriveLayout.thumbPackName(PackId(id)), "application/zip", zip, md5, props)
            db.withTransaction {
                packs.upsert(
                    ThumbPackEntity(id, driveId, itemIds.size, 0, ThumbPackState.UPLOADED, clock.nowMillis())
                )
                packs.upsertEntries(itemIds.map { ThumbPackEntryEntity(id, it, removed = false) })
            }
            logger.i(TAG, "Uploaded a pack of ${itemIds.size} thumbnails")
        } finally {
            zip.delete()
        }
    }

    private fun write(zip: File, packId: String, itemIds: List<String>) {
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            fun add(name: String, bytes: ByteArray) {
                val entry = ZipEntry(name)
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.crc = CRC32().apply { update(bytes) }.value
                out.putNextEntry(entry)
                out.write(bytes)
                out.closeEntry()
            }
            val entries = itemIds.map {
                val bytes = files.thumbFile(ItemId(it)).readBytes()
                add("$it.webp", bytes)
                PackedThumb(it, bytes.size.toLong())
            }
            val index = PackIndex(packId, entries.size, entries, DriveLayout.APP_PROPERTIES_SCHEMA)
            add("index.json", Json.encodeToString(PackIndex.serializer(), index).toByteArray())
        }
    }

    private companion object {
        const val TAG = "NookDrive"
        const val PACK_SIZE = 200
        const val SMALL_PACK = 50
    }
}
