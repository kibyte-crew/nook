package io.github.kibyte_crew.nook.ui.collage

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollageLayoutTest {
    @Test fun `every layout holds each photo once and fills the space`() {
        for (count in COLLAGE_PHOTOS) {
            for (cells in layoutsFor(count)) {
                assertEquals(count, cells.size)
                assertEquals(1f, cells.sumOf { (it.width * it.height).toDouble() }.toFloat(), 0.001f)
            }
        }
    }

    @Test fun `the gap is the same between cells and around them`() {
        val (left, right) = placed(layoutsFor(2).first(), Rect(0f, 0f, 100f, 100f), 10f)

        assertEquals(10f, left.left, 0.001f)
        assertEquals(10f, right.left - left.right, 0.001f)
        assertEquals(90f, right.right, 0.001f)
    }

    @Test fun `a dragged photo never leaves its cell bare`() {
        val cell = Rect(0f, 0f, 100f, 100f)
        val photo = Size(200f, 100f)

        val framing = reframed(Framing(), cell, photo, Offset(500f, 500f), 1f)

        assertTrue(covering(cell, photo, framing).left <= cell.left)
        assertEquals(0f, framing.x, 0.001f)
        assertEquals(0.5f, framing.y, 0.001f)
    }
}
