package io.github.kibyte_crew.nook.ui.designsystem

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class HeadlineFitTest {
    @Test
    fun `at the normal font the headline keeps its size`() {
        assertEquals(92f, fitHeadlineSp(baseSp = 92f, widestWordChars = 6, widthDp = 363f, fontScale = 1f))
    }

    @Test
    fun `at a large font the widest word still fits the width`() {
        val sp = fitHeadlineSp(baseSp = 92f, widestWordChars = 6, widthDp = 363f, fontScale = 2f)
        assertTrue(sp < 92f)
        assertTrue(6 * GLYPH_EM * sp * 2f <= 363f + 0.01f, "word is ${6 * GLYPH_EM * sp * 2f}dp wide")
    }

    @Test
    fun `a narrow screen shrinks it too`() {
        val sp = fitHeadlineSp(baseSp = 72f, widestWordChars = 6, widthDp = 200f, fontScale = 1f)
        assertTrue(6 * GLYPH_EM * sp <= 200f + 0.01f)
    }

    @Test
    fun `it never goes below a readable size`() {
        assertEquals(MIN_HEADLINE_SP, fitHeadlineSp(baseSp = 92f, widestWordChars = 30, widthDp = 100f, fontScale = 2f))
    }
}
