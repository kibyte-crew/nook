package io.github.kibyte_crew.nook.data.faces

object Grouping {
    /** The closest person at or above [threshold], leaving out [excluded]. Null if there is none. */
    fun match(embedding: FloatArray, people: List<Candidate>, excluded: Set<String>, threshold: Float): String? = people
        .filter { it.personId !in excluded && it.centroid.size == embedding.size }
        .map { it.personId to similarity(embedding, it.centroid) }
        .filter { it.second >= threshold }
        .maxByOrNull { it.second }
        ?.first

    /** Up to [most] people who look somewhat like [embedding], closest first. */
    fun closest(embedding: FloatArray, people: List<Candidate>, atLeast: Float, most: Int): List<String> = people
        .filter { it.centroid.size == embedding.size }
        .map { it.personId to similarity(embedding, it.centroid) }
        .filter { it.second >= atLeast }
        .sortedByDescending { it.second }
        .take(most)
        .map { it.first }

    /** Cosine similarity, both being of length 1. */
    private fun similarity(a: FloatArray, b: FloatArray): Float = a.indices.fold(0f) { sum, i -> sum + a[i] * b[i] }
}
