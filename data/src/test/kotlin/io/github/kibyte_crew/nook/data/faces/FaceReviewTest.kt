package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.model.ItemId
import kotlin.math.sqrt
import kotlin.test.assertEquals
import org.junit.Test

class FaceReviewTest {
    private val box = FaceBox(0.1f, 0.1f, 0.3f, 0.3f)
    private val x = floatArrayOf(1f, 0f, 0f)

    /** A unit vector with similarity [c] to [x]. */
    private fun at(c: Float) = floatArrayOf(c, sqrt(1f - c * c), 0f)

    private fun face(
        id: String,
        embedding: FloatArray?,
        person: String? = null,
        name: String = "",
        photo: String = id,
        byUser: Boolean = false,
        hidden: Boolean = false
    ) = ReviewFace(id, ItemId(photo), box.takeIf { embedding != null }, person, name, byUser, embedding, hidden)

    private fun maya(id: String, embedding: FloatArray? = x, byUser: Boolean = false, photo: String = id) =
        face(id, embedding, "m", "Maya", photo, byUser)

    private fun ask(vararg faces: ReviewFace, rejected: Set<Pair<String, String>> = emptySet()) =
        FaceReview.questions(faces.toList(), rejected)

    @Test fun `a loose match is asked about, weakest first`() {
        val found = ask(maya("a"), maya("b"), maya("c", at(0.5f)), maya("d", floatArrayOf(0.3f, 0f, 0.954f)))

        assertEquals(listOf("d", "c"), found.map { it.faceId })
        assertEquals(setOf(QuestionKind.DOUBTFUL), found.map { it.kind }.toSet())
    }

    @Test fun `a close match is not asked about`() = assertEquals(emptyList(), ask(maya("a"), maya("b"), maya("c")))

    @Test fun `what the user put there is not asked about`() =
        assertEquals(emptyList(), ask(maya("a"), maya("b"), maya("c", at(0.3f), byUser = true)))

    @Test fun `a person's only face is not asked about`() = assertEquals(emptyList(), ask(maya("a")))

    @Test fun `unnamed groups are never asked about among themselves`() = assertEquals(
        emptyList(),
        ask(face("a", x, "u"), face("b", x, "u"), face("c", at(0.3f), "u"))
    )

    @Test fun `an unnamed face like a named person is suggested, likeliest first`() {
        val found = ask(maya("a"), maya("b"), face("low", at(0.4f), "u"), face("high", at(0.8f)), face("no", at(0.2f)))

        assertEquals(listOf("high", "low"), found.map { it.faceId })
        assertEquals(setOf("m" to QuestionKind.SUGGESTION), found.map { it.personId to it.kind }.toSet())
    }

    @Test fun `a rejected face goes to the next closest or nobody`() {
        val faces = arrayOf(maya("a"), face("b", at(0.5f), "n", "Ben"), face("u", x))

        assertEquals(listOf("n"), ask(*faces, rejected = setOf("u" to "m")).map { it.personId })
        assertEquals(emptyList(), ask(*faces, rejected = setOf("u" to "m", "u" to "n")))
    }

    @Test fun `a hidden person is never asked about, nor their faces offered to others`() {
        val hidden = face("h", at(0.3f), "m", "Maya", hidden = true)
        val other = face("h2", x, "m", "Maya", hidden = true)

        assertEquals(emptyList(), ask(hidden, other, face("u", x), face("b", x, "n", "Ben", hidden = true)))
        assertEquals(emptyList(), ask(hidden, other, face("b", x, "n", "Ben"), face("b2", x, "n", "Ben")))
    }

    @Test fun `nobody already in the photo is suggested for it`() {
        assertEquals(emptyList(), ask(maya("a", photo = "p"), face("u", x, photo = "p")))
        assertEquals(emptyList(), ask(maya("a"), maya("hand", null, photo = "q"), face("u", x, photo = "q")))
    }
}
