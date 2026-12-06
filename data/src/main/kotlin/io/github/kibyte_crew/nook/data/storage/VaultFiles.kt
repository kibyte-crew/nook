package io.github.kibyte_crew.nook.data.storage

import io.github.kibyte_crew.nook.data.model.ItemId
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** Result of a single-pass copy: both digests are computed while the bytes stream through. */
data class CopyResult(
    val file: File,
    val sha256: String,
    val md5: String,
    val sizeBytes: Long
)

class InsufficientSpaceException(val neededBytes: Long, val freeBytes: Long) : IOException("Not enough free space")

/**
 * Vault file layout. Everything lives in app-internal storage; nothing is written to shared
 * storage or MediaStore, except copies the user saves to the phone (ExportRepository).
 * Final files are only ever created by atomic rename out of `staging/`.
 *
 * ```
 * filesDir/vault/media/<itemId>.<ext>
 * filesDir/vault/originals/<itemId>.<ext>
 * filesDir/vault/thumbs/<itemId>.webp
 * filesDir/vault/staging/<itemId>/
 * filesDir/vault/staging/inbox/<batchId>/
 * cacheDir/remote-cache/<itemId>.<ext>
 * cacheDir/share/<random>/<name>
 * ```
 */
class VaultFiles(filesDir: File, cacheDir: File) {
    val vaultDir = File(filesDir, "vault")
    val mediaDir = File(vaultDir, "media")
    val originalsDir = File(vaultDir, "originals")
    val thumbsDir = File(vaultDir, "thumbs")
    val stagingDir = File(vaultDir, "staging")
    val inboxDir = File(stagingDir, INBOX)
    val remoteCacheDir = File(cacheDir, "remote-cache")
    val shareDir = File(cacheDir, "share")

    fun mediaFile(id: ItemId, ext: String): File = File(mediaDir, "$id.$ext")

    /** Where a file fetched back from Drive is kept. Android may clear it; it can be fetched again. */
    fun cachedFile(id: ItemId, ext: String): File = File(remoteCacheDir, "$id.$ext")

    /** The item's file if it's on this phone, whether it belongs here or was fetched back. */
    fun presentMedia(id: ItemId, ext: String): File? = mediaFile(id, ext).takeIf { it.exists() }
        ?: cachedFile(id, ext).takeIf { it.exists() }?.also { it.setLastModified(System.currentTimeMillis()) }

    /** Drops the fetched files used longest ago until they fit in [limitBytes], sparing [keep]. */
    fun trimCache(limitBytes: Long, keep: File) {
        val files = remoteCacheDir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        files.filter { it != keep }.forEach {
            if (total > limitBytes) {
                val size = it.length()
                if (it.delete()) total -= size
            }
        }
    }

    fun originalFile(id: ItemId, ext: String): File = File(originalsDir, "$id.$ext")

    fun thumbFile(id: ItemId): File = File(thumbsDir, "$id.webp")

    fun stagingDirFor(id: ItemId): File = File(stagingDir, id.value).apply { mkdirs() }

    fun inboxBatchDir(batchId: String): File = File(inboxDir, batchId).apply { mkdirs() }

    /** Streams [input] into `dir/name`, hashing on the way, and fsyncs the result. */
    fun copyWithDigests(input: InputStream, dir: File, name: String): CopyResult {
        dir.mkdirs()
        val target = File(dir, name)
        val sha = MessageDigest.getInstance("SHA-256")
        val md5 = MessageDigest.getInstance("MD5")
        var size = 0L
        try {
            FileOutputStream(target).use { out ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    sha.update(buffer, 0, read)
                    md5.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                    size += read
                }
                out.flush()
                out.fd.sync()
            }
        } catch (e: IOException) {
            target.delete()
            throw e
        }
        return CopyResult(target, sha.digest().toHex(), md5.digest().toHex(), size)
    }

    /** Copies into `staging/<itemId>/source.<ext>`. */
    fun copyIntoStaging(input: InputStream, id: ItemId, ext: String): CopyResult =
        copyWithDigests(input, stagingDirFor(id), "source.$ext")

    /** Atomically moves a staged file to `media/<itemId>.<ext>`. */
    fun commitMedia(id: ItemId, ext: String, staged: File): File = atomicMove(staged, mediaFile(id, ext))

    fun commitOriginal(id: ItemId, ext: String, staged: File): File = atomicMove(staged, originalFile(id, ext))

    fun commitThumbnail(id: ItemId, staged: File): File = atomicMove(staged, thumbFile(id))

    fun discardStaging(id: ItemId) {
        File(stagingDir, id.value).deleteRecursively()
    }

    fun deleteInboxBatch(batchId: String) {
        File(inboxDir, batchId).deleteRecursively()
    }

    /** Deletes full-size files and the thumbnail for an item. */
    fun deleteItemFiles(id: ItemId, mediaExt: String, originalExt: String?, keepThumbnail: Boolean = false) {
        mediaFile(id, mediaExt).delete()
        originalExt?.let { originalFile(id, it).delete() }
        File(remoteCacheDir, "$id.$mediaExt").delete()
        if (!keepThumbnail) thumbFile(id).delete()
    }

    fun freeSpaceBytes(): Long {
        vaultDir.mkdirs()
        return vaultDir.usableSpace
    }

    /** Throws [InsufficientSpaceException] unless [bytes] plus the safety margin fit. */
    fun requireSpaceFor(bytes: Long) {
        val free = freeSpaceBytes()
        val needed = bytes + SAFETY_MARGIN_BYTES
        if (free < needed) throw InsufficientSpaceException(needed, free)
    }

    /**
     * Startup cleanup : removes per-item staging dirs older
     * than [maxAgeMs] and every share-inbox batch left over from an earlier process, i.e. last
     * modified before [nowMs]. Pass the process start time: a share that launched the app may
     * already be copying into a new batch while this runs.
     * Returns the number of directories removed.
     */
    fun cleanupStaging(nowMs: Long, maxAgeMs: Long = STALE_STAGING_MS): Int {
        var removed = 0
        stagingDir.listFiles()?.forEach { dir ->
            if (dir.name == INBOX) return@forEach
            if (nowMs - dir.lastModified() > maxAgeMs && dir.deleteRecursively()) removed++
        }
        inboxDir.listFiles()?.forEach { batch ->
            if (batch.lastModified() < nowMs && batch.deleteRecursively()) removed++
        }
        return removed
    }

    /** Share copies are removed on next start or after one hour. */
    fun cleanupShareDir(nowMs: Long, maxAgeMs: Long = SHARE_TTL_MS) {
        shareDir.listFiles()?.forEach { if (nowMs - it.lastModified() > maxAgeMs) it.deleteRecursively() }
    }

    fun computeSha256(file: File): String = digest(file, "SHA-256")

    fun computeMd5(file: File): String = digest(file, "MD5")

    private fun digest(file: File, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().toHex()
    }

    private fun atomicMove(from: File, to: File): File {
        to.parentFile?.mkdirs()
        if (!from.renameTo(to)) {
            // Same filesystem, so rename should always work; fall back to copy only as a last resort.
            from.copyTo(to, overwrite = true)
            FileOutputStream(to, true).use { it.fd.sync() }
            from.delete()
        }
        return to
    }

    companion object {
        const val INBOX = "inbox"
        const val SAFETY_MARGIN_BYTES = 100L * 1024 * 1024
        const val STALE_STAGING_MS = 60L * 60 * 1000
        const val SHARE_TTL_MS = 60L * 60 * 1000
        private const val BUFFER_SIZE = 64 * 1024
    }
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
