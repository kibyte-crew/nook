package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.FakeClock
import kotlin.test.assertEquals
import org.junit.Test

class LockoutPolicyTest {
    private val clock = FakeClock()

    @Test
    fun `delays grow with each wrong PIN`() {
        val expected = listOf(0L, 0L, 0L, 0L, 30_000L, 60_000L, 300_000L, 900_000L, 3_600_000L, 3_600_000L)
        assertEquals(expected, (1..10).map(LockoutPolicy::delayAfterFailures))
    }

    @Test
    fun `counts down and ends`() {
        val lockout = LockoutPolicy.start(30_000, clock)
        clock.advance(10_000)
        assertEquals(20_000, LockoutPolicy.remainingMs(lockout, clock))
        clock.advance(30_000)
        assertEquals(0, LockoutPolicy.remainingMs(lockout, clock))
    }

    @Test
    fun `setting the clock forward does not skip the delay`() {
        val lockout = LockoutPolicy.start(60_000, clock)
        clock.wall += 24 * 3_600_000L
        assertEquals(60_000, LockoutPolicy.remainingMs(lockout, clock))
    }

    @Test
    fun `setting the clock backward cannot extend past the window`() {
        val lockout = LockoutPolicy.start(60_000, clock)
        clock.wall -= 24 * 3_600_000L
        assertEquals(60_000, LockoutPolicy.remainingMs(lockout, clock))
    }

    @Test
    fun `after a reboot the wall clock decides`() {
        val lockout = LockoutPolicy.start(60_000, clock)
        clock.reboot()
        clock.wall += 45_000
        assertEquals(15_000, LockoutPolicy.remainingMs(lockout, clock))
    }

    @Test
    fun `no lockout means no wait`() {
        assertEquals(0, LockoutPolicy.remainingMs(null, clock))
    }
}
