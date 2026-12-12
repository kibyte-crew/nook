package io.github.kibyte_crew.nook.media

import kotlin.math.min
import kotlin.math.roundToInt

/** A part of the photo to look at, in its pixels; [side] is what was asked for before fitting it in. */
internal class Area(val side: Int, val left: Int, val top: Int, val width: Int, val height: Int)

/** Where to look for the face under a tap. */
internal object TapSearch {
    /** Of the long edge. Smaller areas enlarge small faces; the big one holds a face that fills the shot. */
    private val SIDES = listOf(0.6f, 0.35f, 0.18f)

    private const val SMALLEST = 0.05f

    fun areas(width: Int, height: Int, x: Float, y: Float, span: Float = 1f): List<Area> = sides(span).map {
        val side = (maxOf(width, height) * it).roundToInt().coerceAtLeast(1)
        val w = min(side, width)
        val h = min(side, height)
        val left = (x - w / 2f).roundToInt().coerceIn(0, width - w)
        val top = (y - h / 2f).roundToInt().coerceIn(0, height - h)
        Area(side, left, top, w, h)
    }

    /** Zoomed in past the smallest, what was on screen is looked at as well. */
    private fun sides(span: Float) =
        if (span < SIDES.last()) SIDES + span.coerceAtLeast(SMALLEST) else SIDES

    /** The surest face the tap is on. */
    fun pick(found: List<Detection>, x: Float, y: Float): Detection? =
        found.filter { x in it.left..it.right && y in it.top..it.bottom }.maxByOrNull { it.score }
}
