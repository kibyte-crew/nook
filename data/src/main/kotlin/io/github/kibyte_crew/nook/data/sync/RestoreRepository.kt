package io.github.kibyte_crew.nook.data.sync

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFile
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveRefusal
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/** What a restore would bring back. */
data class FoundBackup(val phone: String?, val copiedAt: Long)

/** [missing] is how many items the database listed but Drive no longer has. */
data class RestoreReport(val restored: Int, val missing: Int)

class RestoreFailure(val why: Why) : Exception(why.name) {
    enum class Why { OFFLINE, SIGN_IN, NOTHING_FOUND, NEWER_APP, DAMAGED, NOT_EMPTY, OTHER }
}

private typealias Rows = List<ContentValues>

private data class Library(
    val items: Rows,
    val albums: Rows,
    val albumItems: Rows,
    val packs: Rows,
    val packEntries: Rows,
    val missing: Int
)

/**
 * Brings a backup onto an empty vault: the database and the thumbnails. Full files stay in Drive
 * until opened. Everything is fetched before anything here changes, so a failed try can simply be
 * repeated.
 */
@Singleton
class RestoreRepository @Inject constructor(
    private val db: NookDatabase,
    private val dao: BackupDao,
    private val drive: DriveFiles,
    private val auth: DriveAuth,
    private val claim: DeviceClaim,
    private val files: VaultFiles,
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    suspend fun look(email: String): FoundBackup = withDrive(email) { token ->
        requireEmpty()
        val newest = drive.snapshots(token).firstOrNull() ?: fail(RestoreFailure.Why.NOTHING_FOUND)
        FoundBackup(claim.ownerLabel(token), timeOf(newest))
    }

    /** [onProgress] runs from 0 to 1. */
    suspend fun restore(email: String, onProgress: (Float) -> Unit): RestoreReport = withDrive(email) { token ->
        requireEmpty()
        val dir = File(files.shareDir.parentFile, "restore")
        try {
            withContext(dispatchers.io) {
                dir.deleteRecursively()
                dir.mkdirs()
            }
            val snapshot = newestReadable(token, dir)
            onProgress(DATABASE_DONE)
            val inDrive = drive.listAll(token)
            val library = withContext(dispatchers.io) { read(snapshot, inDrive) }
            thumbnails(token, dir, inDrive, library) { onProgress(DATABASE_DONE + it * (1 - DATABASE_DONE)) }
            // The other phone stops backing up from here on.
            claim.takeOver(token)
            withContext(dispatchers.io) { write(library) }
            settings.setBackupAccount(email)
            settings.setBackedUpAccount(email)
            settings.setOwnsBackup(true)
            settings.forgetLibraryCopy()
            settings.setBackupEnabled(true)
            logger.i(TAG, "Restored ${library.items.size} records, ${library.missing} missing")
            RestoreReport(library.items.count { it.getAsString("lifecycle") != "PURGED" }, library.missing)
        } finally {
            withContext(dispatchers.io) { dir.deleteRecursively() }
        }
    }

    private fun fail(why: RestoreFailure.Why): Nothing = throw RestoreFailure(why)

    private suspend fun <T> withDrive(email: String, work: suspend (token: String) -> T): T {
        val token = when (val grant = auth.authorize(email)) {
            is DriveGrant.Granted -> grant.token
            is DriveGrant.NeedsConsent -> fail(RestoreFailure.Why.SIGN_IN)
            is DriveGrant.Failed -> fail(
                if (grant.offline) RestoreFailure.Why.OFFLINE else RestoreFailure.Why.OTHER
            )
        }
        return try {
            work(token)
        } catch (e: DriveRefusal) {
            logger.w(TAG, "Restore refused, code ${e.code}")
            if (e.reason == DriveRefusal.Reason.UNAUTHORIZED) auth.discard(token)
            fail(RestoreFailure.Why.OTHER)
        } catch (e: IOException) {
            logger.w(TAG, "Restore interrupted", e)
            fail(RestoreFailure.Why.OFFLINE)
        } catch (e: SQLiteException) {
            logger.w(TAG, "Restore couldn't use the database", e)
            fail(RestoreFailure.Why.DAMAGED)
        }
    }

    private suspend fun requireEmpty() {
        if (dao.countEverything() > 0) fail(RestoreFailure.Why.NOT_EMPTY)
    }

    private fun timeOf(snapshot: DriveFile): Long =
        snapshot.name.removePrefix("db_").substringBefore('.').toLongOrNull() ?: 0

    /** The newest copy that opens; an older one if the newest is damaged. */
    private suspend fun newestReadable(token: String, dir: File): File {
        val snapshots = drive.snapshots(token)
        if (snapshots.isEmpty()) fail(RestoreFailure.Why.NOTHING_FOUND)
        val ours = withContext(dispatchers.io) { db.openHelper.readableDatabase.version }
        for (snapshot in snapshots) {
            val packed = File(dir, snapshot.name)
            drive.download(token, snapshot.id, packed)
            val version = withContext(dispatchers.io) { unpack(packed, File(dir, "library.db")) }
            if (version != null) {
                if (version > ours) fail(RestoreFailure.Why.NEWER_APP)
                return File(dir, "library.db")
            }
        }
        fail(RestoreFailure.Why.DAMAGED)
    }

    /** The database's version, or null if it can't be read. */
    private fun unpack(packed: File, target: File): Int? = try {
        GZIPInputStream(packed.inputStream()).use { input -> target.outputStream().use { input.copyTo(it) } }
        open(target).use { it.version.takeIf { version -> version > 0 } }
    } catch (_: IOException) {
        null
    } catch (_: SQLiteException) {
        null
    }

    private fun open(file: File): SQLiteDatabase {
        val flags = SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        return SQLiteDatabase.openDatabase(file.absolutePath, null, flags)
    }

    /** Reads the copy, keeping what Drive still has and marking it as being only there. */
    private fun read(snapshot: File, inDrive: List<DriveFile>): Library = open(snapshot).use { source ->
        val byId = inDrive.associateBy { it.id }
        val byName = inDrive.associateBy { it.name }
        var missing = 0
        val items = rows(source, "items").filter { item ->
            // Never in a copy, but made sure of.
            if (item.getAsInteger("decoy") == 1) return@filter false
            item.put("residency", "THUMB_ONLY")
            item.putNull("nextAttemptAt")
            item.putNull("lastError")
            item.put("attemptCount", 0)
            if (item.getAsString("lifecycle") == "PURGED") return@filter true
            val ext = item.getAsString("mediaExt")
            val file = byId[item.getAsString("driveMediaFileId")] ?: byName["m_${item.getAsString("id")}.$ext"]
            if (file == null) {
                missing++
                return@filter false
            }
            adopt(item, file)
            true
        }
        val itemIds = items.map { it.getAsString("id") }.toSet()
        val albums = rows(source, "albums").filter { it.getAsInteger("decoy") != 1 }
        albums.forEach { if (it.getAsString("coverItemId") !in itemIds) it.putNull("coverItemId") }
        val albumIds = albums.map { it.getAsString("id") }.toSet()
        val packs = rows(source, "thumb_packs").filter { it.getAsString("state") == "UPLOADED" }
        val packIds = packs.map { it.getAsString("id") }.toSet()
        Library(
            items,
            albums,
            rows(source, "album_items").filter {
                it.getAsString("albumId") in albumIds && it.getAsString("itemId") in itemIds
            },
            packs,
            rows(source, "thumb_pack_entries").filter {
                it.getAsString("packId") in packIds && it.getAsString("itemId") in itemIds
            },
            missing
        )
    }

    /** Makes the record match the file Drive actually holds, which may be from before compression. */
    private fun adopt(item: ContentValues, file: DriveFile) {
        item.put("driveMediaFileId", file.id)
        item.put("backupState", "BACKED_UP")
        val md5 = file.md5Checksum
        if (md5 != null && !md5.equals(item.getAsString("mediaMd5"), ignoreCase = true)) {
            item.put("mediaMd5", md5)
            file.size?.toLongOrNull()?.let { item.put("mediaSizeBytes", it) }
            item.put("mediaExt", file.name.substringAfterLast('.'))
        }
        // Nothing here is left to compress without the file.
        if (item.getAsString("processingState") !in setOf("DONE", "KEPT_AS_IS")) {
            item.put("processingState", "KEPT_AS_IS")
        }
    }

    private fun rows(source: SQLiteDatabase, table: String): Rows =
        source.rawQuery("SELECT * FROM $table", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(valuesOf(cursor))
            }
        }

    private fun valuesOf(cursor: Cursor): ContentValues = ContentValues().apply {
        for (column in 0 until cursor.columnCount) {
            val name = cursor.getColumnName(column)
            when (cursor.getType(column)) {
                Cursor.FIELD_TYPE_NULL -> putNull(name)
                Cursor.FIELD_TYPE_INTEGER -> put(name, cursor.getLong(column))
                Cursor.FIELD_TYPE_FLOAT -> put(name, cursor.getDouble(column))
                Cursor.FIELD_TYPE_BLOB -> put(name, cursor.getBlob(column))
                else -> put(name, cursor.getString(column))
            }
        }
    }

    private suspend fun thumbnails(
        token: String,
        dir: File,
        inDrive: List<DriveFile>,
        library: Library,
        onProgress: (Float) -> Unit
    ) {
        val wanted = library.items.filter { it.getAsString("lifecycle") != "PURGED" }.map { it.getAsString("id") }
        val packs = inDrive.filter { it.name.startsWith("t_") && it.name.endsWith(".zip") }
        packs.forEachIndexed { index, pack ->
            val zip = File(dir, "pack.zip")
            drive.download(token, pack.id, zip)
            withContext(dispatchers.io) { extract(zip, wanted) }
            onProgress((index + 1f) / packs.size)
        }
    }

    /** Only entries named after an item being restored are written, so none can go astray. */
    private fun extract(pack: File, itemIds: List<String>) {
        files.thumbsDir.mkdirs()
        ZipFile(pack).use { zip ->
            itemIds.forEach { id ->
                val entry = zip.getEntry("$id.webp") ?: return@forEach
                zip.getInputStream(entry).use { input ->
                    files.thumbFile(ItemId(id)).outputStream().use { input.copyTo(it) }
                }
            }
        }
    }

    private fun write(library: Library) {
        db.runInTransaction {
            // Items first: the others refer to them.
            insert("items", library.items)
            insert("albums", library.albums)
            insert("album_items", library.albumItems)
            insert("thumb_packs", library.packs)
            insert("thumb_pack_entries", library.packEntries)
        }
    }

    private fun insert(table: String, rows: Rows) {
        val live = db.openHelper.writableDatabase
        // A copy made by an older Nook has fewer columns; the rest take their defaults.
        val columns = live.query("PRAGMA table_info(`$table`)").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
            }
        }
        rows.forEach { row ->
            row.keySet().filter { it !in columns }.forEach(row::remove)
            live.insert(table, SQLiteDatabase.CONFLICT_ABORT, row)
        }
    }

    private companion object {
        const val TAG = "NookDrive"
        const val DATABASE_DONE = 0.2f
    }
}
