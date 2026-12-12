package io.github.kibyte_crew.nook.ui.faces

import io.github.kibyte_crew.nook.data.faces.FaceQuestion

/** A walk through the questions, with a count that holds still while it lasts. */
data class ReviewRound(val questions: List<FaceQuestion>, val index: Int = 0, val answering: Boolean = false) {
    val current: FaceQuestion get() = questions[index]
    val position get() = index + 1
    val total get() = questions.size

    /** Null while an answer is being saved, or if [question] is not the one on screen. */
    fun begin(
        question: FaceQuestion
    ): ReviewRound? = copy(answering = true).takeIf { !answering && question == current }

    /** The next question still in [open]; a new round of [open] after the last; null when none are left. */
    fun next(open: List<FaceQuestion>): ReviewRound? {
        val still = open.associateBy { Triple(it.faceId, it.personId, it.kind) }
        for (i in index + 1 until questions.size) {
            val question = questions[i]
            val fresh = still[Triple(question.faceId, question.personId, question.kind)] ?: continue
            return ReviewRound(questions.toMutableList().also { it[i] = fresh }, i)
        }
        return start(open)
    }

    companion object {
        fun start(open: List<FaceQuestion>): ReviewRound? = open.takeIf { it.isNotEmpty() }?.let { ReviewRound(it) }
    }
}
