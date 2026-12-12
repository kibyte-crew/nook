package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.model.ItemId

enum class QuestionKind {
    /** Already under the name, but only loosely like the person's other faces. */
    DOUBTFUL,

    /** Under no name, but looks like a named person. */
    SUGGESTION
}

/** "Is this [personName]?" */
data class FaceQuestion(
    val faceId: String,
    val item: ItemId,
    val box: FaceBox,
    val personId: String,
    val personName: String,
    val kind: QuestionKind
)

/** Every face on a visible photo; [box] and [embedding] are null for tags added by hand. */
class ReviewFace(
    val faceId: String,
    val item: ItemId,
    val box: FaceBox?,
    val personId: String?,
    val personName: String,
    val byUser: Boolean,
    val embedding: FloatArray?,
    /** Their person is hidden: nothing is asked about them. */
    val hidden: Boolean = false
)

/** Which faces are worth asking the user about. Only named people are asked about. */
object FaceReview {
    const val DOUBT_BELOW = 0.55f
    const val SUGGEST_FROM = 0.36f

    private class Named(val id: String, val name: String, val sum: FloatArray, val count: Int)

    private class Scored(val question: FaceQuestion, val similarity: Float)

    /** Doubtful matches, weakest first, then suggestions, likeliest first. [rejected] is (faceId, personId). */
    fun questions(faces: List<ReviewFace>, rejected: Set<Pair<String, String>>): List<FaceQuestion> {
        val people = named(faces.filter { !it.hidden })
        val there = faces.mapNotNull { face -> face.personId?.let { face.item to it } }.toSet()
        val doubtful = mutableListOf<Scored>()
        val suggested = mutableListOf<Scored>()
        faces.filter { !it.byUser && !it.hidden && it.box != null && it.embedding != null }.forEach { face ->
            val own = people[face.personId]
            if (own != null) {
                doubt(face, own)?.let(doubtful::add)
            } else {
                val open = people.values.filter {
                    (face.item to it.id) !in there && (face.faceId to it.id) !in rejected
                }
                suggest(face, open)?.let(suggested::add)
            }
        }
        val weakestFirst = doubtful.sortedWith(compareBy({ it.similarity }, { it.question.faceId }))
        val likeliestFirst = suggested.sortedWith(compareBy({ -it.similarity }, { it.question.faceId }))
        return (weakestFirst + likeliestFirst).map { it.question }
    }

    private fun named(faces: List<ReviewFace>): Map<String?, Named> = faces
        .filter { it.personId != null && it.personName.isNotBlank() && it.embedding != null }
        .groupBy { it.personId!! }
        .map { (id, theirs) ->
            val sum = FloatArray(theirs.first().embedding!!.size)
            theirs.mapNotNull { it.embedding }.filter { it.size == sum.size }.forEach { vector ->
                vector.indices.forEach { sum[it] += vector[it] }
            }
            (id as String?) to Named(id, theirs.first().personName, sum, theirs.size)
        }
        .toMap()

    /** Compares a face with its person's other faces; a person's only face has none. */
    private fun doubt(face: ReviewFace, person: Named): Scored? {
        val vector = face.embedding!!
        if (person.count < 2 || vector.size != person.sum.size) return null
        val others = normalised(FloatArray(vector.size) { person.sum[it] - vector[it] })
        val similarity = dot(vector, others)
        return if (similarity < DOUBT_BELOW) scored(face, person, QuestionKind.DOUBTFUL, similarity) else null
    }

    private fun suggest(face: ReviewFace, people: List<Named>): Scored? {
        val vector = face.embedding!!
        val best = people.filter { it.sum.size == vector.size }
            .map { it to dot(vector, normalised(it.sum)) }
            .filter { it.second >= SUGGEST_FROM }
            .maxByOrNull { it.second }
        return best?.let { scored(face, it.first, QuestionKind.SUGGESTION, it.second) }
    }

    private fun scored(face: ReviewFace, person: Named, kind: QuestionKind, similarity: Float) =
        Scored(FaceQuestion(face.faceId, face.item, face.box!!, person.id, person.name, kind), similarity)

    private fun dot(a: FloatArray, b: FloatArray): Float = a.indices.fold(0f) { sum, i -> sum + a[i] * b[i] }
}
