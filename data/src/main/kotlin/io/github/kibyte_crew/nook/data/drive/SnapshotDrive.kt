package io.github.kibyte_crew.nook.data.drive

import java.io.File

/** What keeping copies of the database needs from Drive. */
interface SnapshotDrive {
    suspend fun upload(
        token: String,
        name: String,
        mime: String,
        file: File,
        md5: String,
        props: Map<String, String> = emptyMap()
    ): String

    /** Newest first. */
    suspend fun snapshots(token: String): List<DriveFile>

    suspend fun delete(token: String, id: String)
}
