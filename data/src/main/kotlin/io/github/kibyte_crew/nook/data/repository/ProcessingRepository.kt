package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.BatteryMonitor
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.PhotoProcessor
import io.github.kibyte_crew.nook.data.media.PhotoResult
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.storage.InsufficientSpaceException
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How far the compression of one set of photos has got. */
data class CompressionProgress(
    val total: Int,
    val done: Int,
    /** How many came out smaller; the rest were kept as they were. */
    val compressed: Int = 0,
    val savedBytes: Long = 0,
    /** Set while compression is held back until the battery reaches this percentage. */
    val waitingForBattery: Int? = null
) {
    val finished: Boolean get() = done >= total
}

/**
 * Works through photos waiting to be converted, one at a time. The new file is in place and the
 * database updated before the old one is removed, so an interruption never loses a photo.
 */
@Singleton
class ProcessingRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val vaultFiles: VaultFiles,
    private val processor: PhotoProcessor,
    private val settings: SettingsRepository,
    private val battery: BatteryMonitor,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    private val lock = Mutex()

    fun observeUnprocessedCount(): Flow<Int> = itemDao.observeUnprocessedCount()

    /** Whether the battery is high enough to compress. */
    fun observeBatteryAllows(): Flow<Boolean> =
        combine(battery.observe(), settings.settings) { level, s -> level >= s.compressMinBattery }
            .distinctUntilChanged()

    fun observeProgress(ids: List<ItemId>): Flow<CompressionProgress> {
        val wanted = ids.map { it.value }.toSet()
        return combine(itemDao.observeUnprocessedIds(), battery.observe(), settings.settings) { waiting, level, s ->
            val remaining = waiting.count { it in wanted }
            CompressionProgress(
                total = wanted.size,
                done = wanted.size - remaining,
                waitingForBattery = s.compressMinBattery.takeIf { remaining > 0 && level < it }
            )
        }.distinctUntilChanged().map { if (it.finished) withResult(it, wanted) else it }
    }

    private suspend fun withResult(progress: CompressionProgress, ids: Set<String>): CompressionProgress {
        val compressed = ids.chunked(QUERY_CHUNK)
            .flatMap { itemDao.getAll(it) }
            .filter { it.processingState == ProcessingState.DONE }
        return progress.copy(
            compressed = compressed.size,
            savedBytes = compressed.sumOf { (it.originalSizeBytes ?: it.mediaSizeBytes) - it.mediaSizeBytes }
        )
    }

    /** Stops when the queue is empty, the battery is too low or space runs out. */
    suspend fun processPending() = lock.withLock {
        withContext(dispatchers.io) {
            itemDao.requeueInterrupted()
            var hasSpace = true
            while (hasSpace && battery.current() >= settings.settings.first().compressMinBattery) {
                ensureActive()
                val item = itemDao.getProcessingQueue(1).firstOrNull() ?: break
                hasSpace = process(item)
            }
        }
    }

    private suspend fun process(item: ItemEntity): Boolean {
        val id = ItemId(item.id)
        val source = vaultFiles.mediaFile(id, item.mediaExt)
        // Repeated attempts mean it takes the app down; leave it alone.
        if (item.kind != ItemKind.PHOTO || item.attemptCount >= MAX_ATTEMPTS || !source.exists()) {
            itemDao.keepAsIs(item.id, clock.nowMillis())
            return true
        }
        itemDao.startProcessing(item.id, clock.nowMillis())
        try {
            vaultFiles.requireSpaceFor(source.length())
            when (val result = processor.process(source, vaultFiles.stagingDirFor(id))) {
                is PhotoResult.Kept -> {
                    itemDao.keepAsIs(item.id, clock.nowMillis())
                    logger.i(TAG, "$id kept as is: ${result.reason}")
                }
                is PhotoResult.Replaced -> withContext(NonCancellable) { replace(item, source, result) }
            }
        } catch (_: InsufficientSpaceException) {
            itemDao.postponeProcessing(item.id, clock.nowMillis())
            return false
        } catch (e: IOException) {
            itemDao.keepAsIs(item.id, clock.nowMillis())
            logger.w(TAG, "Processing failed", e)
        } catch (e: RuntimeException) {
            itemDao.keepAsIs(item.id, clock.nowMillis())
            logger.w(TAG, "Processing failed", e)
        } finally {
            vaultFiles.discardStaging(id)
        }
        return true
    }

    private suspend fun replace(item: ItemEntity, source: File, result: PhotoResult.Replaced) {
        val id = ItemId(item.id)
        val size = result.file.length()
        val md5 = vaultFiles.computeMd5(result.file)
        val before = source.length()
        vaultFiles.commitMedia(id, result.ext, result.file)
        val updated = itemDao.finishProcessing(
            id = item.id,
            ext = result.ext,
            size = size,
            md5 = md5,
            width = result.width,
            height = result.height,
            kept = false,
            originalExt = null,
            // Remembered although the file isn't, to show what compression saved.
            originalSize = item.originalSizeBytes ?: before,
            originalMd5 = null,
            now = clock.nowMillis()
        )
        source.delete()
        if (updated == 0) {
            vaultFiles.deleteItemFiles(id, result.ext, null)
        } else {
            logger.i(TAG, "$id replaced: $before -> $size bytes, ${result.ext}")
        }
    }

    private companion object {
        const val TAG = "Processing"
        const val MAX_ATTEMPTS = 3
    }
}
