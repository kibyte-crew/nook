package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.kibyte_crew.nook.data.faces.FaceBox

/** How much wider than the face the square is. */
private const val AROUND = 1.5f

/** Where to draw the whole picture so that the face in [box], with room around it, fills a [side] square. */
fun faceCrop(box: FaceBox, image: Size, side: Float): Rect {
    val face = maxOf((box.right - box.left) * image.width, (box.bottom - box.top) * image.height)
    val scale = side / (face * AROUND)
    val left = side / 2 - (box.left + box.right) / 2 * image.width * scale
    val top = side / 2 - (box.top + box.bottom) / 2 * image.height * scale
    return Rect(left, top, left + image.width * scale, top + image.height * scale)
}
