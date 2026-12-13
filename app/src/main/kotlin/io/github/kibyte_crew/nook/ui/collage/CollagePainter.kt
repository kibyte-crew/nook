package io.github.kibyte_crew.nook.ui.collage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** Everything about how the collage looks, apart from the photos themselves. */
internal data class CollageStyle(
    /** Gap and corner radius, as fractions of the width. */
    val gap: Float = 0.02f,
    val corner: Float = 0.02f,
    val colour: Int = 0xFF000000.toInt(),
    /** A card around the collage with the month written under it. */
    val card: Boolean = false
)

/** The part of a [width] by [height] output the photos go in. */
internal fun photoArea(width: Float, height: Float, style: CollageStyle): Rect = if (style.card) {
    val edge = width * CARD_EDGE
    Rect(edge, edge, width - edge, height - width * CARD_FOOT)
} else {
    Rect(0f, 0f, width, height)
}

/** Draws the collage. The preview and the saved picture both come from here, so they match. */
internal fun paint(
    canvas: Canvas,
    width: Float,
    height: Float,
    cells: List<Rect>,
    photos: List<Bitmap>,
    framings: List<Framing>,
    style: CollageStyle,
    month: String,
    font: Typeface?
) {
    canvas.drawColor(style.colour)
    val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val radius = width * style.corner
    placed(cells, photoArea(width, height, style), width * style.gap).forEachIndexed { index, cell ->
        val photo = photos.getOrNull(index) ?: return@forEachIndexed
        val drawn = covering(cell, Size(photo.width.toFloat(), photo.height.toFloat()), framings[index])
        val saved = canvas.save()
        canvas.clipPath(
            Path().apply {
                addRoundRect(RectF(cell.left, cell.top, cell.right, cell.bottom), radius, radius, Path.Direction.CW)
            }
        )
        canvas.drawBitmap(photo, null, RectF(drawn.left, drawn.top, drawn.right, drawn.bottom), smooth)
        canvas.restoreToCount(saved)
    }
    if (style.card) {
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark(style.colour)) WHITE else INK
            textAlign = Paint.Align.CENTER
            textSize = width * CARD_TEXT
            typeface = font
        }
        canvas.drawText(month.uppercase(), width / 2, height - width * CARD_FOOT / 2 + text.textSize / 3, text)
    }
}

private fun isDark(colour: Int): Boolean = androidx.core.graphics.ColorUtils.calculateLuminance(colour) < 0.4

private const val CARD_EDGE = 0.045f
private const val CARD_FOOT = 0.18f
private const val CARD_TEXT = 0.075f
private const val WHITE = 0xFFFFFFFF.toInt()
private const val INK = 0xFF1C1C1A.toInt()
