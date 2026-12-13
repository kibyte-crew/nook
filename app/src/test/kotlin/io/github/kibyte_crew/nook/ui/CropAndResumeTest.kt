package io.github.kibyte_crew.nook.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.kibyte_crew.nook.ui.viewer.Grip
import io.github.kibyte_crew.nook.ui.viewer.WholePicture
import io.github.kibyte_crew.nook.ui.viewer.centred
import io.github.kibyte_crew.nook.ui.viewer.coverScale
import io.github.kibyte_crew.nook.ui.viewer.dragged
import io.github.kibyte_crew.nook.ui.viewer.resumeAt
import org.junit.Assert.assertEquals
import org.junit.Test

class CropAndResumeTest {
    @Test fun `a corner stops short of the opposite one`() {
        val box = dragged(WholePicture, Grip.TOP_LEFT, Offset(2f, 2f))

        assertEquals(0.9f, box.left, 0.001f)
        assertEquals(0.9f, box.top, 0.001f)
    }

    @Test fun `the box moves no further than the picture`() {
        val box = dragged(Rect(0.2f, 0.2f, 0.6f, 0.6f), Grip.INSIDE, Offset(1f, -1f))

        assertEquals(1f, box.right, 0.001f)
        assertEquals(0f, box.top, 0.001f)
    }

    @Test fun `a fixed shape is kept while dragging`() {
        val box = dragged(centred(2f), Grip.BOTTOM_RIGHT, Offset(-0.4f, 0f), 2f)

        assertEquals(2f, box.width / box.height, 0.001f)
        assertEquals(0.6f, box.width, 0.001f)
    }

    @Test fun `a tilted picture grows enough to fill its frame`() {
        assertEquals(1f, coverScale(0f, 1.5f), 0.001f)
        assertEquals(1.414f, coverScale(-45f, 1f), 0.001f)
    }

    @Test fun `a video barely begun or nearly done starts over`() {
        assertEquals(0L, resumeAt(2_000, 60_000))
        assertEquals(0L, resumeAt(58_000, 60_000))
        assertEquals(30_000L, resumeAt(30_000, 60_000))
    }
}
