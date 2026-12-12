package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.storage.InsufficientSpaceException
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.storage.toHex
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class ModelFiles(val detector: File, val recognizer: File)

enum class DownloadResult { OK, OFFLINE, NO_SPACE, BAD_FILE }

/** The downloaded models. A file is only ever under its real name once it matches the app's checksum. */
class ModelStore(
    private val dir: File,
    private val set: ModelSet,
    private val http: OkHttpClient,
    private val files: VaultFiles,
    private val dispatchers: AppDispatchers
) {
    fun installed(): ModelFiles? = if (set.files.all(::present)) {
        ModelFiles(File(dir, ModelManifest.DETECTOR), File(dir, ModelManifest.RECOGNIZER))
    } else {
        null
    }

    private fun present(model: ModelFile) = File(dir, model.name).length() == model.bytes

    /** [onProgress] runs from 0 to 1 over all files. */
    suspend fun download(onProgress: (Float) -> Unit): DownloadResult = withContext(dispatchers.io) {
        val total = set.files.sumOf { it.bytes }
        var done = 0L
        try {
            files.requireSpaceFor(set.files.filterNot(::present).sumOf { it.bytes })
            dir.mkdirs()
            for (model in set.files) {
                if (!present(model)) {
                    val good = fetch(model) { onProgress((done + it).toFloat() / total) }
                    if (!good) return@withContext DownloadResult.BAD_FILE
                }
                done += model.bytes
                onProgress(done.toFloat() / total)
            }
            DownloadResult.OK
        } catch (_: InsufficientSpaceException) {
            DownloadResult.NO_SPACE
        } catch (_: IOException) {
            DownloadResult.OFFLINE
        }
    }

    /** False if what arrived isn't the file the app expects. */
    private suspend fun fetch(model: ModelFile, onBytes: (Long) -> Unit): Boolean = withContext(dispatchers.io) {
        val part = File(dir, "${model.name}.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var size = 0L
            http.newCall(Request.Builder().url(model.url).build()).execute().use { response ->
                // Not there, or not allowed: asking again by itself would get the same answer.
                if (response.code in CLIENT_ERRORS) return@withContext false
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                part.outputStream().use { out ->
                    val input = response.body.byteStream()
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (size <= model.bytes) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                        size += read
                        onBytes(size.coerceAtMost(model.bytes))
                    }
                }
            }
            size == model.bytes && digest.digest().toHex() == model.sha256 && part.renameTo(File(dir, model.name))
        } finally {
            part.delete()
        }
    }

    fun delete() {
        dir.deleteRecursively()
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        val CLIENT_ERRORS = 400..499
    }
}
