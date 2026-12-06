package io.github.kibyte_crew.nook.data.sync

import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Removes media files from Drive that no item here refers to: what another phone uploaded before
 * it noticed it had been replaced, or what a crashed upload left behind. Only this phone's own
 * backup runs it, so nothing it deletes is in use.
 */
@Singleton
class OrphanCleanup @Inject constructor(
    private val dao: BackupDao,
    private val drive: DriveFiles,
    private val clock: Clock,
    private val logger: Logger
) {
    private var lastLookMs = 0L

    suspend fun sync(token: String) {
        val now = clock.nowMillis()
        if (now - lastLookMs < EVERY_MS) return
        val inUse = dao.driveFileIdsInUse().toSet()
        // With nothing known to be in use, everything would look unwanted.
        if (inUse.isEmpty()) return
        val orphans = drive.listAll(token).filter { file ->
            (file.name.startsWith(MEDIA) || file.name.startsWith(ORIGINAL)) && file.id !in inUse
        }
        orphans.forEach {
            coroutineContext.ensureActive()
            drive.delete(token, it.id)
        }
        lastLookMs = now
        if (orphans.isNotEmpty()) logger.i(TAG, "Removed ${orphans.size} unused files from Drive")
    }

    private companion object {
        const val TAG = "NookDrive"
        const val MEDIA = "m_"
        const val ORIGINAL = "o_"
        const val EVERY_MS = 6 * 60 * 60 * 1000L
    }
}
