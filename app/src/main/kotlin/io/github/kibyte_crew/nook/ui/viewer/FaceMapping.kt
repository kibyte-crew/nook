package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.kibyte_crew.nook.data.faces.FaceBox

/** Where a box, given as fractions of the photo, lands when the photo is fitted into the middle of [viewport]. */
fun onScreen(box: FaceBox, image: Size, viewport: Size): Rect {
    val scale = minOf(viewport.width / image.width, viewport.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    val left = (viewport.width - width) / 2
    val top = (viewport.height - height) / 2
    return Rect(left + box.left * width, top + box.top * height, left + box.right * width, top + box.bottom * height)
}

/** Where [tap] falls in a photo drawn at [shown], as fractions of it, or null if it misses. */
fun photoPoint(tap: Offset, shown: Rect): Offset? {
    if (shown.isEmpty || !shown.contains(tap)) return null
    return Offset((tap.x - shown.left) / shown.width, (tap.y - shown.top) / shown.height)
}

/** How far into a photo drawn at [shown] one is: 1 when it just fits [viewport]. */
fun zoomOf(shown: Rect, viewport: Size): Float = maxOf(shown.width / viewport.width, shown.height / viewport.height)

/** A tap on a face: where in the photo, and how far zoomed in. */
data class FaceTap(val x: Float, val y: Float, val zoom: Float)
