package io.github.kibyte_crew.nook.data.sync

import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveRefusal
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class Freeable(val items: Int, val bytes: Long)

sealed interface Freed {
    data class Done(val items: Int, val bytes: Long) : Freed

    data class Failed(val why: Why) : Freed

    enum class Why { NOT_CONNECTED, SIGN_IN, OFFLINE, OTHER }
}

/**
 * Takes the full-size files of backed-up photos and videos off this phone, keeping their
 * thumbnails. Something not backed up is never touched, and each file is checked against Drive
 * first: an item is only freed if Drive has a file with the same checksum.
 */
@Singleton
class FreeUpSpace @Inject constructor(
    private val dao: BackupDao,
    private val drive: DriveFiles,
    private val auth: DriveAuth,
    private val files: VaultFiles,
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    fun observe(): Flow<Freeable> =
        combine(dao.observeFreeableCount(), dao.observeFreeableBytes()) { items, bytes -> Freeable(items, bytes) }

    suspend fun run(): Freed {
        val email = settings.settings.first().backupAccount ?: return Freed.Failed(Freed.Why.NOT_CONNECTED)
        return when (val grant = auth.authorize(email)) {
            is DriveGrant.NeedsConsent -> Freed.Failed(Freed.Why.SIGN_IN)
            is DriveGrant.Failed -> Freed.Failed(if (grant.offline) Freed.Why.OFFLINE else Freed.Why.OTHER)
            is DriveGrant.Granted -> free(grant.token)
        }
    }

    private suspend fun free(token: String): Freed = try {
        val inDrive = drive.listAll(token).associate { it.id to it.md5Checksum }
        var items = 0
        var bytes = 0L
        for (item in dao.freeable()) {
            coroutineContext.ensureActive()
            val verified = inDrive[item.driveMediaFileId]?.equals(item.mediaMd5, ignoreCase = true) == true
            val id = ItemId(item.id)
            val freed = verified &&
                withContext(dispatchers.io) {
                    // Without a thumbnail there would be nothing to show in its place.
                    files.thumbFile(id).exists() && dao.markFreed(item.id, item.mediaMd5) == 1
                }
            if (freed) {
                withContext(dispatchers.io) { files.mediaFile(id, item.mediaExt).delete() }
                items++
                bytes += item.mediaSizeBytes
            }
        }
        logger.i(TAG, "Freed $items files from this phone")
        Freed.Done(items, bytes)
    } catch (e: DriveRefusal) {
        logger.w(TAG, "Drive refused, code ${e.code}")
        Freed.Failed(Freed.Why.OTHER)
    } catch (e: IOException) {
        logger.w(TAG, "Freeing space was interrupted", e)
        Freed.Failed(Freed.Why.OFFLINE)
    }

    private companion object {
        const val TAG = "NookDrive"
    }
}
