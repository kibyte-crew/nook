package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** The part of a picture to keep, in fractions of its width and height. */
internal val WholePicture = Rect(0f, 0f, 1f, 1f)

/** Which part of the box a drag has hold of. */
internal enum class Grip { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, INSIDE }

/** The grip nearest [at]: a corner within [reach], otherwise the whole box. */
internal fun gripAt(box: Rect, at: Offset, reach: Offset): Grip? {
    val corners = listOf(
        Grip.TOP_LEFT to box.topLeft,
        Grip.TOP_RIGHT to box.topRight,
        Grip.BOTTOM_LEFT to box.bottomLeft,
        Grip.BOTTOM_RIGHT to box.bottomRight
    )
    val near = corners.firstOrNull { (_, c) ->
        kotlin.math.abs(at.x - c.x) <= reach.x &&
            kotlin.math.abs(at.y - c.y) <= reach.y
    }
    return near?.first ?: Grip.INSIDE.takeIf { box.contains(at) }
}

/** The largest box of [ratio] (width over height, in fractions of the picture), in the middle. */
internal fun centred(ratio: Float): Rect {
    val width = minOf(1f, ratio)
    val height = minOf(1f, 1f / ratio)
    return Rect((1f - width) / 2, (1f - height) / 2, (1f + width) / 2, (1f + height) / 2)
}

/** How much the picture must grow, tilted by [degrees], to leave no empty corner. [aspect] is width over height. */
internal fun coverScale(degrees: Float, aspect: Float): Float {
    val angle = Math.toRadians(kotlin.math.abs(degrees).toDouble())
    return (kotlin.math.cos(angle) + kotlin.math.sin(angle) * maxOf(aspect, 1f / aspect)).toFloat()
}

/**
 * [box] after [grip] moved by [by], kept inside the picture and no smaller than [LEAST] a side. With
 * a [ratio] the shape is kept while a corner is dragged.
 */
internal fun dragged(box: Rect, grip: Grip, by: Offset, ratio: Float? = null): Rect {
    if (grip == Grip.INSIDE) {
        val x = by.x.coerceIn(-box.left, 1f - box.right)
        val y = by.y.coerceIn(-box.top, 1f - box.bottom)
        return box.translate(x, y)
    }
    val left = grip == Grip.TOP_LEFT || grip == Grip.BOTTOM_LEFT
    val top = grip == Grip.TOP_LEFT || grip == Grip.TOP_RIGHT
    if (ratio != null) return shaped(box, left, top, by, ratio)
    return Rect(
        if (left) (box.left + by.x).coerceIn(0f, box.right - LEAST) else box.left,
        if (top) (box.top + by.y).coerceIn(0f, box.bottom - LEAST) else box.top,
        if (left) box.right else (box.right + by.x).coerceIn(box.left + LEAST, 1f),
        if (top) box.bottom else (box.bottom + by.y).coerceIn(box.top + LEAST, 1f)
    )
}

/** A corner drag that keeps [ratio]; the opposite corner stays put. */
private fun shaped(box: Rect, left: Boolean, top: Boolean, by: Offset, ratio: Float): Rect {
    val anchorX = if (left) box.right else box.left
    val anchorY = if (top) box.bottom else box.top
    // Whichever way the finger went further decides the size.
    val across = if (left) -by.x else by.x
    val down = (if (top) -by.y else by.y) * ratio
    val wanted = box.width + if (kotlin.math.abs(across) > kotlin.math.abs(down)) across else down
    val most = minOf(if (left) anchorX else 1f - anchorX, (if (top) anchorY else 1f - anchorY) * ratio)
    val width = wanted.coerceIn(minOf(maxOf(LEAST, LEAST * ratio), most), most)
    val height = width / ratio
    val x = if (left) anchorX - width else anchorX
    val y = if (top) anchorY - height else anchorY
    return Rect(x, y, x + width, y + height)
}

private const val LEAST = 0.1f
