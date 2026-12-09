package io.github.kibyte_crew.nook.data

import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency

/** A photo row with every column filled; override only what a test cares about. */
fun itemEntity(
    id: String,
    capturedAt: Long? = null,
    importedAt: Long = 1_000,
    backupState: BackupState = BackupState.NOT_BACKED_UP,
    lifecycle: Lifecycle = Lifecycle.ACTIVE,
    decoy: Boolean = false
) = ItemEntity(
    id = id,
    kind = ItemKind.PHOTO,
    mime = "image/jpeg",
    sourceSha256 = "sha-$id",
    sourceName = "$id.jpg",
    sourceUri = null,
    sourceDeletable = false,
    originalDeletedFromPhone = false,
    capturedAt = capturedAt,
    importedAt = importedAt,
    width = 40,
    height = 30,
    durationMs = null,
    latitude = null,
    longitude = null,
    mediaExt = "webp",
    mediaSizeBytes = 10,
    mediaMd5 = "md5-$id",
    hasKeptOriginal = false,
    originalExt = null,
    originalSizeBytes = null,
    originalMd5 = null,
    processingState = ProcessingState.DONE,
    backupState = backupState,
    residency = Residency.LOCAL_FULL,
    lifecycle = lifecycle,
    trashedAt = if (lifecycle == Lifecycle.TRASHED) 5_000 else null,
    driveMediaFileId = null,
    driveOriginalFileId = null,
    lastError = null,
    attemptCount = 0,
    nextAttemptAt = null,
    updatedAt = importedAt,
    decoy = decoy
)
