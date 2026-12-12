package io.github.kibyte_crew.nook.data.faces

import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.common.PowerState
import io.github.kibyte_crew.nook.data.database.CoverNeed
import io.github.kibyte_crew.nook.data.database.FaceDao
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.FaceWorkload
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.FaceEngine
import io.github.kibyte_crew.nook.data.media.FaceSession
import io.github.kibyte_crew.nook.data.model.ItemId
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

enum class ScanOutcome { DONE, WAITING, PAUSED, NOT_READY }

/** Looks for faces in the real vault's photos, one at a time, carrying on where it stopped. */
@Singleton
class FaceScanner @Inject constructor(
    private val db: NookDatabase,
    private val engine: FaceEngine,
    private val store: ModelStore,
    private val models: ModelSet,
    private val repository: FaceRepository,
    private val settings: SettingsRepository,
    private val images: FaceImages,
    private val power: PowerState,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    private val dao: FaceDao get() = db.faceDao()

    /** Photos done, of photos there are. */
    fun observeProgress(): Flow<Pair<Int, Int>> = dao.observeProgress(models.scanId).map { it.done to it.total }

    /** Photos to scan or covers to cut, and whether more have turned up. */
    fun observeWork(): Flow<FaceWorkload> = dao.observeWork(models.scanId)

    suspend fun run(): ScanOutcome = withContext(dispatchers.default) {
        val files = store.installed()
        if (files == null || !enabled()) return@withContext ScanOutcome.NOT_READY
        images.clearTemporary()
        val queue = dao.scanQueue(models.scanId)
        if (queue.isEmpty() && coverNeeds().isEmpty()) return@withContext ScanOutcome.DONE
        val session = try {
            engine.open(files)
        } catch (e: IllegalArgumentException) {
            logger.w(TAG, "The models couldn't be loaded", e)
            return@withContext ScanOutcome.NOT_READY
        }
        session.use { scan(it, queue) }
    }

    private suspend fun scan(session: FaceSession, queue: List<ItemEntity>): ScanOutcome {
        var waiting = false
        val tried = mutableSetOf<String>()
        var pending = queue
        // Looked again afterwards, for photos that arrived while these were being scanned.
        while (pending.isNotEmpty()) {
            for (item in pending) {
                currentCoroutineContext().ensureActive()
                if (!enabled()) return ScanOutcome.NOT_READY
                if (!mayGoOn()) return ScanOutcome.PAUSED
                tried += item.id
                if (!scan(session, item)) waiting = true
            }
            pending = dao.scanQueue(models.scanId).filter { it.id !in tried }
        }
        cutCovers(session)
        return if (waiting) ScanOutcome.WAITING else ScanOutcome.DONE
    }

    /** False if the photo has to wait. */
    private suspend fun scan(session: FaceSession, item: ItemEntity): Boolean {
        val before = dao.scan(item.id, models.scanId)?.attempts ?: 0
        return images.use(item) { image ->
            when (image) {
                ImageFile.Waiting -> false
                ImageFile.Unavailable -> {
                    write(item) { dao.upsertScan(FaceScanEntity(item.id, models.scanId, before + 1, false)) }
                    true
                }
                is ImageFile.Ready -> {
                    // Counted first, so a photo that takes the app down is given up on.
                    write(item) { dao.upsertScan(FaceScanEntity(item.id, models.scanId, before + 1, false)) }
                    look(session, item, image, before)
                    true
                }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun look(session: FaceSession, item: ItemEntity, image: ImageFile.Ready, before: Int) {
        try {
            val found = session.scan(image.file)
            write(item) {
                if (found == null) {
                    // Not a picture the phone can read; trying again won't change that.
                    dao.upsertScan(FaceScanEntity(item.id, models.scanId, before + 1, true))
                } else {
                    repository.recordScan(ItemId(item.id), models.id, found)
                }
            }
            // While the picture is here, so it isn't fetched again for this.
            coverNeeds().filter { it.itemId == item.id }.forEach { cut(session, item, image.file, it) }
        } catch (e: CancellationException) {
            // Being stopped isn't the photo's fault.
            withContext(NonCancellable) {
                write(item) { dao.upsertScan(FaceScanEntity(item.id, models.scanId, before, false)) }
            }
            throw e
        } catch (e: RuntimeException) {
            logger.w(TAG, "A photo couldn't be scanned", e)
        }
    }

    /** Writes only while recognition is still on and the photo still there. */
    private suspend fun write(item: ItemEntity, block: suspend () -> Unit) = db.withTransaction {
        if (enabled() && dao.isScannable(item.id)) block()
    }

    /** One face for each person who has no picture. */
    private suspend fun coverNeeds() = dao.coverNeeds().distinctBy { it.personId }

    private suspend fun cutCovers(session: FaceSession) {
        for (need in coverNeeds()) {
            currentCoroutineContext().ensureActive()
            if (!enabled() || !mayGoOn()) return
            val item = db.itemDao().getAll(listOf(need.itemId)).firstOrNull() ?: continue
            images.use(item) { image ->
                if (image is ImageFile.Ready) cut(session, item, image.file, need)
            }
        }
    }

    private suspend fun cut(session: FaceSession, item: ItemEntity, file: File, need: CoverNeed) {
        val crop = session.crop(file, FaceBox(need.left, need.top, need.right, need.bottom)) ?: return
        write(item) { dao.setCover(need.personId, need.faceId, crop) }
    }

    private suspend fun enabled() = settings.settings.first().faceRecognition

    private suspend fun mayGoOn() =
        !power.isOverheating() && power.current() >= settings.settings.first().compressMinBattery

    private companion object {
        const val TAG = "NookFaces"
    }
}
