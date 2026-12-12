package io.github.kibyte_crew.nook.data.faces

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class NamesTest {
    private val taken = listOf("Anna", "Ben")

    @Test fun `the same name in other letters or spaces is taken`() {
        assertTrue(nameTaken(" anna ", taken))
        assertFalse(nameTaken("Ann", taken))
        assertFalse(nameTaken("  ", taken))
    }
}
