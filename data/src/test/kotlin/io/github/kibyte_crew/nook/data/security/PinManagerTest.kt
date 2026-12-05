package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.FakeLockStateStore
import io.github.kibyte_crew.nook.data.JvmBase64
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.testHasher
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PinManagerTest {
    private val clock = FakeClock()
    private val store = FakeLockStateStore()

    private fun manager(hasher: PinHasher = testHasher()) =
        PinManager(store, hasher, clock, TestDispatchers, JvmBase64)

    @Test
    fun `set then verify`() = runTest {
        val pins = manager()
        assertFalse(pins.isPinSet.first())
        pins.setPin("246810")
        assertTrue(pins.isPinSet.first())
        assertEquals(PinCheck.Correct, pins.verify("246810"))
    }

    @Test
    fun `fifth wrong PIN locks out, and even the right PIN waits`() = runTest {
        val pins = manager()
        pins.setPin("246810")
        repeat(4) { assertEquals(PinCheck.Wrong(it + 1, 0), pins.verify("000000")) }
        assertEquals(PinCheck.Wrong(5, 30_000), pins.verify("000000"))
        assertIs<PinCheck.LockedOut>(pins.verify("246810"))
        clock.advance(30_000)
        assertEquals(PinCheck.Correct, pins.verify("246810"))
        assertEquals(0, pins.failedAttempts())
    }

    @Test
    fun `failure count survives a new manager instance`() = runTest {
        manager().apply {
            setPin("246810")
            repeat(3) { verify("000000") }
        }
        assertEquals(3, manager().failedAttempts())
    }

    @Test
    fun `lost keystore key is reported, not counted as a wrong PIN`() = runTest {
        manager().setPin("246810")
        val broken = manager(testHasher { throw PinKeyUnavailableException(IllegalStateException()) })
        assertEquals(PinCheck.KeyUnavailable, broken.verify("246810"))
        assertEquals(0, broken.failedAttempts())
    }
}
