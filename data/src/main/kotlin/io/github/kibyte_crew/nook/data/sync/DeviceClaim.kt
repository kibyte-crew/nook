package io.github.kibyte_crew.nook.data.sync

import android.os.Build
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.DriveLayout
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Which phone this Drive's backup belongs to, kept in `device.json`. */
@Serializable
private data class Owner(val deviceId: String, val deviceLabel: String, val claimedAt: Long, val appVersion: String)

/**
 * One phone at a time. A second phone, or a fresh install, must never write over a backup it
 * didn't make; it can only restore it.
 */
@Singleton
class DeviceClaim @Inject constructor(
    private val drive: DriveFiles,
    private val settings: SettingsRepository,
    private val files: VaultFiles,
    private val config: AppConfig,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** True if Drive's backup is this install's, claiming it first where there is none. */
    suspend fun isOurs(token: String): Boolean {
        val ours = settings.deviceId()
        val claim = drive.find(token, DriveLayout.DEVICE_FILE)
        return when {
            claim != null -> (ownerOf(drive.read(token, claim.id)) == ours).also { mine ->
                if (mine) {
                    settings.setOwnsBackup(true)
                } else {
                    logger.w(TAG, "Drive's backup is claimed by another install")
                    if (settings.settings.first().ownsBackup) settings.setPhoneReplaced(true)
                }
            }
            // A library with no owner is still someone's.
            drive.snapshots(token).isNotEmpty() -> {
                logger.w(TAG, "Drive holds an unclaimed database copy")
                false
            }
            else -> {
                claim(token, ours)
                settings.setOwnsBackup(true)
                logger.i(TAG, "Claimed the backup for this install")
                true
            }
        }
    }

    /** The name of the phone that backs up now, if one is recorded. */
    suspend fun ownerLabel(token: String): String? =
        drive.find(token, DriveLayout.DEVICE_FILE)?.let { read(drive.read(token, it.id))?.deviceLabel }

    /** Makes this install the one that backs up. Only for a restore, which has taken what is there. */
    suspend fun takeOver(token: String) {
        drive.find(token, DriveLayout.DEVICE_FILE)?.let { drive.delete(token, it.id) }
        claim(token, settings.deviceId())
        logger.i(TAG, "Took over the backup")
    }

    /**
     * Throws away whatever backup Drive holds and makes this install the one that backs up. Only for
     * someone who has agreed to lose that backup; nothing else is ever deleted from Drive here.
     */
    suspend fun startOver(token: String) {
        drive.listAll(token).forEach { drive.delete(token, it.id) }
        claim(token, settings.deviceId())
        settings.setOwnsBackup(true)
        logger.i(TAG, "Started a new backup")
    }

    private fun ownerOf(text: String): String? = read(text)?.deviceId

    private fun read(text: String): Owner? = try {
        json.decodeFromString<Owner>(text)
    } catch (_: SerializationException) {
        null
    }

    private suspend fun claim(token: String, deviceId: String) {
        val owner = Owner(deviceId, "${Build.MANUFACTURER} ${Build.MODEL}", clock.nowMillis(), config.versionName)
        val file = File(files.shareDir.parentFile, DriveLayout.DEVICE_FILE)
        val md5 = withContext(dispatchers.io) {
            file.writeText(json.encodeToString(Owner.serializer(), owner))
            files.computeMd5(file)
        }
        try {
            drive.upload(token, DriveLayout.DEVICE_FILE, "application/json", file, md5)
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val TAG = "NookDrive"
    }
}
