package io.github.kibyte_crew.nook.ui.designsystem

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class KeyDigitTest {
    @Test
    fun `a tall key at the normal font keeps the full size`() {
        assertEquals(34f, keyDigitSp(keyHeightDp = 72f, fontScale = 1f))
    }

    @Test
    fun `a short key at the normal font shrinks the digit to fit`() {
        assertEquals(26.4f, keyDigitSp(keyHeightDp = 44f, fontScale = 1f), 0.01f)
    }

    @Test
    fun `at a large font the digit still fits inside the key`() {
        val sp = keyDigitSp(keyHeightDp = 44f, fontScale = 2f)
        assertTrue(sp * 2f <= 44f * 0.6f + 0.01f, "digit is ${sp * 2f}dp tall in a 44dp key")
    }
}
