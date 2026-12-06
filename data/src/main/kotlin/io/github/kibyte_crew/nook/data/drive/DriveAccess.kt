package io.github.kibyte_crew.nook.data.drive

import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.DriveCheck
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.sync.DeviceClaim
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Tries the connected account against Drive and remembers how it went. */
@Singleton
class DriveAccess @Inject constructor(
    private val auth: DriveAuth,
    private val api: DriveApi,
    private val settings: SettingsRepository,
    private val claim: DeviceClaim,
    private val clock: Clock
) {
    /** [closed] marks a check made while Nook wasn't on screen. Does nothing with no account. */
    suspend fun check(closed: Boolean = false) {
        val email = settings.settings.first().backupAccount ?: return
        settings.recordDriveCheck(attempt(email), clock.nowMillis(), closed)
    }

    /** Only an install that has held the backup looks; a new one has nothing to lose. */
    private suspend fun replaced(token: String): Boolean = settings.settings.first().ownsBackup &&
        try {
            !claim.isOurs(token)
        } catch (_: IOException) {
            false
        } catch (_: DriveRefusal) {
            false
        }

    private suspend fun attempt(email: String, retried: Boolean = false): DriveCheck =
        when (val grant = auth.authorize(email)) {
            is DriveGrant.NeedsConsent -> DriveCheck.NEEDS_SIGN_IN
            is DriveGrant.Failed -> if (grant.offline) DriveCheck.OFFLINE else DriveCheck.FAILED
            is DriveGrant.Granted -> when (api.ping(grant.token)) {
                DriveReply.OK -> if (replaced(grant.token)) DriveCheck.OTHER_PHONE else DriveCheck.OK
                DriveReply.FORBIDDEN -> DriveCheck.DRIVE_OFF
                DriveReply.OFFLINE -> DriveCheck.OFFLINE
                DriveReply.ERROR -> DriveCheck.FAILED
                DriveReply.UNAUTHORIZED -> if (retried) {
                    DriveCheck.NEEDS_SIGN_IN
                } else {
                    auth.discard(grant.token)
                    attempt(email, retried = true)
                }
            }
        }
}
