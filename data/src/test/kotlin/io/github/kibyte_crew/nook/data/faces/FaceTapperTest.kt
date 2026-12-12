package io.github.kibyte_crew.nook.data.faces

import kotlin.test.assertEquals
import org.junit.Test

class FaceTapperTest {
    @Test fun `the guessed box is a square of the photo around the tap`() {
        val box = guessBox(0.5f, 0.5f, width = 2000f, height = 1000f)

        assertEquals(0.47f, box.left, 0.001f)
        assertEquals(0.53f, box.right, 0.001f)
        assertEquals(0.44f, box.top, 0.001f)
        assertEquals(0.56f, box.bottom, 0.001f)
    }

    @Test fun `zoomed in, the guessed box is that much smaller`() {
        val box = guessBox(0.5f, 0.5f, width = 1000f, height = 1000f, zoom = 3f)

        assertEquals(0.48f, box.left, 0.001f)
        assertEquals(0.52f, box.right, 0.001f)
    }

    @Test fun `a face already boxed there is the same one`() {
        val boxes = mapOf("a" to FaceBox(0.1f, 0.1f, 0.3f, 0.3f), "b" to FaceBox(0.6f, 0.1f, 0.8f, 0.3f))

        assertEquals("b", sameFace(FaceBox(0.61f, 0.1f, 0.81f, 0.3f), boxes))
        assertEquals(null, sameFace(FaceBox(0.4f, 0.6f, 0.5f, 0.7f), boxes))
    }

    @Test fun `the guessed box stays inside the photo`() {
        val box = guessBox(0f, 1f, width = 1000f, height = 1000f)

        assertEquals(0f, box.left, 0.001f)
        assertEquals(1f, box.bottom, 0.001f)
    }
}
