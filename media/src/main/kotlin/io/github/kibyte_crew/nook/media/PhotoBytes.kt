package io.github.kibyte_crew.nook.media

import java.io.File
import java.io.RandomAccessFile

/** What can be told about a photo from its bytes, without decoding it. */
internal object PhotoBytes {
    enum class Format { JPEG, PNG, HEIF, OTHER }

    fun format(file: File): Format {
        val head = ByteArray(HEADER)
        val read = file.inputStream().use { it.read(head) }
        if (read < HEADER) return Format.OTHER
        return when {
            head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() -> Format.JPEG
            head[0] == 0x89.toByte() && ascii(head, 1, 3) == "PNG" -> Format.PNG
            ascii(head, 4, 4) == "ftyp" && ascii(head, 8, 4) in STILL_HEIF_BRANDS -> Format.HEIF
            else -> Format.OTHER
        }
    }

    /** An animated PNG, which would lose all but its first frame. */
    fun isAnimatedPng(file: File): Boolean = indexOf(file, "acTL") >= 0

    /** First position of the ASCII [needle], reading the file in pieces. */
    fun indexOf(file: File, needle: String): Long {
        val target = needle.toByteArray(Charsets.US_ASCII)
        val buffer = ByteArray(CHUNK)
        RandomAccessFile(file, "r").use { raf ->
            var start = 0L
            while (start + target.size <= raf.length()) {
                raf.seek(start)
                val length = minOf(buffer.size.toLong(), raf.length() - start).toInt()
                raf.readFully(buffer, 0, length)
                for (i in 0..length - target.size) {
                    if (target.indices.all { buffer[i + it] == target[it] }) return start + i
                }
                // Pieces overlap, so a match across two of them is still found.
                start += length - target.size + 1
            }
        }
        return -1
    }

    private fun ascii(bytes: ByteArray, from: Int, length: Int) = String(bytes, from, length, Charsets.US_ASCII)

    private const val HEADER = 12
    private const val CHUNK = 64 * 1024
    private val STILL_HEIF_BRANDS = setOf("heic", "heix", "heim", "heis", "mif1")
}
