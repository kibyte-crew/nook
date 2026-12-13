package io.github.kibyte_crew.nook.ui.collage

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** How many photos a collage holds. */
val COLLAGE_PHOTOS = 2..9

private const val THIRD = 1f / 3
private const val HALF = 0.5f
private const val SOLO_ROW = 1.6f

private fun cell(left: Float, top: Float, width: Float, height: Float) = Rect(left, top, left + width, top + height)

/** The arrangements for [count] photos, each a list of cells in fractions of the space. */
internal fun layoutsFor(count: Int): List<List<Rect>> = when (count) {
    2 -> listOf(
        columns(2),
        rows(2),
        listOf(cell(0f, 0f, 1f, 2 * THIRD), cell(0f, 2 * THIRD, 1f, THIRD)),
        listOf(cell(0f, 0f, 2 * THIRD, 1f), cell(2 * THIRD, 0f, THIRD, 1f))
    )
    3 -> listOf(
        listOf(cell(0f, 0f, 1f, 0.6f), cell(0f, 0.6f, HALF, 0.4f), cell(HALF, 0.6f, HALF, 0.4f)),
        columns(3),
        rows(3),
        listOf(cell(0f, 0f, 0.6f, 1f), cell(0.6f, 0f, 0.4f, HALF), cell(0.6f, HALF, 0.4f, HALF))
    )
    4 -> listOf(
        listOf(
            cell(0f, 0f, HALF, HALF),
            cell(HALF, 0f, HALF, HALF),
            cell(0f, HALF, HALF, HALF),
            cell(HALF, HALF, HALF, HALF)
        ),
        listOf(cell(0f, 0f, 1f, 0.65f)) + (0..2).map { cell(it * THIRD, 0.65f, THIRD, 0.35f) },
        listOf(cell(0f, 0f, 0.65f, 1f)) + (0..2).map { cell(0.65f, it * THIRD, 0.35f, THIRD) },
        rows(4)
    )
    5 -> listOf(
        bands(2, 3),
        bands(1, 2, 2),
        bands(2, 1, 2),
        listOf(cell(0f, 0f, 1f, 0.7f)) + List(4) { cell(it / 4f, 0.7f, 0.25f, 0.3f) }
    )
    6 -> listOf(
        bands(2, 2, 2),
        bands(3, 3),
        bands(1, 2, 3),
        // One large in the corner, the rest around it.
        listOf(cell(0f, 0f, 2 * THIRD, 2 * THIRD)) +
            List(2) { cell(2 * THIRD, it * THIRD, THIRD, THIRD) } +
            List(3) { cell(it * THIRD, 2 * THIRD, THIRD, THIRD) }
    )
    7 -> listOf(bands(2, 3, 2), bands(1, 3, 3), bands(3, 1, 3), bands(2, 2, 3))
    8 -> listOf(bands(3, 2, 3), bands(2, 3, 3), bands(1, 3, 4), bands(4, 4))
    else -> listOf(bands(3, 3, 3), bands(2, 3, 4), bands(1, 4, 4), bands(4, 1, 4))
}

/** Rows holding [counts] photos each, side by side. A photo with a row to itself gets a taller one. */
private fun bands(vararg counts: Int): List<Rect> {
    val heights = counts.map { if (it == 1) SOLO_ROW else 1f }
    val total = heights.sum()
    var top = 0f
    return counts.indices.flatMap { row ->
        val height = heights[row] / total
        val cells = List(counts[row]) { cell(it.toFloat() / counts[row], top, 1f / counts[row], height) }
        top += height
        cells
    }
}

private fun columns(count: Int) = List(count) { cell(it.toFloat() / count, 0f, 1f / count, 1f) }

private fun rows(count: Int) = List(count) { cell(0f, it.toFloat() / count, 1f, 1f / count) }

/** The cells in pixels inside [area], with [gap] between them and around the outside. */
internal fun placed(cells: List<Rect>, area: Rect, gap: Float): List<Rect> {
    val inner = area.deflate(gap / 2)
    return cells.map {
        Rect(
            inner.left + it.left * inner.width,
            inner.top + it.top * inner.height,
            inner.left + it.right * inner.width,
            inner.top + it.bottom * inner.height
        ).deflate(gap / 2)
    }
}

/**
 * How a photo sits in its cell: how far it is zoomed in, and which part of what spills over is
 * shown, from 0 (the start) to 1 (the end) each way.
 */
internal data class Framing(val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f)

/** Where to draw a [photo] so it covers [cell] as [framing] says. */
internal fun covering(cell: Rect, photo: Size, framing: Framing): Rect {
    val scale = maxOf(cell.width / photo.width, cell.height / photo.height) * framing.zoom
    val width = photo.width * scale
    val height = photo.height * scale
    val left = cell.left - (width - cell.width) * framing.x
    val top = cell.top - (height - cell.height) * framing.y
    return Rect(left, top, left + width, top + height)
}

/** [framing] after the photo is dragged by [pan] pixels and zoomed by [zoom], never leaving a gap. */
internal fun reframed(framing: Framing, cell: Rect, photo: Size, pan: Offset, zoom: Float): Framing {
    val next = framing.copy(zoom = (framing.zoom * zoom).coerceIn(1f, MOST_ZOOM))
    val drawn = covering(cell, photo, next)
    fun along(at: Float, moved: Float, spare: Float) = if (spare < 1f) at else (at - moved / spare).coerceIn(0f, 1f)
    return next.copy(
        x = along(next.x, pan.x, drawn.width - cell.width),
        y = along(next.y, pan.y, drawn.height - cell.height)
    )
}

private const val MOST_ZOOM = 4f
