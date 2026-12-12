package io.github.kibyte_crew.nook.data.sync

import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveRefusal
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.InsufficientSpaceException
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface Fetched {
    data class Ready(val file: File) : Fetched

    data class Failed(val why: Why) : Fetched

    enum class Why { OFFLINE, NOT_CONNECTED, GONE, NO_SPACE, OTHER }
}

/** Fetches a file for one use, without keeping it. */
interface RemoteFetch {
    /** The item's kept original or stored file, written to [target] and checked against its checksum. */
    suspend fun fetchTemp(id: ItemId, original: Boolean, target: File): Fetched
}

/** Brings back from Drive a file that isn't on this phone, and keeps it for a while. */
@Singleton
class RemoteMedia @Inject constructor(
    private val items: ItemDao,
    private val drive: DriveFiles,
    private val auth: DriveAuth,
    private val files: VaultFiles,
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) : RemoteFetch {
    /** One download of an item at a time; others wait for it. */
    private val locks = ConcurrentHashMap<String, Mutex>()

    suspend fun fetch(id: ItemId, onProgress: (Float) -> Unit = {}): Fetched =
        locks.getOrPut(id.value) { Mutex() }.withLock {
            val item = items.getAll(listOf(id.value)).firstOrNull()
            val here = item?.let { files.presentMedia(id, it.mediaExt) }
            val driveId = item?.driveMediaFileId
            val email = settings.settings.first().backupAccount
            when {
                here != null -> Fetched.Ready(here)
                item == null || driveId == null -> Fetched.Failed(Fetched.Why.GONE)
                email == null -> Fetched.Failed(Fetched.Why.NOT_CONNECTED)
                else -> when (val grant = auth.authorize(email)) {
                    is DriveGrant.NeedsConsent -> Fetched.Failed(Fetched.Why.NOT_CONNECTED)
                    is DriveGrant.Failed ->
                        Fetched.Failed(if (grant.offline) Fetched.Why.OFFLINE else Fetched.Why.OTHER)
                    is DriveGrant.Granted -> download(
                        grant.token,
                        driveId,
                        files.cachedFile(id, item.mediaExt),
                        item.mediaMd5,
                        item.mediaSizeBytes,
                        onProgress
                    )
                }
            }
        }

    override suspend fun fetchTemp(id: ItemId, original: Boolean, target: File): Fetched {
        val item = items.getAll(listOf(id.value)).firstOrNull()
        val driveId = if (original) item?.driveOriginalFileId else item?.driveMediaFileId
        val md5 = if (original) item?.originalMd5 else item?.mediaMd5
        val size = if (original) item?.originalSizeBytes else item?.mediaSizeBytes
        val email = settings.settings.first().backupAccount
        return when {
            driveId == null || md5 == null || size == null -> Fetched.Failed(Fetched.Why.GONE)
            email == null -> Fetched.Failed(Fetched.Why.NOT_CONNECTED)
            else -> when (val grant = auth.authorize(email)) {
                is DriveGrant.NeedsConsent -> Fetched.Failed(Fetched.Why.NOT_CONNECTED)
                is DriveGrant.Failed -> Fetched.Failed(if (grant.offline) Fetched.Why.OFFLINE else Fetched.Why.OTHER)
                is DriveGrant.Granted -> download(grant.token, driveId, target, md5, size, {}, cached = false)
            }
        }
    }

    private suspend fun download(
        token: String,
        driveId: String,
        target: File,
        md5: String,
        size: Long,
        onProgress: (Float) -> Unit,
        cached: Boolean = true
    ): Fetched {
        val part = File(target.parentFile, "${target.name}.part")
        return try {
            withContext(dispatchers.io) {
                files.requireSpaceFor(size)
                part.parentFile?.mkdirs()
            }
            drive.download(token, driveId, part) { onProgress((it.toFloat() / size).coerceIn(0f, 1f)) }
            withContext(dispatchers.io) {
                if (files.computeMd5(part).equals(md5, ignoreCase = true) && part.renameTo(target)) {
                    if (cached) files.trimCache(settings.settings.first().remoteCacheMaxBytes, target)
                    Fetched.Ready(target)
                } else {
                    logger.w(TAG, "A download didn't match its checksum")
                    Fetched.Failed(Fetched.Why.OTHER)
                }
            }
        } catch (_: InsufficientSpaceException) {
            Fetched.Failed(Fetched.Why.NO_SPACE)
        } catch (e: DriveRefusal) {
            logger.w(TAG, "Download refused, code ${e.code}")
            if (e.reason == DriveRefusal.Reason.UNAUTHORIZED) auth.discard(token)
            Fetched.Failed(if (e.code == NOT_FOUND) Fetched.Why.GONE else Fetched.Why.OTHER)
        } catch (e: IOException) {
            logger.w(TAG, "Download interrupted", e)
            Fetched.Failed(Fetched.Why.OFFLINE)
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val TAG = "NookDrive"
        const val NOT_FOUND = 404
    }
}
