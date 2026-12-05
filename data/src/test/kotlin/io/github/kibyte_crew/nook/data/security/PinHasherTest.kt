package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.softwareMac
import io.github.kibyte_crew.nook.data.testHasher
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.Test

class PinHasherTest {
    private val hasher = testHasher()

    @Test
    fun `correct PIN verifies and wrong PIN does not`() {
        val record = hasher.create("123456")
        assertTrue(hasher.verify("123456", record))
        assertFalse(hasher.verify("123457", record))
        assertFalse(hasher.verify("", record))
    }

    @Test
    fun `each record gets its own salt`() {
        val a = hasher.create("123456")
        val b = hasher.create("123456")
        assertNotEquals(a, b)
        assertEquals(PinHasher.SALT_BYTES, a.salt.size)
    }

    @Test
    fun `record is useless without the same MAC key`() {
        val record = hasher.create("123456")
        assertFalse(testHasher(softwareMac("another phone")).verify("123456", record))
    }

    @Test
    fun `only six digits are accepted`() {
        listOf("12345", "1234567", "12345a", "１２３４５６").forEach {
            assertFailsWith<IllegalArgumentException> { hasher.create(it) }
        }
    }

    @Test
    fun `calibration stays inside the allowed range`() {
        var now = 0L
        val instant = PinHasher(softwareMac(), nanoTime = { now.also { now += 1 } })
        assertEquals(PinHasher.MAX_ITERATIONS, instant.calibrateIterations())
        val slow = PinHasher(softwareMac(), nanoTime = { now.also { now += 10_000_000_000 } })
        assertEquals(PinHasher.MIN_ITERATIONS, slow.calibrateIterations())
    }
}
