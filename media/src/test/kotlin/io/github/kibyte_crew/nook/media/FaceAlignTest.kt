package io.github.kibyte_crew.nook.media

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import org.junit.Test

class FaceAlignTest {
    private fun apply(m: FloatArray, x: Float, y: Float) = m[0] * x + m[1] * y + m[2] to m[3] * x + m[4] * y + m[5]

    @Test fun `the template onto itself stays put`() {
        val m = FaceAlign.toTemplate(FaceAlign.TEMPLATE)

        floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f).forEachIndexed { i, expected -> assertEquals(expected, m[i], 0.001f) }
    }

    @Test fun `a turned, scaled and shifted face maps back`() {
        val t = FaceAlign.TEMPLATE
        val angle = 0.5f
        val moved = FloatArray(10) {
            val (x, y) = t[it / 2 * 2] to t[it / 2 * 2 + 1]
            if (it % 2 ==
                0
            ) {
                3f * (x * cos(angle) - y * sin(angle)) + 200f
            } else {
                3f * (x * sin(angle) + y * cos(angle)) + 90f
            }
        }

        val m = FaceAlign.toTemplate(moved)

        for (p in 0 until 5) {
            val (x, y) = apply(m, moved[p * 2], moved[p * 2 + 1])
            assertEquals(t[p * 2], x, 0.5f)
            assertEquals(t[p * 2 + 1], y, 0.5f)
        }
    }
}
