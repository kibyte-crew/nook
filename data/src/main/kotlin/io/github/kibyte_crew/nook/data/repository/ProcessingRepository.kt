package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.BatteryMonitor
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.media.KeptDetail
import io.github.kibyte_crew.nook.data.media.KeptReason
import io.github.kibyte_crew.nook.data.media.PhotoProcessor
import io.github.kibyte_crew.nook.data.media.ProcessingResult
import io.github.kibyte_crew.nook.data.media.VideoProcessor
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.InsufficientSpaceException
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The video being compressed: the [index]th of [total] in this run, and how far along from 0 to 1. */
data class VideoStatus(val index: Int, val total: Int, val fraction: Float)

private enum class Outcome { NEXT, OUT_OF_SPACE, TOO_HOT }

/** What the compression queue is doing now. */
data class CompressionActivity(
    val photos: Int = 0,
    val videos: Int = 0,
    /** The kind being compressed; null when what's queued is only waiting. */
    val current: ItemKind? = null,
    /** How far the current video is, from 0 to 1. */
    val fraction: Float = 0f,
    val waitingForBattery: Int? = null,
    val pausedForHeat: Boolean = false
) {
    val pending: Int get() = photos + videos
}

/** Why one item wasn't compressed. [reason] is null if this run of the app didn't see it. */
data class SkippedItem(
    val kind: ItemKind,
    val sizeBytes: Long,
    val durationMs: Long?,
    val reason: KeptReason?,
    val detail: KeptDetail
)

/** How far the compression of one set of items has got. */
data class CompressionProgress(
    val total: Int,
    val done: Int,
    /** How many came out smaller; the rest were kept as they were. */
    val compressed: Int = 0,
    val savedBytes: Long = 0,
    /** How far along the video being compressed is, from 0 to 1. */
    val currentFraction: Float = 0f,
    /** Set while compression is held back until the battery reaches this percentage. */
    val waitingForBattery: Int? = null,
    /** Videos are on hold because the phone is hot. */
    val pausedForHeat: Boolean = false,
    /** The ones left as they were, once finished. */
    val skipped: List<SkippedItem> = emptyList()
) {
    val finished: Boolean get() = done >= total
}

/**
 * Works through items waiting to be compressed, one at a time, photos first. The new file is
 * moved into place in one step before anything is removed, so an interruption loses nothing;
 * an interrupted video starts again.
 */
@Singleton
class ProcessingRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val vaultFiles: VaultFiles,
    private val processor: PhotoProcessor,
    private val videoProcessor: VideoProcessor,
    private val settings: SettingsRepository,
    private val requestedLevels: RequestedLevels,
    private val battery: BatteryMonitor,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val space: VaultSpace
) {
    private val lock = Mutex()

    private val videoProgress = MutableStateFlow(0f)

    private val current = MutableStateFlow<ItemKind?>(null)

    /** Index and total of the video being compressed; null between videos. */
    private val videoPosition = MutableStateFlow<Pair<Int, Int>?>(null)

    private val pausedForHeat = MutableStateFlow(false)

    /** Reasons for the explanation on screen; not worth a database column. */
    private val keptReasons = ConcurrentHashMap<String, ProcessingResult.Kept>()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActivity(): Flow<CompressionActivity> {
        val queued = space.decoy.flatMapLatest { decoy ->
            combine(
                itemDao.observeUnprocessedCountOfKind(ItemKind.PHOTO.name, decoy),
                itemDao.observeUnprocessedCountOfKind(ItemKind.VIDEO.name, decoy),
                ::Pair
            )
        }
        val conditions = combine(battery.observe(), settings.settings, pausedForHeat) { level, s, hot ->
            s.compressMinBattery.takeIf { level < it } to hot
        }
        return combine(queued, current, videoProgress, conditions) { (photos, videos), kind, done, (battery, hot) ->
            CompressionActivity(
                photos = photos,
                videos = videos,
                current = kind,
                fraction = done,
                waitingForBattery = battery,
                pausedForHeat = hot && videos > 0
            )
        }.distinctUntilChanged()
    }

    /** Of [ids], those that could still be compressed, with their kind. */
    suspend fun compressible(ids: Collection<ItemId>): Map<ItemId, ItemKind> = ids.map { it.value }
        .chunked(QUERY_CHUNK)
        .flatMap { itemDao.getAll(it) }
        .filter {
            it.processingState == ProcessingState.KEPT_AS_IS &&
                it.lifecycle == Lifecycle.ACTIVE &&
                it.residency == Residency.LOCAL_FULL
        }
        .associate { ItemId(it.id) to it.kind }

    /** Queues them; the caller starts the work. */
    suspend fun requestCompression(ids: Collection<ItemId>, level: CompressionLevel) {
        val values = ids.map { it.value }
        // Before queuing, so nothing can be picked up without it.
        withContext(dispatchers.io) { requestedLevels.put(values, level) }
        values.forEach(keptReasons::remove)
        val now = clock.nowMillis()
        values.chunked(QUERY_CHUNK).forEach { itemDao.requeueForCompression(it, now) }
    }

    fun observeUnprocessedCount(): Flow<Int> = itemDao.observeUnprocessedCount()

    /** Whether the battery is high enough to compress. */
    fun observeBatteryAllows(): Flow<Boolean> =
        combine(battery.observe(), settings.settings) { level, s -> level >= s.compressMinBattery }
            .distinctUntilChanged()

    fun observeProgress(ids: List<ItemId>): Flow<CompressionProgress> {
        val wanted = ids.map { it.value }.toSet()
        val running = combine(videoProgress, pausedForHeat, ::Pair)
        return combine(
            itemDao.observeUnprocessedIds(),
            battery.observe(),
            settings.settings,
            running
        ) { waiting, level, s, (fraction, hot) ->
            val remaining = waiting.count { it in wanted }
            CompressionProgress(
                total = wanted.size,
                done = wanted.size - remaining,
                waitingForBattery = s.compressMinBattery.takeIf { remaining > 0 && level < it },
                currentFraction = if (remaining > 0) fraction else 0f,
                pausedForHeat = hot && remaining > 0
            )
        }.distinctUntilChanged().map { if (it.finished) withResult(it, wanted) else it }
    }

    private suspend fun withResult(progress: CompressionProgress, ids: Set<String>): CompressionProgress {
        val (compressed, kept) = ids.chunked(QUERY_CHUNK)
            .flatMap { itemDao.getAll(it) }
            .partition { it.processingState == ProcessingState.DONE }
        return progress.copy(
            skipped = kept.map {
                val why = keptReasons[it.id]
                SkippedItem(it.kind, it.mediaSizeBytes, it.durationMs, why?.reason, why?.detail ?: KeptDetail())
            },
            compressed = compressed.size,
            savedBytes = compressed.sumOf { (it.originalSizeBytes ?: it.mediaSizeBytes) - it.mediaSizeBytes }
        )
    }

    /**
     * Stops when the queue is empty, the battery is too low or space runs out.
     * [prepareForVideo] is asked once, before the first video; if it says no, videos stay queued.
     * They also stay queued while the phone is hot, including one that is half done.
     */
    suspend fun processPending(prepareForVideo: suspend () -> Boolean) = lock.withLock {
        try {
            drainQueue(prepareForVideo)
        } finally {
            current.value = null
            videoPosition.value = null
        }
    }

    private suspend fun drainQueue(prepareForVideo: suspend () -> Boolean) {
        withContext(dispatchers.io) {
            itemDao.requeueInterrupted()
            var videos: Boolean? = null
            var videosDone = 0
            var outcome = Outcome.NEXT
            while (outcome != Outcome.OUT_OF_SPACE &&
                battery.current() >= settings.settings.first().compressMinBattery
            ) {
                ensureActive()
                val item = itemDao.getProcessingQueue(1, videos != false).firstOrNull() ?: break
                val video = item.kind == ItemKind.VIDEO
                if (video) {
                    videos = readyForVideo(videos, prepareForVideo)
                    if (videos == false) continue
                    val queued = itemDao.observeUnprocessedCountOfKind(ItemKind.VIDEO.name, null).first()
                    videoPosition.value = videosDone + 1 to videosDone + queued
                }
                outcome = process(item)
                videoPosition.value = null
                if (outcome == Outcome.TOO_HOT) videos = false
                if (video && outcome == Outcome.NEXT) videosDone++
            }
        }
    }

    /** Heat is checked before every video; the foreground is only asked for once. */
    private suspend fun readyForVideo(allowed: Boolean?, prepare: suspend () -> Boolean): Boolean {
        if (battery.isOverheating()) {
            pausedForHeat.value = true
            return false
        }
        pausedForHeat.value = false
        return allowed ?: prepare()
    }

    /** Null between videos. */
    fun observeVideoStatus(): Flow<VideoStatus?> = combine(videoPosition, videoProgress) { position, fraction ->
        position?.let { VideoStatus(it.first, it.second, fraction) }
    }

    /** Runs [block], giving up with null if the phone gets hot. A video can't be paused, only restarted. */
    private suspend fun <T> unlessOverheating(block: suspend () -> T): T? = coroutineScope {
        val work = async { block() }
        var hot = false
        val watcher = launch {
            while (!battery.isOverheating()) delay(HEAT_CHECK_MS)
            hot = true
            work.cancel()
        }
        try {
            work.await()
        } catch (e: CancellationException) {
            // Anything but our own cancellation carries on up.
            if (!hot) throw e
            null
        } finally {
            watcher.cancel()
        }
    }

    private suspend fun process(item: ItemEntity): Outcome {
        val id = ItemId(item.id)
        val source = vaultFiles.mediaFile(id, item.mediaExt)
        // Repeated attempts mean it takes the app down; leave it alone.
        if (item.attemptCount >= MAX_ATTEMPTS || !source.exists()) {
            itemDao.keepAsIs(item.id, clock.nowMillis())
            return Outcome.NEXT
        }
        itemDao.startProcessing(item.id, clock.nowMillis())
        current.value = item.kind
        try {
            vaultFiles.requireSpaceFor(source.length())
            val work = vaultFiles.stagingDirFor(id)
            val level = requestedLevels.get(item.id) ?: settings.settings.first().compressionLevel
            val result = when (item.kind) {
                ItemKind.PHOTO -> processor.process(source, work, level)

                ItemKind.VIDEO -> unlessOverheating {
                    videoProcessor.process(source, work, level) { videoProgress.value = it / 100f }
                }
            }
            if (result == null) {
                pausedForHeat.value = true
                itemDao.postponeProcessing(item.id, clock.nowMillis())
                return Outcome.TOO_HOT
            }
            when (result) {
                is ProcessingResult.Kept -> {
                    keptReasons[item.id] = result
                    itemDao.keepAsIs(item.id, clock.nowMillis())
                    logger.i(TAG, "$id kept as is: ${result.reason}")
                }
                is ProcessingResult.Replaced -> withContext(NonCancellable) { replace(item, source, result) }
            }
            requestedLevels.remove(item.id)
        } catch (e: CancellationException) {
            // Stopped from outside, not a fault of the item: it doesn't count as an attempt.
            withContext(NonCancellable) { itemDao.postponeProcessing(item.id, clock.nowMillis()) }
            throw e
        } catch (_: InsufficientSpaceException) {
            itemDao.postponeProcessing(item.id, clock.nowMillis())
            return Outcome.OUT_OF_SPACE
        } catch (e: IOException) {
            keptReasons[item.id] = ProcessingResult.Kept(KeptReason.UNREADABLE)
            itemDao.keepAsIs(item.id, clock.nowMillis())
            logger.w(TAG, "Processing failed", e)
        } catch (e: RuntimeException) {
            keptReasons[item.id] = ProcessingResult.Kept(KeptReason.UNREADABLE)
            itemDao.keepAsIs(item.id, clock.nowMillis())
            logger.w(TAG, "Processing failed", e)
        } finally {
            videoProgress.value = 0f
            vaultFiles.discardStaging(id)
        }
        return Outcome.NEXT
    }

    private suspend fun replace(item: ItemEntity, source: File, result: ProcessingResult.Replaced) {
        val id = ItemId(item.id)
        val size = result.file.length()
        val md5 = vaultFiles.computeMd5(result.file)
        val before = source.length()
        val committed = vaultFiles.commitMedia(id, result.ext, result.file)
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
        // With an unchanged extension (MP4 to MP4) the new file took the old one's name:
        // deleting "the old one" would delete the item.
        if (committed != source) source.delete()
        if (updated == 0) {
            vaultFiles.deleteItemFiles(id, result.ext, null)
        } else {
            logger.i(TAG, "$id replaced: $before -> $size bytes, ${result.ext}")
        }
    }

    private companion object {
        const val TAG = "Processing"
        const val MAX_ATTEMPTS = 3
        const val HEAT_CHECK_MS = 5_000L
    }
}
