package io.github.kibyte_crew.nook.data.model

/** A photo or video in the vault. Times are epoch milliseconds. */
data class Item(
    val id: ItemId,
    val kind: ItemKind,
    val mime: String,
    val sourceSha256: String,
    val sourceName: String,
    val sourceUri: String?,
    val sourceDeletable: Boolean,
    val originalDeletedFromPhone: Boolean,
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
    val hasKeptOriginal: Boolean,
    val originalExt: String?,
    val originalSizeBytes: Long?,
    val originalMd5: String?,
    val processingState: ProcessingState,
    val backupState: BackupState,
    val residency: Residency,
    val lifecycle: Lifecycle,
    val trashedAt: Long?,
    val driveMediaFileId: String?,
    val driveOriginalFileId: String?,
    val lastError: String?,
    val attemptCount: Int,
    val nextAttemptAt: Long?,
    val updatedAt: Long,
    val favorite: Boolean = false
) {
    /** Capture time if known, else import time. Used for sorting and display. */
    val displayTime: Long get() = capturedAt ?: importedAt
}

data class Album(
    val id: AlbumId,
    val name: String,
    val coverItemId: ItemId?,
    val createdAt: Long,
    val updatedAt: Long,
    val sortOrder: Int,
    val locked: Boolean = false
) {
    /** Pinned albums sort above the rest. */
    val pinned: Boolean get() = sortOrder < 0
}

/** Album list row: album plus derived count and cover (the most recently added item). */
data class AlbumSummary(
    val album: Album,
    val itemCount: Int,
    /** Up to four items to show on the album tile, newest first. */
    val previewIds: List<ItemId>,
    /** The one preview is a cover the user chose. */
    val chosenCover: Boolean = false
)

enum class ThumbPackState { BUILDING, UPLOADED, SUPERSEDED }

data class ThumbPack(
    val id: PackId,
    val driveFileId: String?,
    val entryCount: Int,
    val removedCount: Int,
    val state: ThumbPackState,
    val createdAt: Long
)

data class RemoteCacheEntry(
    val itemId: ItemId,
    val path: String,
    val sizeBytes: Long,
    val lastAccessAt: Long
)

enum class UploadFileRole { MEDIA, ORIGINAL, THUMB_PACK, DB_SNAPSHOT }
