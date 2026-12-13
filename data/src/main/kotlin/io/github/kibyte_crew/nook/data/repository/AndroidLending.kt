package io.github.kibyte_crew.nook.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import io.github.kibyte_crew.nook.data.common.Clock
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Lent copies, in a folder of their own with a name that says nothing about Nook. Needs no permission. */
class AndroidSharedMedia(private val context: Context) : SharedMedia {
    private val resolver get() = context.contentResolver

    override fun create(name: String, mime: String, video: Boolean): String? {
        val folder = (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/$FOLDER"
        val collection = if (video) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return try {
            resolver.insert(collection, values)?.toString()
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    override fun write(uri: String, source: File): Boolean = try {
        val target = Uri.parse(uri)
        val output = resolver.openOutputStream(target)
        if (output == null) {
            false
        } else {
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(target, published, null, null) > 0
        }
    } catch (_: IOException) {
        false
    } catch (_: IllegalStateException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    } catch (_: SecurityException) {
        false
    }

    override fun delete(uri: String): Boolean = try {
        // No rows means it is already gone.
        resolver.delete(Uri.parse(uri), null, null)
        true
    } catch (_: SecurityException) {
        // Not Nook's any more, so there is nothing it can do.
        true
    } catch (_: IllegalStateException) {
        // Shared storage is unavailable for now.
        false
    }

    private companion object {
        const val FOLDER = "Temporary"
    }
}

/**
 * Dates a lent photo now, so it is at the top of a picker, and takes its location out. A type
 * whose location can't be edited is lent as a JPEG made from its pixels, which carries none.
 */
class ExifLendStamp(private val clock: Clock) : LendStamp {
    override fun apply(file: File, mime: String): File? {
        // A GIF holds no location, and converting it would stop it moving.
        if (!mime.startsWith("image/") || mime == "image/gif") return file
        return try {
            val target = if (mime in WRITABLE) file else toJpeg(file)
            val exif = ExifInterface(target)
            val now = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date(clock.nowMillis()))
            DATES.forEach { exif.setAttribute(it, now) }
            OFFSETS.forEach { exif.setAttribute(it, null) }
            LOCATION.forEach { exif.setAttribute(it, null) }
            // Can hold a second copy of the location.
            exif.setAttribute(ExifInterface.TAG_XMP, null)
            exif.saveAttributes()
            target
        } catch (_: IOException) {
            // Better not lent than lent with where it was taken.
            null
        } catch (_: RuntimeException) {
            // A damaged file.
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun toJpeg(file: File): File {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(file.readBytes()))) {
                decoder,
                _,
                _
            ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val target = File(file.parentFile, "${file.nameWithoutExtension}-lent.jpg")
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        bitmap.recycle()
        return target
    }

    private companion object {
        const val QUALITY = 95
        val WRITABLE = setOf("image/jpeg", "image/png", "image/webp")
        val DATES = listOf(
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED
        )
        val OFFSETS = listOf(
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_OFFSET_TIME_DIGITIZED
        )

        // Listed one by one: reading them by reflection would break once R8 has renamed things.
        val LOCATION = listOf(
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_AREA_INFORMATION,
            ExifInterface.TAG_GPS_DEST_LATITUDE,
            ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
            ExifInterface.TAG_GPS_DEST_LONGITUDE,
            ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
            ExifInterface.TAG_GPS_IMG_DIRECTION,
            ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
            ExifInterface.TAG_GPS_SPEED,
            ExifInterface.TAG_GPS_SPEED_REF
        )
    }
}
