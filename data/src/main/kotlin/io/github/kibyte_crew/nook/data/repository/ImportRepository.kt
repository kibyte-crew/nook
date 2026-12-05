package io.github.kibyte_crew.nook.data.repository

import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.AlbumDao
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.toEntity
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.media.MediaMetadata
import io.github.kibyte_crew.nook.data.media.MediaMetadataReader
import io.github.kibyte_crew.nook.data.media.ThumbnailGenerator
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemInvariants
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.CopyResult
import io.github.kibyte_crew.nook.data.storage.InsufficientSpaceException
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ImportSummary(
    val added: Int = 0,
    val alreadyInVault: Int = 0,
    val inTrash: Int = 0,
    val failed: Int = 0,
    val unsupported: Int = 0,
    val stoppedForSpace: Boolean = false,
    val cancelled: Boolean = false,
    val addedIds: List<ItemId> = emptyList(),
    /** The added items waiting to be compressed. */
    val queuedIds: List<ItemId> = emptyList(),
    val queuedVideos: Boolean = false
) {
    /** True when there is something to tell beyond "these were added". */
    val hasNotes: Boolean
        get() = copy(added = 0, addedIds = emptyList(), queuedIds = emptyList(), queuedVideos = false) !=
            ImportSummary()
}

sealed interface ImportEvent {
    data class Progress(val done: Int, val total: Int) : ImportEvent

    data class Finished(val summary: ImportSummary) : ImportEvent
}

/** A file already copied (and hashed) into the share inbox before unlock. */
data class StagedEntry(
    val itemId: ItemId,
    val copy: CopyResult,
    val kind: ItemKind,
    val mime: String,
    val ext: String,
    val sourceName: String,
    val sourceUri: String?,
    val sourceDeletable: Boolean
)

data class StagedBatch(
    val batchId: String,
    val entries: List<StagedEntry>,
    val failed: Int,
    val unsupported: Int
)

private sealed interface IngestResult {
    data class Added(val id: ItemId, val queued: Boolean, val video: Boolean) : IngestResult

    data object Duplicate : IngestResult

    data object InTrash : IngestResult
}

/**
 * Import pipeline. Files are stored as they came; anything added as compressed is then queued
 * (ProcessingRepository).
 * Imports are single-writer, so the duplicate check plus insert happen under one lock and one
 * DB transaction.
 */
@Singleton
class ImportRepository @Inject constructor(
    private val db: NookDatabase,
    private val itemDao: ItemDao,
    private val albumDao: AlbumDao,
    private val vaultFiles: VaultFiles,
    private val metadataReader: MediaMetadataReader,
    private val thumbnailGenerator: ThumbnailGenerator,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val space: VaultSpace
) {
    private val writeLock = Mutex()

    /** Picker imports: copy each source to staging, then ingest. Collect on any dispatcher. */
    fun import(
        sources: List<ImportSource>,
        albumId: AlbumId?,
        quality: MediaQuality = MediaQuality.ORIGINAL
    ): Flow<ImportEvent> = flow {
        var summary = ImportSummary()
        val added = mutableListOf<ItemId>()
        // The vault that was open when this started.
        val decoy = space.decoy.value
        for ((index, source) in sources.withIndex()) {
            if (!currentCoroutineContext().isActive) {
                summary = summary.copy(cancelled = true)
                break
            }
            emit(ImportEvent.Progress(index, sources.size))
            val kind = source.kind
            if (kind == null) {
                summary = summary.copy(unsupported = summary.unsupported + 1)
            } else {
                try {
                    source.sizeBytes?.let(vaultFiles::requireSpaceFor)
                    val id = ItemId.random()
                    val ext = source.extension
                    val copy = try {
                        source.open().use { vaultFiles.copyIntoStaging(it, id, ext) }
                            .also { currentCoroutineContext().ensureActive() }
                    } catch (e: Exception) {
                        vaultFiles.discardStaging(id)
                        throw e
                    }
                    val entry = StagedEntry(
                        itemId = id,
                        copy = copy,
                        kind = kind,
                        mime = source.mime ?: "application/octet-stream",
                        ext = ext,
                        sourceName = source.displayName,
                        sourceUri = source.uriString,
                        sourceDeletable = source.sourceDeletable
                    )
                    summary = summary.record(ingest(entry, albumId, quality, decoy), added)
                } catch (e: InsufficientSpaceException) {
                    summary = summary.copy(stoppedForSpace = true)
                    break
                } catch (e: IOException) {
                    logger.w(TAG, "Import of one item failed", e)
                    summary = summary.copy(failed = summary.failed + 1)
                } catch (e: SecurityException) {
                    logger.w(TAG, "Lost read access to one item", e)
                    summary = summary.copy(failed = summary.failed + 1)
                }
            }
        }
        emit(ImportEvent.Progress(sources.size, sources.size))
        emit(ImportEvent.Finished(summary.copy(addedIds = added.toList())))
    }.flowOn(dispatchers.io)

    /**
     * Copies shared files into `staging/inbox/<batchId>/` immediately, before unlock,
     * because the sender's read grant ends with ShareReceiverActivity.
     */
    suspend fun stageInbox(
        sources: List<ImportSource>,
        onProgress: (done: Int, total: Int, currentName: String?) -> Unit
    ): StagedBatch {
        val batchId = UUID.randomUUID().toString()
        val dir = vaultFiles.inboxBatchDir(batchId)
        val entries = mutableListOf<StagedEntry>()
        var failed = 0
        var unsupported = 0
        try {
            withContext(dispatchers.io) {
                sources.forEachIndexed { index, source ->
                    onProgress(index, sources.size, source.displayName)
                    ensureActive()
                    val kind = source.kind
                    if (kind == null) {
                        unsupported++
                    } else {
                        try {
                            source.sizeBytes?.let(vaultFiles::requireSpaceFor)
                            val id = ItemId.random()
                            val ext = source.extension
                            val copy = source.open().use { vaultFiles.copyWithDigests(it, dir, "$id.$ext") }
                            entries += StagedEntry(
                                id,
                                copy,
                                kind,
                                source.mime ?: "application/octet-stream",
                                ext,
                                source.displayName,
                                source.uriString,
                                source.sourceDeletable
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            logger.w(TAG, "Could not copy a shared item", e)
                            failed++
                        }
                    }
                    onProgress(index + 1, sources.size, null)
                }
            }
        } catch (e: CancellationException) {
            vaultFiles.deleteInboxBatch(batchId)
            throw e
        }
        return StagedBatch(batchId, entries, failed, unsupported)
    }

    /** Imports a staged share batch after unlock and confirmation, then deletes the batch. */
    fun importInbox(
        batch: StagedBatch,
        albumId: AlbumId?,
        quality: MediaQuality = MediaQuality.ORIGINAL
    ): Flow<ImportEvent> = flow {
        var summary = ImportSummary(failed = batch.failed, unsupported = batch.unsupported)
        val added = mutableListOf<ItemId>()
        emit(ImportEvent.Progress(0, batch.entries.size))
        try {
            for ((index, entry) in batch.entries.withIndex()) {
                if (!currentCoroutineContext().isActive) {
                    summary = summary.copy(cancelled = true)
                    break
                }
                summary = try {
                    summary.record(ingest(entry, albumId, quality, decoy = false), added)
                } catch (e: IOException) {
                    logger.w(TAG, "Import of one shared item failed", e)
                    summary.copy(failed = summary.failed + 1)
                }
                emit(ImportEvent.Progress(index + 1, batch.entries.size))
            }
        } finally {
            vaultFiles.deleteInboxBatch(batch.batchId)
        }
        emit(ImportEvent.Finished(summary.copy(addedIds = added.toList())))
    }.flowOn(dispatchers.io)

    fun discardInbox(batchId: String) = vaultFiles.deleteInboxBatch(batchId)

    private suspend fun ingest(
        entry: StagedEntry,
        albumId: AlbumId?,
        quality: MediaQuality,
        decoy: Boolean
    ): IngestResult = writeLock.withLock {
        val id = entry.itemId
        try {
            duplicateOf(entry.copy.sha256, decoy)?.let { return@withLock it }

            val meta = runCatching { metadataReader.read(entry.copy.file, entry.kind, entry.mime) }
                .onFailure { logger.w(TAG, "Metadata read failed", it) }
                .getOrNull()

            val stagedThumb = File(vaultFiles.stagingDirFor(id), "thumb.webp")
            val thumbOk = runCatching { thumbnailGenerator.generate(entry.copy.file, entry.kind, stagedThumb) }
                .onFailure { logger.w(TAG, "Thumbnail failed", it) }
                .getOrDefault(false)

            val now = clock.nowMillis()
            val item = newItem(entry, meta, now, quality)
            ItemInvariants.requireValid(item)

            // Cancellation between the file commit and the insert would orphan files.
            withContext(NonCancellable) {
                vaultFiles.commitMedia(id, entry.ext, entry.copy.file)
                if (thumbOk) vaultFiles.commitThumbnail(id, stagedThumb)

                val result = db.withTransaction {
                    duplicateOf(entry.copy.sha256, decoy) ?: run {
                        itemDao.insert(item.toEntity().copy(decoy = decoy))
                        if (albumId != null) {
                            albumDao.addItems(listOf(AlbumItemEntity(albumId.value, id.value, now)))
                            albumDao.touch(albumId.value, now)
                        }
                        IngestResult.Added(
                            id,
                            queued = item.processingState == ProcessingState.PENDING,
                            video = item.kind == ItemKind.VIDEO
                        )
                    }
                }
                if (result !is IngestResult.Added) vaultFiles.deleteItemFiles(id, entry.ext, null)
                result
            }
        } finally {
            vaultFiles.discardStaging(id)
            entry.copy.file.delete()
        }
    }

    private suspend fun duplicateOf(sha256: String, decoy: Boolean): IngestResult? {
        val match = itemDao.findLiveBySha256(sha256, decoy) ?: return null
        return if (match.lifecycle == Lifecycle.TRASHED) IngestResult.InTrash else IngestResult.Duplicate
    }

    private fun newItem(entry: StagedEntry, meta: MediaMetadata?, now: Long, quality: MediaQuality) = Item(
        id = entry.itemId,
        kind = entry.kind,
        mime = entry.mime,
        sourceSha256 = entry.copy.sha256,
        sourceName = entry.sourceName,
        sourceUri = entry.sourceUri,
        sourceDeletable = entry.sourceDeletable,
        originalDeletedFromPhone = false,
        capturedAt = meta?.capturedAt,
        importedAt = now,
        width = meta?.width?.takeIf { it > 0 } ?: 1,
        height = meta?.height?.takeIf { it > 0 } ?: 1,
        durationMs = if (entry.kind == ItemKind.VIDEO) meta?.durationMs?.coerceAtLeast(0) else null,
        latitude = meta?.latitude?.takeIf { it in -90.0..90.0 },
        longitude = meta?.longitude?.takeIf { it in -180.0..180.0 },
        mediaExt = entry.ext,
        mediaSizeBytes = entry.copy.sizeBytes.coerceAtLeast(1),
        mediaMd5 = entry.copy.md5,
        hasKeptOriginal = false,
        originalExt = null,
        originalSizeBytes = entry.copy.sizeBytes.coerceAtLeast(1),
        originalMd5 = null,
        processingState = if (quality == MediaQuality.COMPRESSED) {
            ProcessingState.PENDING
        } else {
            ProcessingState.KEPT_AS_IS
        },
        backupState = BackupState.NOT_BACKED_UP,
        residency = Residency.LOCAL_FULL,
        lifecycle = Lifecycle.ACTIVE,
        trashedAt = null,
        driveMediaFileId = null,
        driveOriginalFileId = null,
        lastError = null,
        attemptCount = 0,
        nextAttemptAt = null,
        updatedAt = now
    )

    private fun ImportSummary.record(result: IngestResult, added: MutableList<ItemId>): ImportSummary = when (result) {
        is IngestResult.Added -> {
            added += result.id
            copy(
                added = this.added + 1,
                queuedIds = if (result.queued) queuedIds + result.id else queuedIds,
                queuedVideos = queuedVideos || (result.queued && result.video)
            )
        }
        IngestResult.Duplicate -> copy(alreadyInVault = alreadyInVault + 1)
        IngestResult.InTrash -> copy(inTrash = inTrash + 1)
    }

    private companion object {
        const val TAG = "Import"
    }
}
