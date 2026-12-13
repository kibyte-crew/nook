package io.github.kibyte_crew.nook.data.highlights

import io.github.kibyte_crew.nook.data.media.Look
import io.github.kibyte_crew.nook.data.model.ItemId
import java.time.YearMonth
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightsTest {
    /** Far enough from every other hash not to count as a copy. */
    private fun hash(n: Int) = Random(n).nextLong()

    private fun candidate(
        n: Int,
        look: Look? = Look(120f, 100f, hash(n)),
        takenAt: Long = n * 60_000L,
        video: Boolean = false,
        durationMs: Long? = null,
        favorite: Boolean = false
    ) = Candidate(ItemId("$n"), video, takenAt, durationMs, favorite, faces = false, look = look)

    private fun pick(candidates: List<Candidate>, size: Int = HIGHLIGHT_SIZE) =
        pickHighlights(candidates, Random(1), size).map { it.value }.toSet()

    @Test
    fun `takes no more than asked`() {
        assertEquals(30, pick((1..100).map { candidate(it) }).size)
    }

    @Test
    fun `drops dark, washed out and blurred pictures`() {
        val candidates = (1..5).map { candidate(it) } + listOf(
            candidate(6, Look(5f, 100f, hash(6))),
            candidate(7, Look(250f, 100f, hash(7))),
            candidate(8, Look(120f, 2f, hash(8)))
        )
        assertEquals(setOf("1", "2", "3", "4", "5"), pick(candidates))
    }

    @Test
    fun `keeps the sharpest of a burst`() {
        val burst = listOf(
            candidate(1, Look(120f, 80f, 0b0), takenAt = 0),
            candidate(2, Look(120f, 140f, 0b111111), takenAt = 1_000),
            candidate(3, Look(120f, 90f, 0b111), takenAt = 2_000)
        )
        assertEquals(setOf("2"), pick(burst))
    }

    @Test
    fun `shows a few short videos only`() {
        val videos = (1..10).map { candidate(it, video = true, durationMs = 5_000) }
        val long = candidate(11, video = true, durationMs = 600_000)
        val picked = pick(videos + long + candidate(12))
        assertEquals(4, picked.size)
        assertTrue("11" !in picked)
    }

    @Test
    fun `still shows something when nothing passes`() {
        assertEquals(setOf("1"), pick(listOf(candidate(1, Look(2f, 1f, 0)))))
    }

    @Test
    fun `period keys come back`() {
        listOf(
            HighlightPeriod.Recent,
            HighlightPeriod.All,
            HighlightPeriod.OnThisDay(2024),
            HighlightPeriod.Month(YearMonth.of(2026, 3)),
            HighlightPeriod.Year(2025)
        ).forEach { assertEquals(it, HighlightPeriod.of(it.key)) }
        assertNull(HighlightPeriod.of("nonsense"))
    }
}
