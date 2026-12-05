package io.github.kibyte_crew.nook.media

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.media.KeptDetail
import io.github.kibyte_crew.nook.data.media.KeptReason
import io.github.kibyte_crew.nook.data.media.PhotoProcessor
import io.github.kibyte_crew.nook.data.media.ProcessingResult
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Turns a photo into an ordinary still WebP (full resolution), keeping date, place and
 * camera. WebP holds neither HDR nor motion, so Ultra HDR and motion photos lose both.
 */
class AndroidPhotoProcessor @Inject constructor(@ApplicationContext private val context: Context) : PhotoProcessor {
    override fun process(source: File, workDir: File, level: CompressionLevel): ProcessingResult = try {
        val format = PhotoBytes.format(source)
        when {
            // GIF, WebP, RAW and anything unknown.
            format == PhotoBytes.Format.OTHER -> ProcessingResult.Kept(KeptReason.FORMAT)
            format == PhotoBytes.Format.PNG && PhotoBytes.isAnimatedPng(source) ->
                ProcessingResult.Kept(KeptReason.ANIMATED)
            else -> convert(source, workDir, if (level == CompressionLevel.HIGH) HIGH_QUALITY else MEDIUM_QUALITY)
        }
    } catch (_: IOException) {
        ProcessingResult.Kept(KeptReason.UNREADABLE)
    } catch (_: OutOfMemoryError) {
        ProcessingResult.Kept(KeptReason.UNREADABLE)
    }

    private fun convert(source: File, workDir: File, quality: Int): ProcessingResult {
        var animated = false
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            animated = info.isAnimated
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = scaleFor(info.size.width, info.size.height)
            if (scale < 1) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
        }
        try {
            if (animated) return ProcessingResult.Kept(KeptReason.ANIMATED)
            val output = File(workDir, "photo.webp")
            val encoded = FileOutputStream(output).use { out ->
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, out).also { out.fd.sync() }
            }
            return when {
                !encoded -> ProcessingResult.Kept(KeptReason.UNREADABLE)
                !copyMetadata(source, output) -> ProcessingResult.Kept(KeptReason.METADATA)
                output.length() >= source.length() ->
                    ProcessingResult.Kept(KeptReason.NOT_SMALLER, KeptDetail(resultBytes = output.length()))
                else -> ProcessingResult.Replaced(output, "webp", bitmap.width, bitmap.height)
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Copies the tags and reads them back. False means something would be lost. */
    private fun copyMetadata(source: File, output: File): Boolean {
        val from = ExifInterface(source)
        val values = COPIED_TAGS.mapNotNull { tag -> from.getAttribute(tag)?.let { tag to it } }
        if (values.isEmpty()) return true
        ExifInterface(output).apply {
            values.forEach { (tag, value) -> setAttribute(tag, value) }
            // The decoder has already turned the pixels the right way up.
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            saveAttributes()
        }
        val written = ExifInterface(output)
        return ESSENTIAL_TAGS.all { tag -> from.getAttribute(tag) == null || written.getAttribute(tag) != null }
    }

    /** Below 1 only for pictures too large for WebP or for the memory that is free. */
    private fun scaleFor(width: Int, height: Int): Double {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val maxPixels = memory.availMem.toDouble() / MEMORY_SHARE / BYTES_PER_PIXEL
        val byMemory = sqrt(maxPixels / (width.toDouble() * height))
        val bySide = MAX_SIDE.toDouble() / max(width, height)
        return min(1.0, min(byMemory, bySide))
    }

    private companion object {
        const val HIGH_QUALITY = 90
        const val MEDIUM_QUALITY = 80
        const val MAX_SIDE = 16_383
        const val MEMORY_SHARE = 4
        const val BYTES_PER_PIXEL = 4

        val ESSENTIAL_TAGS = listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL
        )

        val COPIED_TAGS = ESSENTIAL_TAGS + listOf(
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_LENS_MODEL
        )
    }
}
