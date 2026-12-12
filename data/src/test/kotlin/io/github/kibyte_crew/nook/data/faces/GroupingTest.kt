package io.github.kibyte_crew.nook.data.faces

import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class GroupingTest {
    private fun v(vararg values: Float) = normalised(values)

    private val people = listOf(Candidate("a", v(1f, 0f, 0f)), Candidate("b", v(0f, 1f, 0f)))

    @Test fun `picks the closest person`() =
        assertEquals("b", Grouping.match(v(0.3f, 0.9f, 0f), people, emptySet(), 0.3f))

    @Test fun `no one below the threshold`() = assertNull(Grouping.match(v(0f, 0f, 1f), people, emptySet(), 0.3f))

    @Test fun `skips excluded people`() =
        assertEquals("a", Grouping.match(v(0.6f, 0.8f, 0f), people, setOf("b"), 0.3f))

    @Test fun `embeddings survive being stored`() {
        val embedding = v(1f, 2f, 3f)
        assertContentEquals(embedding, decodeEmbedding(encodeEmbedding(embedding)))
    }

    @Test fun `box overlap`() {
        val box = FaceBox(0f, 0f, 0.5f, 0.5f)
        assertEquals(1f, box.iou(box))
        assertEquals(0f, box.iou(FaceBox(0.6f, 0.6f, 1f, 1f)))
    }

    /** A face whose similarity to [1, 0] is [similarity]. */
    private fun atSimilarity(similarity: Float) =
        floatArrayOf(similarity, kotlin.math.sqrt(1 - similarity * similarity))

    @Test fun `faces only loosely alike stay apart with the shipped cut-off`() {
        val person = listOf(Candidate("a", floatArrayOf(1f, 0f)))
        val cutOff = ModelManifest.CURRENT.matchThreshold

        // 0.40 is what joined two different people's photos in a real library.
        assertEquals(null, Grouping.match(atSimilarity(0.40f), person, emptySet(), cutOff))
        assertEquals("a", Grouping.match(atSimilarity(0.45f), person, emptySet(), cutOff))
    }
}
