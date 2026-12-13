package io.github.kibyte_crew.nook.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.scale
import io.github.kibyte_crew.nook.data.media.Look
import io.github.kibyte_crew.nook.data.media.PictureJudge
import java.io.File
import javax.inject.Inject

private const val SIDE = 128
private const val HASH_WIDTH = 9
private const val HASH_HEIGHT = 8

/** Plain sums over a small grey copy; no model. */
class AndroidPictureJudge @Inject constructor() : PictureJudge {
    override fun look(file: File): Look? {
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return null
        val grey = grey(bitmap, SIDE, SIDE)
        var sum = 0.0
        var squares = 0.0
        var count = 0
        for (y in 1 until SIDE - 1) {
            for (x in 1 until SIDE - 1) {
                val at = y * SIDE + x
                val edge = 4 * grey[at] - grey[at - 1] - grey[at + 1] - grey[at - SIDE] - grey[at + SIDE]
                sum += edge
                squares += edge.toDouble() * edge
                count++
            }
        }
        val mean = sum / count

        // One bit for each pair of neighbours: whether it gets brighter to the right.
        val small = grey(bitmap, HASH_WIDTH, HASH_HEIGHT)
        var hash = 0L
        for (y in 0 until HASH_HEIGHT) {
            for (x in 0 until HASH_WIDTH - 1) {
                val at = y * HASH_WIDTH + x
                hash = (hash shl 1) or (if (small[at + 1] > small[at]) 1L else 0L)
            }
        }
        return Look(grey.average().toFloat(), (squares / count - mean * mean).toFloat(), hash)
    }

    private fun grey(bitmap: Bitmap, width: Int, height: Int): IntArray {
        val scaled = bitmap.scale(width, height)
        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        return IntArray(pixels.size) {
            val c = pixels[it]
            (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }
    }
}
