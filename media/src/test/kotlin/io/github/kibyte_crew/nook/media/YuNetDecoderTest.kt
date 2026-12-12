package io.github.kibyte_crew.nook.media

import kotlin.math.ln
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.junit.Test

class YuNetDecoderTest {
    /** A 64 px input: 8x8 cells at stride 8, nothing in any of them until set. */
    private fun level() = YuNetLevel(8, FloatArray(64), FloatArray(64), FloatArray(256), FloatArray(640))

    private fun YuNetLevel.face(row: Int, col: Int, cls: Float, obj: Float) = apply {
        val i = row * 8 + col
        this.cls[i] = cls
        this.obj[i] = obj
        floatArrayOf(0.5f, 0.25f, ln(2f), ln(3f)).copyInto(bbox, i * 4)
        FloatArray(10) { 1f }.copyInto(kps, i * 10)
    }

    @Test fun `one cell becomes a box, landmarks and a score`() {
        val found = YuNetDecoder.decode(listOf(level().face(row = 2, col = 3, cls = 1f, obj = 0.9025f)), 64).single()

        // Centre (28, 18), 16 by 24.
        assertEquals(20f, found.left, 0.001f)
        assertEquals(6f, found.top, 0.001f)
        assertEquals(36f, found.right, 0.001f)
        assertEquals(30f, found.bottom, 0.001f)
        assertEquals(0.95f, found.score, 0.001f)
        assertContentEquals(FloatArray(10) { if (it % 2 == 0) 32f else 24f }, found.landmarks)
    }

    @Test fun `a fairly sure face is kept`() = assertEquals(
        1,
        YuNetDecoder.decode(listOf(level().face(2, 3, cls = 1f, obj = 0.7225f)), 64).size
    )

    @Test fun `weak scores are dropped`() = assertEquals(
        emptyList(),
        YuNetDecoder.decode(listOf(level().face(2, 3, cls = 1f, obj = 0.5f)), 64)
    )

    @Test fun `overlapping boxes leave the strongest`() {
        val level = level().face(2, 3, 1f, 0.95f).face(2, 4, 1f, 1f)

        assertEquals(1f, YuNetDecoder.decode(listOf(level), 64).single().score, 0.001f)
    }
}
