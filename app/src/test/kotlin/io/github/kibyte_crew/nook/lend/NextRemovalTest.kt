package io.github.kibyte_crew.nook.lend

import io.github.kibyte_crew.nook.data.repository.LentState
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class NextRemovalTest {
    @Test
    fun `a run that comes early waits out what is left`() {
        assertEquals(300_000, waitAgain(LentState(1, expiresAtMillis = 400_000), now = 100_000))
    }

    @Test
    fun `nothing out or overdue needs no new wait`() {
        assertNull(waitAgain(null, now = 0))
        assertNull(waitAgain(LentState(1, expiresAtMillis = 100), now = 200))
    }

    @Test
    fun `the bar drains over ten minutes and stays within its ends`() {
        assertEquals(BAR_MAX / 2, barLevel(300_000))
        assertEquals(BAR_MAX, barLevel(1_200_000))
        assertEquals(0, barLevel(-1))
    }

    @Test
    fun `it wakes every half minute and never after the removal`() {
        assertEquals(30_000, nextWake(600_000))
        assertEquals(12_000, nextWake(12_000))
        assertEquals(0, nextWake(-5))
    }
}
