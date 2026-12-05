package io.github.kibyte_crew.nook.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.data.model.ThumbPackState
import io.github.kibyte_crew.nook.data.model.UploadFileRole

// Enums are stored by name (Room's default converter).

@Entity(
    tableName = "items",
    indices = [
        Index(value = ["capturedAt", "importedAt"], name = "idx_items_capturedAt_importedAt"),
        Index(value = ["backupState", "nextAttemptAt"], name = "idx_items_backupState_nextAttemptAt"),
        Index(value = ["lifecycle", "trashedAt"], name = "idx_items_lifecycle_trashedAt"),
        Index(value = ["processingState"], name = "idx_items_processingState"),
        Index(value = ["residency"], name = "idx_items_residency"),
        // Non-unique on purpose: PURGED tombstones may share a hash with a re-import.
        Index(value = ["sourceSha256"], name = "idx_items_sourceSha256"),
        Index(value = ["driveMediaFileId"], name = "idx_items_driveMediaFileId")
    ]
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val kind: ItemKind,
    val mime: String,
    val sourceSha256: String,
    val sourceName: String,
    val sourceUri: String?,
    @ColumnInfo(defaultValue = "0") val sourceDeletable: Boolean,
    @ColumnInfo(defaultValue = "0") val originalDeletedFromPhone: Boolean,
    val capturedAt: Long?,
    val importedAt: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val latitude: Double?,
    val longitude: Double?,
    val mediaExt: String,
    val mediaSizeBytes: Long,
    val mediaMd5: String,
    @ColumnInfo(defaultValue = "0") val hasKeptOriginal: Boolean,
    val originalExt: String?,
    val originalSizeBytes: Long?,
    val originalMd5: String?,
    @ColumnInfo(defaultValue = "PENDING") val processingState: ProcessingState,
    @ColumnInfo(defaultValue = "NOT_BACKED_UP") val backupState: BackupState,
    @ColumnInfo(defaultValue = "LOCAL_FULL") val residency: Residency,
    @ColumnInfo(defaultValue = "ACTIVE") val lifecycle: Lifecycle,
    val trashedAt: Long?,
    val driveMediaFileId: String?,
    val driveOriginalFileId: String?,
    val lastError: String?,
    @ColumnInfo(defaultValue = "0") val attemptCount: Int,
    val nextAttemptAt: Long?,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    /** Belongs to the decoy vault, which the second PIN opens. */
    @ColumnInfo(defaultValue = "0") val decoy: Boolean = false
)

@Entity(
    tableName = "upload_sessions",
    primaryKeys = ["itemId", "fileRole"],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UploadSessionEntity(
    val itemId: String,
    val fileRole: UploadFileRole,
    val sessionUri: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val bytesConfirmed: Long,
    val totalBytes: Long
)

@Entity(
    tableName = "albums",
    indices = [Index(value = ["sortOrder"], name = "idx_albums_sortOrder"), Index("coverItemId")],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["coverItemId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class AlbumEntity(
    @PrimaryKey val id: String,
    val name: String,
    val coverItemId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int,
    /** Asks for the phone's lock to open; its items stay out of Pictures. */
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
    @ColumnInfo(defaultValue = "0") val decoy: Boolean = false
)

@Entity(
    tableName = "album_items",
    primaryKeys = ["albumId", "itemId"],
    indices = [
        Index(value = ["albumId", "addedAt"], name = "idx_album_items_albumId"),
        Index(value = ["itemId"], name = "idx_album_items_itemId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AlbumItemEntity(
    val albumId: String,
    val itemId: String,
    val addedAt: Long
)

@Entity(tableName = "thumb_packs", indices = [Index(value = ["state"], name = "idx_thumb_packs_state")])
data class ThumbPackEntity(
    @PrimaryKey val id: String,
    val driveFileId: String?,
    @ColumnInfo(defaultValue = "0") val entryCount: Int,
    @ColumnInfo(defaultValue = "0") val removedCount: Int,
    @ColumnInfo(defaultValue = "BUILDING") val state: ThumbPackState,
    val createdAt: Long
)

@Entity(
    tableName = "thumb_pack_entries",
    primaryKeys = ["packId", "itemId"],
    indices = [Index(value = ["itemId"], name = "idx_thumb_pack_entries_itemId")],
    foreignKeys = [
        ForeignKey(
            entity = ThumbPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ThumbPackEntryEntity(
    val packId: String,
    val itemId: String,
    @ColumnInfo(defaultValue = "0") val removed: Boolean
)

@Entity(
    tableName = "remote_cache_entries",
    indices = [Index(value = ["lastAccessAt"], name = "idx_remote_cache_lastAccessAt")],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class RemoteCacheEntryEntity(
    @PrimaryKey val itemId: String,
    val path: String,
    val sizeBytes: Long,
    val lastAccessAt: Long
)

@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String,
    val value: String
)
