package io.github.kibyte_crew.nook.data.database

import io.github.kibyte_crew.nook.data.model.Album
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId

fun ItemEntity.toModel(): Item = Item(
    id = ItemId(id),
    kind = kind,
    mime = mime,
    sourceSha256 = sourceSha256,
    sourceName = sourceName,
    sourceUri = sourceUri,
    sourceDeletable = sourceDeletable,
    originalDeletedFromPhone = originalDeletedFromPhone,
    capturedAt = capturedAt,
    importedAt = importedAt,
    width = width,
    height = height,
    durationMs = durationMs,
    latitude = latitude,
    longitude = longitude,
    mediaExt = mediaExt,
    mediaSizeBytes = mediaSizeBytes,
    mediaMd5 = mediaMd5,
    hasKeptOriginal = hasKeptOriginal,
    originalExt = originalExt,
    originalSizeBytes = originalSizeBytes,
    originalMd5 = originalMd5,
    processingState = processingState,
    backupState = backupState,
    residency = residency,
    lifecycle = lifecycle,
    trashedAt = trashedAt,
    driveMediaFileId = driveMediaFileId,
    driveOriginalFileId = driveOriginalFileId,
    lastError = lastError,
    attemptCount = attemptCount,
    nextAttemptAt = nextAttemptAt,
    updatedAt = updatedAt,
    favorite = favorite
)

fun Item.toEntity(): ItemEntity = ItemEntity(
    id = id.value,
    kind = kind,
    mime = mime,
    sourceSha256 = sourceSha256,
    sourceName = sourceName,
    sourceUri = sourceUri,
    sourceDeletable = sourceDeletable,
    originalDeletedFromPhone = originalDeletedFromPhone,
    capturedAt = capturedAt,
    importedAt = importedAt,
    width = width,
    height = height,
    durationMs = durationMs,
    latitude = latitude,
    longitude = longitude,
    mediaExt = mediaExt,
    mediaSizeBytes = mediaSizeBytes,
    mediaMd5 = mediaMd5,
    hasKeptOriginal = hasKeptOriginal,
    originalExt = originalExt,
    originalSizeBytes = originalSizeBytes,
    originalMd5 = originalMd5,
    processingState = processingState,
    backupState = backupState,
    residency = residency,
    lifecycle = lifecycle,
    trashedAt = trashedAt,
    driveMediaFileId = driveMediaFileId,
    driveOriginalFileId = driveOriginalFileId,
    lastError = lastError,
    attemptCount = attemptCount,
    nextAttemptAt = nextAttemptAt,
    updatedAt = updatedAt,
    favorite = favorite
)

fun AlbumEntity.toModel(): Album = Album(
    id = AlbumId(id),
    name = name,
    coverItemId = coverItemId?.let(::ItemId),
    createdAt = createdAt,
    updatedAt = updatedAt,
    sortOrder = sortOrder,
    locked = locked
)
