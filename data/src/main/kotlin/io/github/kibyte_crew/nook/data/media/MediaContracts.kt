package io.github.kibyte_crew.nook.data.media

import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.File

/** Metadata read from a staged file at import. */
data class MediaMetadata(
    val capturedAt: Long?,
    val latitude: Double?,
    val longitude: Double?,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val make: String?,
    val model: String?
)

/** Implemented in `:media`; kept here so `:data` repositories don't depend on the media module. */
interface MediaMetadataReader {
    fun read(file: File, kind: ItemKind, mime: String): MediaMetadata
}

/** WebP, long edge 512 px, quality 75; video frame at ~1 s. */
fun interface ThumbnailGenerator {
    /** Writes a thumbnail to [output]. Returns false if the source could not be decoded. */
    fun generate(source: File, kind: ItemKind, output: File): Boolean
}

/** What a picture looks like, as far as choosing highlights cares. */
data class Look(
    /** Mean, 0 to 255. */
    val brightness: Float,
    /** Variance of the edges; higher is sharper. */
    val sharpness: Float,
    /** Near copies differ in few of these bits. */
    val hash: Long
)

fun interface PictureJudge {
    /** Null if [file] can't be read as a picture. */
    fun look(file: File): Look?
}

/** How hard to compress: HIGH keeps the look closest to the original, MEDIUM saves more. */
enum class CompressionLevel { HIGH, MEDIUM }

/** Why an item was left exactly as imported. */
enum class KeptReason { FORMAT, ANIMATED, NOT_NEEDED, NOT_SMALLER, METADATA, UNREADABLE }

/** The numbers behind a [KeptReason], where there are any. */
data class KeptDetail(
    val width: Int = 0,
    val height: Int = 0,
    /** Bits per second of the source, and the rate above which it would have been compressed. */
    val bitrate: Int = 0,
    val bitrateLimit: Int = 0,
    /** Size of the compressed copy that was thrown away. */
    val resultBytes: Long = 0
)

sealed interface ProcessingResult {
    /** [file] should replace the stored one, under the extension [ext]. */
    data class Replaced(val file: File, val ext: String, val width: Int, val height: Int) : ProcessingResult

    data class Kept(val reason: KeptReason, val detail: KeptDetail = KeptDetail()) : ProcessingResult
}

/** Implemented in `:media`. Writes only inside [workDir]; never touches [source]. */
fun interface PhotoProcessor {
    fun process(source: File, workDir: File, level: CompressionLevel): ProcessingResult
}

/** Implemented in `:media`, with the same rules as [PhotoProcessor]. Cancellable. */
fun interface VideoProcessor {
    suspend fun process(
        source: File,
        workDir: File,
        level: CompressionLevel,
        onProgress: (percent: Int) -> Unit
    ): ProcessingResult
}
