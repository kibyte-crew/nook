package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.FakeClock
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class AppLockTest {
    private val clock = FakeClock()
    private val lock = AppLock(clock).apply { unlock() }

    @Test
    fun `starts locked`() = assertTrue(AppLock(clock).isLocked.value)

    @Test
    fun `leaving the app or turning the screen off locks`() {
        lock.onAppBackgrounded()
        assertTrue(lock.isLocked.value)
        lock.unlock()
        lock.onScreenOff()
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `a Nook-launched picker does not lock`() {
        lock.beginExternalFlow(ExternalFlow.PHOTO_PICKER)
        lock.onAppBackgrounded()
        clock.advance(60_000)
        lock.onAppForegrounded()
        lock.endExternalFlow()
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `exemption expires after five minutes`() {
        lock.beginExternalFlow(ExternalFlow.PHOTO_PICKER)
        lock.onAppBackgrounded()
        clock.advance(AppLock.EXEMPTION_TTL_MS)
        lock.onAppForegrounded()
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `exemption ends with the flow`() {
        lock.beginExternalFlow(ExternalFlow.PHOTO_PICKER)
        lock.endExternalFlow()
        lock.onAppBackgrounded()
        assertTrue(lock.isLocked.value)
    }
}
