package io.github.kibyte_crew.nook.data.drive

import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.PackId

/**
 * Drive `appDataFolder` naming. The REST client is not built yet; only this package
 * may make HTTP calls.
 */
object DriveLayout {
    const val SPACE = "appDataFolder"
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val APP_PROPERTIES_SCHEMA = "1"
    const val DEVICE_FILE = "device.json"
    const val SNAPSHOTS_TO_KEEP = 3
    const val SNAPSHOT_PREFIX = "db_"
    const val ROLE_SNAPSHOT = "library"

    fun mediaName(id: ItemId, ext: String) = "m_$id.$ext"

    fun originalName(id: ItemId, ext: String) = "o_$id.$ext"

    fun thumbPackName(id: PackId) = "t_$id.zip"

    fun snapshotName(epochMillis: Long) = "$SNAPSHOT_PREFIX$epochMillis.sqlite.gz"

    /** Keys written to every media file's appProperties so items can be rebuilt without the DB. */
    object Props {
        const val ITEM_ID = "itemId"
        const val KIND = "kind"
        const val CAPTURED_AT = "capturedAt"
        const val MIME = "mime"
        const val SHA256 = "sha256"
        const val SCHEMA = "schema"
        const val ROLE = "role"
    }
}
