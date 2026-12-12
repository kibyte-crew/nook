package io.github.kibyte_crew.nook.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Not in any locked album. */
private const val UNLOCKED_ONLY = """NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
    WHERE li.itemId = items.id AND la.locked = 1)"""

/** Not in a locked album, other than those opened this time. */
private const val NOT_HIDDEN = """NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
    WHERE li.itemId = items.id AND la.locked = 1 AND la.id NOT IN (:open))"""

/** Thin row used by grids: only what a thumbnail cell needs (no SELECT * in hot paths). */
data class GridItemRow(
    val id: String,
    val kind: io.github.kibyte_crew.nook.data.model.ItemKind,
    val durationMs: Long?,
    val processingState: io.github.kibyte_crew.nook.data.model.ProcessingState,
    val backupState: io.github.kibyte_crew.nook.data.model.BackupState,
    val residency: io.github.kibyte_crew.nook.data.model.Residency,
    val mediaSizeBytes: Long,
    val trashedAt: Long?,
    val takenAt: Long
)

data class AlbumSummaryRow(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val sortOrder: Int,
    val coverItemId: String?,
    val locked: Boolean,
    /** The chosen cover, if it is still in the album. */
    val chosenCover: String?,
    val itemCount: Int,
    /** The four most recently added active items, newest first. */
    val recent0: String?,
    val recent1: String?,
    val recent2: String?,
    val recent3: String?
)

data class LifecycleMatch(val id: String, val lifecycle: io.github.kibyte_crew.nook.data.model.Lifecycle)

data class SavingsRow(val count: Int, val beforeBytes: Long, val afterBytes: Long)

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: ItemEntity)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: String): ItemEntity?

    @Query("SELECT * FROM items WHERE id = :id")
    fun observe(id: String): Flow<ItemEntity?>

    /** How many of [ids] have no full copy on this phone. */
    @Query("SELECT COUNT(*) FROM items WHERE id IN (:ids) AND residency = 'THUMB_ONLY'")
    suspend fun countOnlyInDrive(ids: List<String>): Int

    @Query("SELECT * FROM items WHERE id IN (:ids)")
    suspend fun getAll(ids: List<String>): List<ItemEntity>

    /** [sort] is a GallerySort name; a null [kind] means both photos and videos. */
    @Query(
        """
        SELECT id, kind, durationMs, processingState, backupState, residency, mediaSizeBytes, trashedAt,
          CASE :sort WHEN 'ADDED' THEN importedAt ELSE COALESCE(capturedAt, importedAt) END AS takenAt
        FROM items
        WHERE lifecycle = 'ACTIVE' AND decoy = :decoy AND (:kind IS NULL OR kind = :kind)
          AND (:favorites = 0 OR favorite = 1) AND $UNLOCKED_ONLY
          AND (:unsorted = 0 OR NOT EXISTS (SELECT 1 FROM album_items ai WHERE ai.itemId = items.id))
        ORDER BY CASE :sort WHEN 'SIZE' THEN mediaSizeBytes WHEN 'ADDED' THEN importedAt
          ELSE COALESCE(capturedAt, importedAt) END DESC, importedAt DESC
        """
    )
    fun observeActive(
        sort: String,
        kind: String?,
        favorites: Boolean,
        unsorted: Boolean,
        decoy: Boolean
    ): Flow<List<GridItemRow>>

    /** Ordered ids for the viewer pager; same order as [observeActive]. */
    @Query(
        """
        SELECT id FROM items
        WHERE lifecycle = 'ACTIVE' AND decoy = :decoy AND (:kind IS NULL OR kind = :kind)
          AND (:favorites = 0 OR favorite = 1) AND $UNLOCKED_ONLY
          AND (:unsorted = 0 OR NOT EXISTS (SELECT 1 FROM album_items ai WHERE ai.itemId = items.id))
        ORDER BY CASE :sort WHEN 'SIZE' THEN mediaSizeBytes WHEN 'ADDED' THEN importedAt
          ELSE COALESCE(capturedAt, importedAt) END DESC, importedAt DESC
        """
    )
    fun observeActiveIds(
        sort: String,
        kind: String?,
        favorites: Boolean,
        unsorted: Boolean,
        decoy: Boolean
    ): Flow<List<String>>

    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE lifecycle = 'ACTIVE' AND decoy = :decoy AND (:kind IS NULL OR kind = :kind)
          AND (:favorites = 0 OR favorite = 1) AND $UNLOCKED_ONLY
          AND (:unsorted = 0 OR NOT EXISTS (SELECT 1 FROM album_items ai WHERE ai.itemId = items.id))
        """
    )
    fun observeActiveCountOfKind(kind: String?, favorites: Boolean, unsorted: Boolean, decoy: Boolean): Flow<Int>

    @Query(
        """
        SELECT id, kind, durationMs, processingState, backupState, residency, mediaSizeBytes, trashedAt,
          COALESCE(capturedAt, importedAt) AS takenAt FROM items
        WHERE lifecycle = 'TRASHED' AND decoy = :decoy AND $NOT_HIDDEN
        ORDER BY CASE WHEN :oldestFirst THEN trashedAt END ASC, trashedAt DESC
        """
    )
    fun observeTrashed(decoy: Boolean, open: List<String>, oldestFirst: Boolean): Flow<List<GridItemRow>>

    /** Same order as [observeTrashed]. */
    @Query(
        """
        SELECT id FROM items WHERE lifecycle = 'TRASHED' AND decoy = :decoy AND $NOT_HIDDEN
        ORDER BY CASE WHEN :oldestFirst THEN trashedAt END ASC, trashedAt DESC
        """
    )
    fun observeTrashedIds(decoy: Boolean, open: List<String>, oldestFirst: Boolean): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM items WHERE lifecycle = 'TRASHED' AND decoy = :decoy AND $NOT_HIDDEN")
    fun observeTrashedCount(decoy: Boolean, open: List<String>): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE lifecycle = 'ACTIVE' AND decoy = :decoy AND $UNLOCKED_ONLY")
    fun observeActiveCount(decoy: Boolean): Flow<Int>

    /** The duplicate check ignores PURGED tombstones. */
    @Query(
        """
        SELECT id, lifecycle FROM items
        WHERE sourceSha256 = :sha256 AND lifecycle != 'PURGED' AND decoy = :decoy LIMIT 1
        """
    )
    suspend fun findLiveBySha256(sha256: String, decoy: Boolean): LifecycleMatch?

    @Query("UPDATE items SET favorite = :favorite, updatedAt = :now WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, now: Long)

    @Query(
        """
        UPDATE items
        SET lifecycle = 'TRASHED', trashedAt = :now, updatedAt = :now
        WHERE id IN (:ids) AND lifecycle = 'ACTIVE'
        """
    )
    suspend fun trash(ids: List<String>, now: Long): Int

    @Query(
        """
        UPDATE items
        SET lifecycle = 'ACTIVE', trashedAt = NULL, updatedAt = :now
        WHERE id IN (:ids) AND lifecycle = 'TRASHED'
        """
    )
    suspend fun restore(ids: List<String>, now: Long): Int

    /** Local-only permanent delete: tombstone row, no local file (residency THUMB_ONLY per invariants). */
    @Query(
        """
        UPDATE items SET lifecycle = 'PURGED', residency = 'THUMB_ONLY', updatedAt = :now
        WHERE id IN (:ids) AND lifecycle = 'TRASHED'
        """
    )
    suspend fun markPurged(ids: List<String>, now: Long): Int

    @Query("SELECT * FROM items WHERE lifecycle = 'TRASHED' AND trashedAt <= :cutoffMs")
    suspend fun getPurgeCandidates(cutoffMs: Long): List<ItemEntity>

    @Query(
        """
        SELECT * FROM items
        WHERE processingState IN ('DONE', 'KEPT_AS_IS')
          AND backupState IN ('QUEUED', 'FAILED')
          AND lifecycle = 'ACTIVE'
          AND (nextAttemptAt IS NULL OR nextAttemptAt <= :nowMs)
        ORDER BY nextAttemptAt ASC
        LIMIT :limit
        """
    )
    suspend fun getUploadQueue(nowMs: Long, limit: Int): List<ItemEntity>

    @Query(
        """
        SELECT * FROM items
        WHERE processingState = 'PENDING' AND lifecycle = 'ACTIVE' AND (:videos OR kind = 'PHOTO')
        ORDER BY kind ASC, importedAt ASC LIMIT :limit
        """
    )
    suspend fun getProcessingQueue(limit: Int, videos: Boolean = true): List<ItemEntity>

    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE processingState IN ('PENDING', 'PROCESSING') AND lifecycle = 'ACTIVE'
        """
    )
    fun observeUnprocessedCount(): Flow<Int>

    /** Anything still marked as processing when a run starts was interrupted. */
    @Query("UPDATE items SET processingState = 'PENDING' WHERE processingState = 'PROCESSING'")
    suspend fun requeueInterrupted()

    @Query(
        """
        UPDATE items SET processingState = 'PROCESSING', attemptCount = attemptCount + 1, updatedAt = :now
        WHERE id = :id
        """
    )
    suspend fun startProcessing(id: String, now: Long)

    @Query(
        """
        UPDATE items SET processingState = 'PENDING', attemptCount = attemptCount - 1, updatedAt = :now
        WHERE id = :id
        """
    )
    suspend fun postponeProcessing(id: String, now: Long)

    @Query("UPDATE items SET processingState = 'KEPT_AS_IS', attemptCount = 0, updatedAt = :now WHERE id = :id")
    suspend fun keepAsIs(id: String, now: Long)

    /** Returns 0 if the item has been permanently deleted in the meantime. */
    @Query(
        """
        UPDATE items SET processingState = 'DONE', mediaExt = :ext, mediaSizeBytes = :size, mediaMd5 = :md5,
          width = :width, height = :height, hasKeptOriginal = :kept, originalExt = :originalExt,
          originalSizeBytes = :originalSize, originalMd5 = :originalMd5, updatedAt = :now,
          backupState = 'NOT_BACKED_UP', nextAttemptAt = NULL, attemptCount = 0
        WHERE id = :id AND lifecycle != 'PURGED'
        """
    )
    suspend fun finishProcessing(
        id: String,
        ext: String,
        size: Long,
        md5: String,
        width: Int,
        height: Int,
        kept: Boolean,
        originalExt: String?,
        originalSize: Long?,
        originalMd5: String?,
        now: Long
    ): Int

    @Query(
        """
        SELECT * FROM items
        WHERE backupState = 'BACKED_UP' AND residency = 'LOCAL_FULL' AND lifecycle = 'ACTIVE'
        ORDER BY mediaSizeBytes DESC
        """
    )
    suspend fun getFreeUpSpaceCandidates(): List<ItemEntity>

    @Query("SELECT COUNT(*) FROM items WHERE backupState != 'BACKED_UP' AND lifecycle = 'ACTIVE' AND decoy = :decoy")
    fun observePendingBackupCount(decoy: Boolean): Flow<Int>

    /** The main vault only: asked from the lock screen. */
    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE backupState != 'BACKED_UP' AND lifecycle IN ('ACTIVE', 'TRASHED') AND decoy = 0
        """
    )
    suspend fun countNotBackedUp(): Int

    @Query("SELECT id FROM items")
    suspend fun getAllItemIds(): List<String>

    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE processingState IN ('PENDING', 'PROCESSING') AND lifecycle = 'ACTIVE' AND kind = :kind
          AND (:decoy IS NULL OR decoy = :decoy)
        """
    )
    fun observeUnprocessedCountOfKind(kind: String, decoy: Boolean?): Flow<Int>

    @Query(
        """
        SELECT id FROM items
        WHERE lifecycle = 'TRASHED' AND trashedAt < :before AND (:decoy IS NULL OR decoy = :decoy)
        """
    )
    suspend fun getTrashedBefore(before: Long, decoy: Boolean?): List<String>

    /** Queues items again that were added as they were, or left alone last time. */
    @Query(
        """
        UPDATE items SET processingState = 'PENDING', attemptCount = 0, updatedAt = :now
        WHERE id IN (:ids) AND processingState = 'KEPT_AS_IS' AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL'
        """
    )
    suspend fun requeueForCompression(ids: List<String>, now: Long): Int

    @Query("SELECT id FROM items WHERE processingState IN ('PENDING', 'PROCESSING') AND lifecycle = 'ACTIVE'")
    fun observeUnprocessedIds(): Flow<List<String>>

    /** Sizes before and after, over everything that was compressed and whose original wasn't kept. */
    @Query(
        """
        SELECT COUNT(*) AS count, COALESCE(SUM(originalSizeBytes), 0) AS beforeBytes,
          COALESCE(SUM(mediaSizeBytes), 0) AS afterBytes FROM items
        WHERE processingState = 'DONE' AND hasKeptOriginal = 0 AND originalSizeBytes IS NOT NULL
          AND lifecycle IN ('ACTIVE', 'TRASHED') AND decoy = :decoy
        """
    )
    fun observeSavings(decoy: Boolean): Flow<SavingsRow>

    @Query(
        """
        SELECT COALESCE(SUM(mediaSizeBytes + CASE WHEN hasKeptOriginal THEN originalSizeBytes ELSE 0 END), 0)
        FROM items
        WHERE residency = 'LOCAL_FULL'
          AND lifecycle IN ('ACTIVE', 'TRASHED') AND decoy = :decoy
        """
    )
    fun observeLocalMediaBytes(decoy: Boolean): Flow<Long>
}

@Dao
interface AlbumDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(album: AlbumEntity)

    @Query("SELECT * FROM albums WHERE id = :id")
    fun observe(id: String): Flow<AlbumEntity?>

    @Query("UPDATE albums SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE albums SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: String, now: Long)

    /**
     * Album list with active-item count and the most recently added active items as the preview.
     */
    @Query(
        """
        SELECT a.id, a.name, a.createdAt, a.updatedAt, a.sortOrder, a.coverItemId, a.locked,
          (SELECT ai.itemId FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND ai.itemId = a.coverItemId AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)) AS chosenCover,
          (SELECT COUNT(*) FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)) AS itemCount,
          (SELECT ai.itemId FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)
             ORDER BY ai.addedAt DESC, ai.itemId LIMIT 1 OFFSET 0) AS recent0,
          (SELECT ai.itemId FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)
             ORDER BY ai.addedAt DESC, ai.itemId LIMIT 1 OFFSET 1) AS recent1,
          (SELECT ai.itemId FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)
             ORDER BY ai.addedAt DESC, ai.itemId LIMIT 1 OFFSET 2) AS recent2,
          (SELECT ai.itemId FROM album_items ai JOIN items i ON i.id = ai.itemId
             WHERE ai.albumId = a.id AND i.lifecycle = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != a.id)
             ORDER BY ai.addedAt DESC, ai.itemId LIMIT 1 OFFSET 3) AS recent3
        FROM albums a
        WHERE a.decoy = :decoy
        ORDER BY a.sortOrder, a.updatedAt DESC
        """
    )
    fun observeSummaries(decoy: Boolean): Flow<List<AlbumSummaryRow>>

    @Query("UPDATE albums SET coverItemId = :itemId WHERE id = :id")
    suspend fun setCover(id: String, itemId: String?)

    @Query("UPDATE albums SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: String, order: Int)

    @Query("UPDATE albums SET locked = :locked WHERE id = :id")
    suspend fun setLocked(id: String, locked: Boolean)

    /** Insert ignores pairs that already exist (no duplicate additions). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItems(rows: List<AlbumItemEntity>): List<Long>

    @Query("DELETE FROM album_items WHERE albumId = :albumId AND itemId IN (:itemIds)")
    suspend fun removeItems(albumId: String, itemIds: List<String>): Int

    @Query(
        """
        SELECT i.id, i.kind, i.durationMs, i.processingState, i.backupState, i.residency, i.mediaSizeBytes, i.trashedAt,
          COALESCE(i.capturedAt, i.importedAt) AS takenAt
        FROM items i JOIN album_items ai ON i.id = ai.itemId
        WHERE ai.albumId = :albumId AND i.lifecycle = 'ACTIVE'
        AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != :albumId)
        ORDER BY CASE :sort WHEN 'SIZE' THEN i.mediaSizeBytes WHEN 'ADDED' THEN ai.addedAt END DESC,
          CASE :sort WHEN 'OLDEST' THEN COALESCE(i.capturedAt, i.importedAt) END ASC,
          COALESCE(i.capturedAt, i.importedAt) DESC, i.importedAt DESC
        """
    )
    fun observeAlbumItems(albumId: String, sort: String): Flow<List<GridItemRow>>

    @Query(
        """
        SELECT i.id FROM items i JOIN album_items ai ON i.id = ai.itemId
        WHERE ai.albumId = :albumId AND i.lifecycle = 'ACTIVE'
        AND NOT EXISTS (SELECT 1 FROM album_items li JOIN albums la ON la.id = li.albumId
            WHERE li.itemId = i.id AND la.locked = 1 AND la.id != :albumId)
        ORDER BY CASE :sort WHEN 'SIZE' THEN i.mediaSizeBytes WHEN 'ADDED' THEN ai.addedAt END DESC,
          CASE :sort WHEN 'OLDEST' THEN COALESCE(i.capturedAt, i.importedAt) END ASC,
          COALESCE(i.capturedAt, i.importedAt) DESC, i.importedAt DESC
        """
    )
    fun observeAlbumItemIds(albumId: String, sort: String): Flow<List<String>>

    @Query("SELECT albumId FROM album_items WHERE itemId = :itemId")
    fun observeAlbumIdsContaining(itemId: String): Flow<List<String>>
}

data class AlbumLink(val albumName: String, val itemId: String)

/** What backing up reads and writes. The decoy vault is left out of every query here. */
@Dao
interface BackupDao {
    /** The three newest backed-up items shown in the plain vault, newest first. */
    @Query(
        """
        SELECT id FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND backupState = 'BACKED_UP' AND $UNLOCKED_ONLY
        ORDER BY COALESCE(capturedAt, importedAt) DESC, importedAt DESC LIMIT 3
        """
    )
    fun observeNewestBackedUp(): Flow<List<String>>

    @Query(
        """
        SELECT * FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL'
          AND processingState IN ('DONE', 'KEPT_AS_IS') AND backupState != 'BACKED_UP'
          AND (nextAttemptAt IS NULL OR nextAttemptAt <= :now)
          AND (backupState != 'FAILED' OR attemptCount < :maxAttempts)
        ORDER BY importedAt LIMIT 1
        """
    )
    suspend fun next(now: Long, maxAttempts: Int): ItemEntity?

    /** How many could be uploaded now or once compressed. */
    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL'
          AND processingState IN ('DONE', 'KEPT_AS_IS') AND backupState != 'BACKED_UP'
        """
    )
    fun observeWaiting(): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE decoy = 0 AND lifecycle = 'ACTIVE'")
    fun observeTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND backupState = 'BACKED_UP'")
    fun observeBackedUp(): Flow<Int>

    /** Returns 0 if the file was replaced while it was uploading. */
    @Query(
        """
        UPDATE items SET backupState = 'BACKED_UP', driveMediaFileId = :mediaId, driveOriginalFileId = :originalId,
          attemptCount = 0, nextAttemptAt = NULL, lastError = NULL
        WHERE id = :id AND mediaMd5 = :md5
        """
    )
    suspend fun markBackedUp(id: String, md5: String, mediaId: String, originalId: String?): Int

    @Query(
        """
        UPDATE items SET backupState = 'FAILED', attemptCount = attemptCount + 1, nextAttemptAt = :nextAttemptAt,
          lastError = :reason
        WHERE id = :id
        """
    )
    suspend fun markFailed(id: String, reason: String, nextAttemptAt: Long)

    /** Asked for by hand: don't wait out the pauses between tries. */
    @Query(
        """
        UPDATE items SET backupState = 'NOT_BACKED_UP', attemptCount = 0, nextAttemptAt = NULL
        WHERE backupState = 'FAILED' AND decoy = 0
        """
    )
    suspend fun retryFailed()

    /**
     * What could leave this phone: backed up, checksummed, in the real vault, with no separate
     * kept original, and a thumbnail to show in its place.
     */
    @Query(
        """
        SELECT * FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL' AND backupState = 'BACKED_UP'
          AND driveMediaFileId IS NOT NULL AND originalExt IS NULL AND hasKeptOriginal = 0
        """
    )
    suspend fun freeable(): List<ItemEntity>

    @Query(
        """
        SELECT COUNT(*) FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL' AND backupState = 'BACKED_UP'
          AND driveMediaFileId IS NOT NULL AND originalExt IS NULL AND hasKeptOriginal = 0
        """
    )
    fun observeFreeableCount(): Flow<Int>

    @Query(
        """
        SELECT COALESCE(SUM(mediaSizeBytes), 0) FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' AND residency = 'LOCAL_FULL' AND backupState = 'BACKED_UP'
          AND driveMediaFileId IS NOT NULL AND originalExt IS NULL AND hasKeptOriginal = 0
        """
    )
    fun observeFreeableBytes(): Flow<Long>

    /** Returns 0 if the item changed since it was checked; nothing is then freed. */
    @Query(
        """
        UPDATE items SET residency = 'THUMB_ONLY'
        WHERE id = :id AND mediaMd5 = :md5 AND backupState = 'BACKED_UP' AND residency = 'LOCAL_FULL'
          AND lifecycle = 'ACTIVE'
        """
    )
    suspend fun markFreed(id: String, md5: String): Int

    @Query(
        """
        SELECT * FROM items WHERE decoy = 0 AND lifecycle = 'ACTIVE'
        ORDER BY COALESCE(capturedAt, importedAt)
        """
    )
    suspend fun exportAll(): List<ItemEntity>

    @Query(
        """
        SELECT DISTINCT i.* FROM items i JOIN album_items l ON l.itemId = i.id
        WHERE l.albumId IN (:albums) AND i.decoy = 0 AND i.lifecycle = 'ACTIVE'
        ORDER BY COALESCE(i.capturedAt, i.importedAt)
        """
    )
    suspend fun exportInAlbums(albums: List<String>): List<ItemEntity>

    @Query(
        """
        SELECT a.name AS albumName, l.itemId AS itemId FROM albums a JOIN album_items l ON l.albumId = a.id
        WHERE a.decoy = 0 ORDER BY a.sortOrder, l.addedAt
        """
    )
    suspend fun exportLinks(): List<AlbumLink>

    /** Every Drive file an item of this library points to. */
    @Query(
        """
        SELECT driveMediaFileId FROM items WHERE driveMediaFileId IS NOT NULL
        UNION
        SELECT driveOriginalFileId FROM items WHERE driveOriginalFileId IS NOT NULL
        """
    )
    suspend fun driveFileIdsInUse(): List<String>

    @Query(
        """
        UPDATE items SET backupState = 'NOT_BACKED_UP', attemptCount = 0, nextAttemptAt = NULL
        WHERE id = :id AND backupState = 'FAILED' AND decoy = 0
        """
    )
    suspend fun retryOne(id: String)

    /** For a different account, whose Drive has none of it. */
    @Query(
        """
        UPDATE items SET backupState = 'NOT_BACKED_UP', driveMediaFileId = NULL, driveOriginalFileId = NULL,
          nextAttemptAt = NULL
        WHERE decoy = 0 AND residency = 'LOCAL_FULL'
        """
    )
    suspend fun forgetUploads()

    @Query("DELETE FROM upload_sessions")
    suspend fun forgetSessions()

    /** Items whose full file isn't kept on this phone. */
    @Query("SELECT COUNT(*) FROM items WHERE decoy = 0 AND residency = 'THUMB_ONLY' AND lifecycle != 'PURGED'")
    fun observeOnlyInDrive(): Flow<Int>

    @Query("SELECT (SELECT COUNT(*) FROM items) + (SELECT COUNT(*) FROM albums)")
    suspend fun countEverything(): Int

    @Query("DELETE FROM thumb_packs")
    suspend fun forgetPacks()

    /** Permanently deleted here, with copies still in Drive. */
    @Query(
        """
        SELECT * FROM items
        WHERE decoy = 0 AND lifecycle = 'PURGED' AND (driveMediaFileId IS NOT NULL OR driveOriginalFileId IS NOT NULL)
        """
    )
    suspend fun removals(): List<ItemEntity>

    @Query("UPDATE items SET driveMediaFileId = NULL, driveOriginalFileId = NULL WHERE id = :id")
    suspend fun forgetCopies(id: String)

    @Query("DELETE FROM upload_sessions WHERE itemId = :id")
    suspend fun forgetSessionsOf(id: String)

    /** Backed up but in no thumbnail pack yet. */
    @Query(
        """
        SELECT id FROM items
        WHERE decoy = 0 AND lifecycle != 'PURGED' AND backupState = 'BACKED_UP' AND id NOT IN (
          SELECT e.itemId FROM thumb_pack_entries e JOIN thumb_packs p ON p.id = e.packId WHERE p.state = 'UPLOADED'
        )
        ORDER BY importedAt
        """
    )
    suspend fun unpacked(): List<String>

    /** Packs still holding the thumbnail of something permanently deleted. */
    @Query(
        """
        SELECT DISTINCT p.id FROM thumb_packs p
        JOIN thumb_pack_entries e ON e.packId = p.id
        JOIN items i ON i.id = e.itemId
        WHERE p.state = 'UPLOADED' AND i.lifecycle = 'PURGED'
        """
    )
    suspend fun stalePacks(): List<String>

    @Query("SELECT id FROM thumb_packs WHERE state = 'UPLOADED' AND entryCount < :below ORDER BY entryCount LIMIT 1")
    suspend fun smallPack(below: Int): String?

    @Query(
        """
        SELECT e.itemId FROM thumb_pack_entries e JOIN items i ON i.id = e.itemId
        WHERE e.packId IN (:packIds) AND i.lifecycle != 'PURGED'
        """
    )
    suspend fun membersOf(packIds: List<String>): List<String>

    @Query("UPDATE thumb_packs SET state = 'SUPERSEDED' WHERE id IN (:packIds)")
    suspend fun supersede(packIds: List<String>)

    @Query("SELECT * FROM thumb_packs WHERE state = 'SUPERSEDED'")
    suspend fun superseded(): List<ThumbPackEntity>

    @Query("DELETE FROM thumb_packs WHERE id = :id")
    suspend fun deletePack(id: String)
}

@Dao
interface UploadSessionDao {
    @Upsert
    suspend fun upsert(session: UploadSessionEntity)

    @Query("SELECT * FROM upload_sessions WHERE itemId = :itemId AND fileRole = :fileRole")
    suspend fun get(itemId: String, fileRole: String): UploadSessionEntity?

    @Query("DELETE FROM upload_sessions WHERE itemId = :itemId AND fileRole = :fileRole")
    suspend fun delete(itemId: String, fileRole: String)
}

@Dao
interface ThumbPackDao {
    @Upsert
    suspend fun upsert(pack: ThumbPackEntity)

    @Upsert
    suspend fun upsertEntries(entries: List<ThumbPackEntryEntity>)

    @Query("SELECT * FROM thumb_packs WHERE state = :state")
    suspend fun byState(state: String): List<ThumbPackEntity>
}

@Dao
interface RemoteCacheDao {
    @Upsert
    suspend fun upsert(entry: RemoteCacheEntryEntity)

    @Query("SELECT * FROM remote_cache_entries ORDER BY lastAccessAt ASC")
    suspend fun oldestFirst(): List<RemoteCacheEntryEntity>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM remote_cache_entries")
    suspend fun totalBytes(): Long

    @Query("DELETE FROM remote_cache_entries WHERE itemId = :itemId")
    suspend fun delete(itemId: String)
}

@Dao
interface SyncMetaDao {
    @Upsert
    suspend fun put(entry: SyncMetaEntity)

    @Query("SELECT value FROM sync_meta WHERE `key` = :key")
    suspend fun get(key: String): String?
}
