package io.github.kibyte_crew.nook.media

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class MetadataParsingTest {
    private fun date(value: String, offset: String?) = AndroidMediaMetadataReader.parseExifDate(value, offset)

    @Test
    fun `EXIF date honours the offset tag`() {
        assertEquals(1_701_684_000_000, date("2023:12:04 15:30:00", "+05:30"))
        assertEquals(1_701_703_800_000, date("2023:12:04 15:30:00", "+00:00"))
    }

    @Test
    fun `unknown or malformed dates are ignored`() {
        assertNull(date("0000:00:00 00:00:00", null))
        assertNull(date("not a date", null))
        assertNull(AndroidMediaMetadataReader.parseVideoDate("19040101T000000.000Z"))
    }

    @Test
    fun `video location is read from ISO 6709`() {
        assertEquals(37.422 to -122.0841, AndroidMediaMetadataReader.parseIso6709("+37.4220-122.0841/"))
        assertNull(AndroidMediaMetadataReader.parseIso6709("+99.0000-122.0841/"))
        assertNull(AndroidMediaMetadataReader.parseIso6709(""))
    }
}
