package io.github.kibyte_crew.nook.ui.faces

import io.github.kibyte_crew.nook.data.faces.FaceBox
import io.github.kibyte_crew.nook.data.faces.FaceQuestion
import io.github.kibyte_crew.nook.data.faces.QuestionKind
import io.github.kibyte_crew.nook.data.model.ItemId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class ReviewRoundTest {
    private fun question(id: String) =
        FaceQuestion(id, ItemId(id), FaceBox(0f, 0f, 1f, 1f), "m", "Maya", QuestionKind.DOUBTFUL)

    private val a = question("a")
    private val b = question("b")
    private val c = question("c")
    private val round = ReviewRound.start(listOf(a, b, c))!!

    @Test fun `nothing to ask starts no round`() = assertNull(ReviewRound.start(emptyList()))

    @Test fun `answering twice is ignored`() {
        val busy = round.begin(a)!!

        assertNull(busy.begin(a))
        assertNull(round.begin(b))
    }

    @Test fun `moves on and keeps the count`() {
        val next = round.begin(a)!!.next(listOf(b, c))!!

        assertEquals(b, next.current)
        assertEquals(2 to 3, next.position to next.total)
        assertEquals(false, next.answering)
    }

    @Test fun `skips what an answer settled`() {
        val next = round.next(listOf(c))!!

        assertEquals(c to 3, next.current to next.position)
    }

    @Test fun `asks what turned up in a new round`() {
        val next = round.copy(index = 2).next(listOf(question("new")))!!

        assertEquals(1 to 1, next.position to next.total)
    }

    @Test fun `ends when nothing is left`() = assertNull(round.next(emptyList()))
}
