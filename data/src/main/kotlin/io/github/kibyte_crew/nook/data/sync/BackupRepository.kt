package io.github.kibyte_crew.nook.data.sync

import android.webkit.MimeTypeMap
import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.UploadSessionDao
import io.github.kibyte_crew.nook.data.database.UploadSessionEntity
import io.github.kibyte_crew.nook.data.datastore.DriveCheck
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveLayout
import io.github.kibyte_crew.nook.data.drive.DriveRefusal
import io.github.kibyte_crew.nook.data.drive.UploadProgress
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.UploadFileRole
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How much of the real vault is in Drive. */
data class BackupCounts(val backedUp: Int = 0, val total: Int = 0, val waiting: Int = 0, val onlyInDrive: Int = 0)

enum class BackupRun {
    /** Nothing left that can be uploaded now. */
    FINISHED,

    /** Something passing got in the way; try again later. */
    RETRY,

    /** The person has to do something first; the problem is recorded. */
    STOPPED
}

/**
 * Uploads the real vault's files to Drive, one at a time, each checked against its checksum.
 * Nothing on the phone is deleted or changed beyond the record of what has been uploaded.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val db: NookDatabase,
    private val claim: DeviceClaim,
    private val thumbs: ThumbPacks,
    private val library: LibrarySnapshot,
    private val orphans: OrphanCleanup,
    private val dao: BackupDao,
    private val sessions: UploadSessionDao,
    private val drive: DriveFiles,
    private val auth: DriveAuth,
    private val files: VaultFiles,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    fun observeCounts(): Flow<BackupCounts> =
        combine(
            dao.observeBackedUp(),
            dao.observeTotal(),
            dao.observeWaiting(),
            dao.observeOnlyInDrive(),
            ::BackupCounts
        )

    fun observeNewestBackedUp(): Flow<List<ItemId>> = dao.observeNewestBackedUp().map { ids -> ids.map(::ItemId) }

    /** Emits now and after every change to what a backup holds. */
    fun observeChanges(): Flow<Unit> = db.invalidationTracker
        .createFlow("items", "albums", "album_items", "people", "faces", "face_rejections", "face_scans")
        .map {}

    suspend fun hasRemovals(): Boolean = dao.removals().isNotEmpty()

    suspend fun retryFailed() = dao.retryFailed()

    suspend fun retryOne(id: ItemId) = dao.retryOne(id.value)

    /** Call when an account is connected: marks left from another account's Drive don't count. */
    suspend fun adoptAccount(email: String) {
        val before = settings.settings.first().backedUpAccount
        if (before != null && before != email) {
            dao.forgetSessions()
            dao.forgetPacks()
            dao.forgetUploads()
            settings.forgetLibraryCopy()
        }
        settings.setBackedUpAccount(email)
    }

    /** How [startOver] ended. */
    enum class StartOver { DONE, NEEDS_SIGN_IN, OFFLINE, FAILED }

    /**
     * Replaces the backup in Drive, which another install made, with a new one from this vault. The
     * caller has already made sure the person knows the old backup is deleted for good.
     */
    suspend fun startOver(): StartOver = running.withLock {
        val email = settings.settings.first().backupAccount ?: return StartOver.NEEDS_SIGN_IN
        when (val grant = auth.authorize(email)) {
            is DriveGrant.NeedsConsent -> StartOver.NEEDS_SIGN_IN
            is DriveGrant.Failed -> if (grant.offline) StartOver.OFFLINE else StartOver.FAILED
            is DriveGrant.Granted -> try {
                claim.startOver(grant.token)
                // Nothing marked as uploaded before can be trusted now.
                dao.forgetSessions()
                dao.forgetPacks()
                dao.forgetUploads()
                settings.forgetLibraryCopy()
                settings.setBackupProblem(null)
                StartOver.DONE
            } catch (e: DriveRefusal) {
                logger.w(TAG, "Drive refused a new backup, code ${e.code}")
                if (e.reason == DriveRefusal.Reason.UNAUTHORIZED) auth.discard(grant.token)
                StartOver.FAILED
            } catch (e: IOException) {
                logger.w(TAG, "A new backup was interrupted", e)
                StartOver.OFFLINE
            }
        }
    }

    /** One run at a time, whether it was asked for or came round by itself. */
    private val running = Mutex()

    /**
     * Brings Drive up to date: removes what was permanently deleted, uploads what is new, then the
     * thumbnails and the database. [onItem] is told before each upload, with how many have gone and
     * how many are still to go.
     */
    suspend fun run(onItem: suspend (done: Int, left: Int) -> Unit): BackupRun = running.withLock {
        val now = settings.settings.first()
        val email = now.backupAccount
        // Deleting from Drive carries on with backup switched off.
        if (email == null || (!now.backupEnabled && !hasRemovals())) return BackupRun.FINISHED
        var end = guarded(email) { token ->
            if (claim.isOurs(token)) removeDeleted(token) else throw OtherPhone()
        }
        if (end == null) settings.setBackupProblem(null)
        if (end == null && now.backupEnabled) {
            end = uploadAll(onItem)
                ?: guarded(email) { thumbs.sync(it) }
                ?: guarded(email) { orphans.sync(it) }
                ?: guarded(email) { library.sync(it) }
        }
        logger.i(TAG, "Backup run ended: ${end ?: BackupRun.FINISHED}")
        end ?: BackupRun.FINISHED
    }

    private class OtherPhone : Exception()

    private suspend fun removeDeleted(token: String) {
        dao.removals().forEach { item ->
            currentCoroutineContext().ensureActive()
            listOfNotNull(item.driveMediaFileId, item.driveOriginalFileId).forEach { drive.delete(token, it) }
            dao.forgetSessionsOf(item.id)
            dao.forgetCopies(item.id)
        }
    }

    /** Runs a step that isn't about one item. Null if it worked; otherwise how the run ends. */
    private suspend fun guarded(email: String, step: suspend (token: String) -> Unit): BackupRun? =
        when (val grant = auth.authorize(email)) {
            is DriveGrant.NeedsConsent -> stop(DriveCheck.NEEDS_SIGN_IN)
            is DriveGrant.Failed -> BackupRun.RETRY
            is DriveGrant.Granted -> try {
                step(grant.token)
                null
            } catch (_: OtherPhone) {
                stop(DriveCheck.OTHER_PHONE)
            } catch (e: DriveRefusal) {
                logger.w(TAG, "Drive refused, code ${e.code}")
                when (e.reason) {
                    DriveRefusal.Reason.FULL -> stop(DriveCheck.DRIVE_FULL)
                    DriveRefusal.Reason.FORBIDDEN -> stop(DriveCheck.DRIVE_OFF)
                    DriveRefusal.Reason.UNAUTHORIZED -> {
                        auth.discard(grant.token)
                        BackupRun.RETRY
                    }
                    else -> BackupRun.RETRY
                }
            } catch (e: IOException) {
                logger.w(TAG, "Backup interrupted", e)
                BackupRun.RETRY
            }
        }

    /** Null once nothing is left that can be uploaded now. */
    private suspend fun uploadAll(onItem: suspend (done: Int, left: Int) -> Unit): BackupRun? {
        var done = 0
        var refusedTokens = 0
        var end: BackupRun? = null
        var more = true
        while (more && end == null) {
            currentCoroutineContext().ensureActive()
            val now = settings.settings.first()
            val email = now.backupAccount?.takeIf { now.backupEnabled }
            val item = email?.let { dao.next(clock.nowMillis(), MAX_ATTEMPTS) }
            if (email == null || item == null) {
                more = false
            } else {
                onItem(done, dao.observeWaiting().first())
                when (val step = step(email, item)) {
                    Step.Done -> done++
                    Step.NewToken -> if (++refusedTokens > 1) end = stop(DriveCheck.NEEDS_SIGN_IN)
                    Step.Next -> Unit
                    Step.Later -> end = BackupRun.RETRY
                    is Step.Stop -> end = stop(step.problem)
                }
            }
        }
        return end
    }

    /** What became of one item, and so what the run does next. */
    private sealed interface Step {
        data object Done : Step

        /** Drive refused the token; a fresh one may be accepted. */
        data object NewToken : Step

        /** This item failed; carry on with the others. */
        data object Next : Step

        data object Later : Step

        data class Stop(val problem: DriveCheck) : Step
    }

    private suspend fun step(email: String, item: ItemEntity): Step = when (val grant = auth.authorize(email)) {
        is DriveGrant.NeedsConsent -> Step.Stop(DriveCheck.NEEDS_SIGN_IN)
        is DriveGrant.Failed -> Step.Later
        is DriveGrant.Granted -> try {
            upload(grant.token, item)
            Step.Done
        } catch (e: DriveRefusal) {
            logger.w(TAG, "Upload refused, code ${e.code}")
            refused(e, grant.token, item)
        } catch (e: IOException) {
            if (sourceOf(item).exists()) {
                logger.w(TAG, "Upload interrupted", e)
                Step.Later
            } else {
                failed(item, "file missing")
                Step.Next
            }
        }
    }

    private suspend fun refused(e: DriveRefusal, token: String, item: ItemEntity): Step = when (e.reason) {
        DriveRefusal.Reason.UNAUTHORIZED -> {
            auth.discard(token)
            Step.NewToken
        }
        DriveRefusal.Reason.FULL -> Step.Stop(DriveCheck.DRIVE_FULL)
        DriveRefusal.Reason.FORBIDDEN -> Step.Stop(DriveCheck.DRIVE_OFF)
        else -> {
            failed(item, "drive ${e.code}")
            Step.Next
        }
    }

    private suspend fun stop(problem: DriveCheck): BackupRun {
        settings.setBackupProblem(problem)
        return BackupRun.STOPPED
    }

    /** Waits longer after each failure of the same item. */
    private suspend fun failed(item: ItemEntity, reason: String) {
        val wait = (FIRST_WAIT_MS shl item.attemptCount.coerceIn(0, MAX_DOUBLINGS)).coerceAtMost(LONGEST_WAIT_MS)
        dao.markFailed(item.id, reason, clock.nowMillis() + wait)
    }

    private fun sourceOf(item: ItemEntity): File = files.mediaFile(ItemId(item.id), item.mediaExt)

    private suspend fun upload(token: String, item: ItemEntity) {
        val id = ItemId(item.id)
        val media = sourceOf(item)
        val mediaId =
            put(token, item, UploadFileRole.MEDIA, media, DriveLayout.mediaName(id, item.mediaExt), item.mediaMd5)
        val originalExt = item.originalExt
        val originalId = if (originalExt == null) {
            null
        } else {
            val original = files.originalFile(id, originalExt)
            put(
                token,
                item,
                UploadFileRole.ORIGINAL,
                original,
                DriveLayout.originalName(id, originalExt),
                item.originalMd5
            )
        }
        if (dao.markBackedUp(item.id, item.mediaMd5, mediaId, originalId) == 0) return
        // The file was compressed since it was last uploaded; the earlier copy is no longer wanted.
        listOfNotNull(
            item.driveMediaFileId?.takeIf { it != mediaId },
            item.driveOriginalFileId?.takeIf { it != originalId }
        ).forEach { drive.delete(token, it) }
    }

    /** Uploads one file, picking up where an earlier try stopped. Returns its id in Drive. */
    private suspend fun put(
        token: String,
        item: ItemEntity,
        role: UploadFileRole,
        source: File,
        name: String,
        knownMd5: String?
    ): String {
        // A file that has gone surfaces as an IOException from here on.
        val total = source.length()
        val md5 = knownMd5?.takeIf { it.isNotEmpty() } ?: withContext(dispatchers.io) { files.computeMd5(source) }
        var session = sessions.get(item.id, role.name)?.takeIf { it.totalBytes == total }
        var progress: UploadProgress? = null
        if (session != null) {
            progress = try {
                drive.progress(token, session.sessionUri, total)
            } catch (e: DriveRefusal) {
                if (e.reason != DriveRefusal.Reason.SESSION_GONE) throw e
                null
            }
        }
        if (progress == null) {
            sessions.delete(item.id, role.name)
            // It may have arrived on a try whose answer was lost.
            val there = drive.find(token, name)
            if (there != null) {
                if (there.md5Checksum.equals(md5, ignoreCase = true)) return there.id
                drive.delete(token, there.id)
            }
            val uri = drive.startUpload(token, name, mimeOf(source), total, properties(item))
            session = UploadSessionEntity(item.id, role, uri, clock.nowMillis(), 0, total)
            sessions.upsert(session)
            progress = UploadProgress.Partial(0)
        }
        val uri = session!!.sessionUri
        while (progress is UploadProgress.Partial) {
            currentCoroutineContext().ensureActive()
            progress = drive.send(token, uri, source, progress.received, total)
            if (progress is UploadProgress.Partial) sessions.upsert(session.copy(bytesConfirmed = progress.received))
        }
        val file = (progress as UploadProgress.Complete).file
        sessions.delete(item.id, role.name)
        if (!file.md5Checksum.equals(md5, ignoreCase = true)) {
            drive.delete(token, file.id)
            throw DriveRefusal(DriveRefusal.Reason.REJECTED, CHECKSUM_MISMATCH)
        }
        return file.id
    }

    private fun mimeOf(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"

    /** Enough to rebuild an item without the database. No file names or places. */
    private fun properties(item: ItemEntity): Map<String, String> = buildMap {
        put(DriveLayout.Props.ITEM_ID, item.id)
        put(DriveLayout.Props.KIND, item.kind.name)
        item.capturedAt?.let { put(DriveLayout.Props.CAPTURED_AT, it.toString()) }
        put(DriveLayout.Props.MIME, item.mime)
        put(DriveLayout.Props.SHA256, item.sourceSha256)
        put(DriveLayout.Props.SCHEMA, DriveLayout.APP_PROPERTIES_SCHEMA)
    }

    private companion object {
        const val TAG = "NookDrive"
        const val MAX_ATTEMPTS = 10
        const val FIRST_WAIT_MS = 60_000L
        const val LONGEST_WAIT_MS = 6 * 60 * 60_000L
        const val MAX_DOUBLINGS = 10

        /** Not an HTTP status; marks a copy that arrived damaged. */
        const val CHECKSUM_MISMATCH = 0
    }
}
