package io.github.kibyte_crew.nook.media

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import io.github.kibyte_crew.nook.data.media.MediaMetadata
import io.github.kibyte_crew.nook.data.media.MediaMetadataReader
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.File
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

/** Reads capture date, GPS, dimensions and duration at import. */
class AndroidMediaMetadataReader @Inject constructor() : MediaMetadataReader {
    override fun read(file: File, kind: ItemKind, mime: String): MediaMetadata = when (kind) {
        ItemKind.PHOTO -> readPhoto(file)
        ItemKind.VIDEO -> readVideo(file)
    }

    private fun readPhoto(file: File): MediaMetadata {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val exif = runCatching { ExifInterface(file) }.getOrNull()
        var width = bounds.outWidth
        var height = bounds.outHeight
        if (exif?.rotationDegrees == 90 || exif?.rotationDegrees == 270) {
            width = bounds.outHeight
            height = bounds.outWidth
        }
        val latLong = exif?.latLong
        return MediaMetadata(
            capturedAt = exif?.let(::exifDateTime),
            latitude = latLong?.getOrNull(0),
            longitude = latLong?.getOrNull(1),
            width = width,
            height = height,
            durationMs = null,
            make = exif?.getAttribute(ExifInterface.TAG_MAKE),
            model = exif?.getAttribute(ExifInterface.TAG_MODEL)
        )
    }

    /** ExifInterface's own date getters are library-private, so the tags are parsed here. */
    private fun exifDateTime(exif: ExifInterface): Long? = EXIF_DATE_TAGS.firstNotNullOfOrNull { (dateTag, offsetTag) ->
        exif.getAttribute(dateTag)?.let { parseExifDate(it, exif.getAttribute(offsetTag)) }
    }

    private fun readVideo(file: File): MediaMetadata {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.path)
            val rotation = r.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0
            val w = r.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: 0
            val h = r.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: 0
            val (width, height) = if (rotation == 90 || rotation == 270) h to w else w to h
            val location = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let(::parseIso6709)
            MediaMetadata(
                capturedAt = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)?.let(::parseVideoDate),
                latitude = location?.first,
                longitude = location?.second,
                width = width,
                height = height,
                durationMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                make = null,
                model = null
            )
        } finally {
            r.release()
        }
    }

    private fun MediaMetadataRetriever.int(key: Int): Int? = extractMetadata(key)?.toIntOrNull()

    internal companion object {
        /** MediaMetadataRetriever dates look like `20231204T153000.000Z`; 1904/1970 epochs mean "unknown". */
        fun parseVideoDate(value: String): Long? {
            val patterns = listOf("yyyyMMdd'T'HHmmss.SSS'Z'", "yyyyMMdd'T'HHmmss'Z'", "yyyyMMdd'T'HHmmss")
            val utc = TimeZone.getTimeZone("UTC")
            return patterns.firstNotNullOfOrNull { parseOrNull(it, value, utc) }?.takeIf { it > MIN_PLAUSIBLE_MS }
        }

        /**
         * EXIF dates look like `2023:12:04 15:30:00`. Without an offset tag such as `+05:30` the
         * time is the camera's local time, read here in the phone's zone.
         */
        fun parseExifDate(value: String, offset: String?): Long? {
            val zone = offset?.takeIf { OFFSET.matches(it) }
                ?.let { TimeZone.getTimeZone("GMT$it") } ?: TimeZone.getDefault()
            return parseOrNull("yyyy:MM:dd HH:mm:ss", value, zone)?.takeIf { it > MIN_PLAUSIBLE_MS }
        }

        private fun parseOrNull(pattern: String, value: String, zone: TimeZone): Long? = try {
            SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }.parse(value)?.time
        } catch (_: ParseException) {
            null
        }

        /** ISO 6709 location such as `+37.4220-122.0841/` or `+37.4220-122.0841+012.3/`. */
        fun parseIso6709(value: String): Pair<Double, Double>? {
            val m = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(value) ?: return null
            val (lat, lon) = m.destructured.toList().map { it.toDouble() }
            return (lat to lon).takeIf { lat in -90.0..90.0 && lon in -180.0..180.0 }
        }

        private val OFFSET = Regex("""[+-]\d{2}:\d{2}""")

        private val EXIF_DATE_TAGS = listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL to ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED to ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_DATETIME to ExifInterface.TAG_OFFSET_TIME
        )

        private const val MIN_PLAUSIBLE_MS = 86_400_000L // after 1970-01-02
    }
}
