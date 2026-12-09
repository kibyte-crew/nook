package io.github.kibyte_crew.nook.ui.viewer

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class ThumbnailStripTest {
    @Test fun `portrait with others to swipe to shows the strip, whatever the item is`() =
        assertTrue(stripShown(landscape = false, count = 2))

    @Test fun `landscape hides it`() = assertFalse(stripShown(landscape = true, count = 5))

    @Test fun `a single item hides it`() = assertFalse(stripShown(landscape = false, count = 1))
}
