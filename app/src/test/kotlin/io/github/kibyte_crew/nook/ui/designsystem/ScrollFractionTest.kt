package io.github.kibyte_crew.nook.ui.designsystem

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class ScrollFractionTest {
    @Test
    fun `is zero at the top and one at the bottom whatever else is true`() {
        assertEquals(0f, scrollFraction(0, 0, 100, 3, 500, canBack = false, canForward = true))
        assertEquals(1f, scrollFraction(480, 0, 100, 483, 500, canBack = true, canForward = false))
    }

    @Test
    fun `follows the position in the list, not how many items are on screen`() {
        // Nothing here depends on the number of items visible, which changes as headers and tiles pass.
        assertEquals(10f / 499f, scrollFraction(10, 0, 100, 13, 500, canBack = true, canForward = true), 0.0001f)
    }

    @Test
    fun `moves through a row by the items in that row`() {
        // Halfway through a row of three items (index 10 to 13) is index 11.5.
        assertEquals(11.5f / 499f, scrollFraction(10, 50, 100, 13, 500, canBack = true, canForward = true), 0.0001f)
        // A header that is a row of one: halfway is 10.5.
        assertEquals(10.5f / 499f, scrollFraction(10, 50, 100, 11, 500, canBack = true, canForward = true), 0.0001f)
    }

    @Test
    fun `never reaches one while there is more to scroll`() {
        val f = scrollFraction(499, 0, 100, 499, 500, canBack = true, canForward = true)
        assertTrue(f < 1f)
    }
}
