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

/** Why a photo was left exactly as imported. */
enum class KeptReason { FORMAT, ANIMATED, NOT_SMALLER, METADATA, UNREADABLE }

sealed interface PhotoResult {
    /** [file] should replace the stored photo, under the extension [ext]. */
    data class Replaced(val file: File, val ext: String, val width: Int, val height: Int) : PhotoResult

    data class Kept(val reason: KeptReason) : PhotoResult
}

/** Implemented in `:media`. Writes only inside [workDir]; never touches [source]. */
fun interface PhotoProcessor {
    fun process(source: File, workDir: File): PhotoResult
}
