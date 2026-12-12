package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.kibyte_crew.nook.data.faces.FaceBox
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class FaceMappingTest {
    private val whole = FaceBox(0f, 0f, 1f, 1f)
    private val viewport = Size(1000f, 1000f)

    @Test fun `a wide photo sits between bars above and below`() =
        assertEquals(Rect(0f, 250f, 1000f, 750f), onScreen(whole, Size(4000f, 2000f), viewport))

    @Test fun `a tall photo sits between bars left and right`() =
        assertEquals(Rect(250f, 0f, 750f, 1000f), onScreen(whole, Size(2000f, 4000f), viewport))

    // A photo twice as wide as tall, zoomed to twice the screen's width and panned left.
    private val zoomedIn = Rect(-500f, 0f, 1500f, 1000f)

    @Test fun `a tap is read back as a place in the photo, however it is zoomed`() =
        assertEquals(Offset(0.5f, 0.25f), photoPoint(Offset(500f, 250f), zoomedIn))

    @Test fun `a tap beside the photo is nowhere`() =
        assertNull(photoPoint(Offset(500f, 100f), Rect(0f, 250f, 1000f, 750f)))

    @Test fun `how far in is measured against the fitted photo`() =
        assertEquals(2f, zoomOf(zoomedIn, viewport))

    @Test fun `a box keeps its place inside the photo`() = assertEquals(
        Rect(500f, 500f, 750f, 625f),
        onScreen(FaceBox(0.5f, 0.5f, 0.75f, 0.75f), Size(4000f, 2000f), viewport)
    )
}
