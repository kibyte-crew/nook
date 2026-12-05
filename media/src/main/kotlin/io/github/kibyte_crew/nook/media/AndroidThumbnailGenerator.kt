package io.github.kibyte_crew.nook.media

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import io.github.kibyte_crew.nook.data.media.ThumbnailGenerator
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/** WebP thumbnails, long edge 512 px, quality 75. Video frame at ~1 s (first frame if shorter). */
class AndroidThumbnailGenerator @Inject constructor() : ThumbnailGenerator {
    override fun generate(source: File, kind: ItemKind, output: File): Boolean {
        val bitmap = when (kind) {
            ItemKind.PHOTO -> decodePhoto(source)
            ItemKind.VIDEO -> decodeVideoFrame(source)
        } ?: return false
        return try {
            output.parentFile?.mkdirs()
            FileOutputStream(output).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, QUALITY, out)
                out.fd.sync()
                ok
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** ImageDecoder applies EXIF rotation and decodes straight to the target size (no full-size bitmap). */
    private fun decodePhoto(source: File): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            val (w, h) = scaled(info.size.width, info.size.height)
            decoder.setTargetSize(w, h)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }
    }.getOrNull()

    private fun decodeVideoFrame(source: File): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(source.path)
            val durationMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            val atUs = if (durationMs >= 2_000) 1_000_000L else 0L
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val frame = if (w > 0 && h > 0) {
                val (tw, th) = scaled(w, h)
                r.getScaledFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, tw, th)
            } else {
                r.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame ?: r.frameAtTime
        } catch (_: RuntimeException) {
            null
        } finally {
            r.release()
        }
    }

    internal companion object {
        const val LONG_EDGE = 512
        const val QUALITY = 75

        /** Scales so the long edge is at most [LONG_EDGE]; never upscales. */
        fun scaled(width: Int, height: Int): Pair<Int, Int> {
            val longEdge = max(width, height)
            if (longEdge <= LONG_EDGE) return width to height
            val f = LONG_EDGE.toDouble() / longEdge
            return (width * f).roundToInt().coerceAtLeast(1) to (height * f).roundToInt().coerceAtLeast(1)
        }
    }
}
