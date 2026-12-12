package io.github.kibyte_crew.nook.media

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class TapSearchTest {
    private fun face(left: Float, score: Float) = Detection(left, 100f, left + 100f, 200f, FloatArray(10), score)

    @Test fun `areas around the tap get smaller and stay inside the photo`() {
        val areas = TapSearch.areas(width = 1000, height = 500, x = 0f, y = 250f)

        assertEquals(listOf(600, 350, 180), areas.map { it.side })
        assertEquals(listOf(0, 0, 0), areas.map { it.left })
        assertEquals(listOf(0, 75, 160), areas.map { it.top })
        assertEquals(listOf(500, 350, 180), areas.map { it.height })
    }

    @Test fun `zoomed far in, what is on screen is looked at too`() = assertEquals(
        listOf(600, 350, 180, 100),
        TapSearch.areas(width = 1000, height = 500, x = 500f, y = 250f, span = 0.1f).map { it.side }
    )

    @Test fun `the surest face under the tap is taken`() {
        val found = listOf(face(100f, 0.6f), face(120f, 0.7f), face(600f, 0.99f))

        assertEquals(0.7f, TapSearch.pick(found, 150f, 150f)?.score)
    }

    @Test fun `a face elsewhere is not taken`() = assertNull(TapSearch.pick(listOf(face(600f, 0.99f)), 150f, 150f))
}
