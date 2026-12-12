package io.github.kibyte_crew.nook.ui.viewer

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class ThumbnailStripTest {
    @Test fun `portrait with others to swipe to shows the strip, whatever the item is`() =
        assertTrue(stripShown(landscape = false, count = 2, placed = true))

    @Test fun `landscape hides it`() = assertFalse(stripShown(landscape = true, count = 5, placed = true))

    @Test fun `a single item hides it`() = assertFalse(stripShown(landscape = false, count = 1, placed = true))

    // Shown earlier, it starts at the first item and slides across while the photo is still opening.
    @Test fun `it waits until the pager is on the photo that was opened`() =
        assertFalse(stripShown(landscape = false, count = 5, placed = false))
}
