package io.github.kibyte_crew.nook.data.repository

import android.graphics.Bitmap
import androidx.exifinterface.media.ExifInterface
import io.github.kibyte_crew.nook.data.FakeClock
import java.io.File
import java.util.TimeZone
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExifLendStampTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `a type whose location cannot be removed is converted`() {
        val file = File(tmp.root, "a.heic")
        file.outputStream().use {
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }

        val lent = ExifLendStamp(FakeClock()).apply(file, "image/heic")

        assertEquals("jpg", lent?.extension)
    }

    @Test
    fun `stamp sets the date to now and drops location`() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val file = File(tmp.root, "a.jpg")
        file.outputStream().use {
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2001:02:03 04:05:06")
            setLatLong(17.4, 78.4)
            saveAttributes()
        }

        ExifLendStamp(FakeClock(wall = 1_700_000_000_000)).apply(file, "image/jpeg")

        val exif = ExifInterface(file)
        assertEquals("2023:11:14 22:13:20", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        assertNull(exif.latLong)
    }
}
