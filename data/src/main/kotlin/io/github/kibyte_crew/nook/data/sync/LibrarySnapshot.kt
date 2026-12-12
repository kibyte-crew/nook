package io.github.kibyte_crew.nook.data.sync

import android.database.sqlite.SQLiteDatabase
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveLayout
import io.github.kibyte_crew.nook.data.drive.SnapshotDrive
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * A copy of the database in Drive: albums, favourites and what is known about each item. The
 * decoy vault is cut out of it before it leaves the phone. The newest few copies are kept.
 */
@Singleton
class LibrarySnapshot @Inject constructor(
    private val db: NookDatabase,
    private val drive: SnapshotDrive,
    private val settings: SettingsRepository,
    private val files: VaultFiles,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    /** Does not upload again if Drive already has the library as it is now. */
    suspend fun sync(token: String) {
        val dir = File(files.shareDir.parentFile, "snapshot")
        val copy = File(dir, "library.db")
        val packed = File(dir, "library.db.gz")
        // Before the copy is taken: only a reset the copy already reflects is finished by it.
        val purge = settings.facePurgeRequests()
        try {
            val fingerprint = withContext(dispatchers.io) {
                dir.deleteRecursively()
                dir.mkdirs()
                takeCopy(copy)
                files.computeSha256(copy)
            }
            if (fingerprint == settings.libraryCopy()) {
                logger.i(TAG, "Database unchanged")
                trim(token, purge)
                return
            }
            val md5 = withContext(dispatchers.io) {
                copy.inputStream().use { input -> GZIPOutputStream(packed.outputStream()).use { input.copyTo(it) } }
                files.computeMd5(packed)
            }
            val now = clock.nowMillis()
            val props = mapOf(
                DriveLayout.Props.ROLE to DriveLayout.ROLE_SNAPSHOT,
                DriveLayout.Props.SCHEMA to db.openHelper.readableDatabase.version.toString(),
                "timestamp" to "$now"
            )
            drive.upload(token, DriveLayout.snapshotName(now), "application/gzip", packed, md5, props)
            settings.setLibraryCopy(fingerprint, now)
            logger.i(TAG, "Database copied, ${packed.length()} bytes")
            trim(token, purge)
        } finally {
            withContext(dispatchers.io) { dir.deleteRecursively() }
        }
    }

    /** Only once the newest copy is the library as it is now. */
    private suspend fun trim(token: String, purge: Int) {
        // After face recognition was reset, the older copies still hold faces and names.
        val keep = if (purge > 0) 1 else DriveLayout.SNAPSHOTS_TO_KEEP
        drive.snapshots(token).drop(keep).forEach { drive.delete(token, it.id) }
        if (purge > 0) settings.finishFacePurge(purge)
    }

    private fun takeCopy(target: File) {
        db.openHelper.writableDatabase.execSQL("VACUUM INTO '${target.absolutePath}'")
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        SQLiteDatabase.openDatabase(target.absolutePath, null, flags).use { copy ->
            copy.disableWriteAheadLogging()
            STRIP.forEach(copy::execSQL)
            // Rewrites the file, so nothing removed lingers in unused pages.
            copy.execSQL("VACUUM")
        }
    }

    internal companion object {
        private const val TAG = "NookDrive"

        private const val DECOY_ITEMS = "(SELECT id FROM items WHERE decoy = 1)"
        private const val DECOY_ALBUMS = "(SELECT id FROM albums WHERE decoy = 1)"

        /** Foreign keys are off here, so everything that refers to a removed row is removed by hand. */
        val STRIP = listOf(
            "DELETE FROM album_items WHERE itemId IN $DECOY_ITEMS OR albumId IN $DECOY_ALBUMS",
            "DELETE FROM thumb_pack_entries WHERE itemId IN $DECOY_ITEMS",
            "DELETE FROM face_rejections WHERE faceId IN (SELECT id FROM faces WHERE itemId IN $DECOY_ITEMS)",
            "DELETE FROM faces WHERE itemId IN $DECOY_ITEMS",
            "DELETE FROM face_scans WHERE itemId IN $DECOY_ITEMS",
            "DELETE FROM people WHERE id NOT IN (SELECT personId FROM faces WHERE personId IS NOT NULL)",
            "DELETE FROM face_rejections WHERE personId NOT IN (SELECT id FROM people)",
            "UPDATE albums SET coverItemId = NULL WHERE coverItemId IN $DECOY_ITEMS",
            "DELETE FROM albums WHERE decoy = 1",
            "DELETE FROM items WHERE decoy = 1",
            // Of what was permanently deleted only the bare record stays.
            "UPDATE items SET sourceName = '', sourceUri = NULL, capturedAt = NULL, latitude = NULL, " +
                "longitude = NULL WHERE lifecycle = 'PURGED'",
            // Only meaningful on this phone; upload addresses are also secrets.
            "DELETE FROM upload_sessions",
            "DELETE FROM remote_cache_entries",
            "DELETE FROM sync_meta"
        )
    }
}
