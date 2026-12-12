package io.github.kibyte_crew.nook.media

/** Turns a face so its eyes, nose and mouth corners sit where the recognition model expects them. */
internal object FaceAlign {
    const val SIZE = 112

    /** Five x, y pairs in the model's 112 px input. */
    val TEMPLATE = floatArrayOf(
        38.2946f, 51.6963f, 73.5318f, 51.5014f, 56.0252f, 71.7366f, 41.5493f, 92.3655f, 70.7299f, 92.2041f
    )

    /**
     * The least-squares rotation, scale and shift taking [points] to [TEMPLATE], as the top two
     * rows of a 3x3 matrix.
     */
    fun toTemplate(points: FloatArray): FloatArray {
        val source = means(points)
        val target = means(TEMPLATE)
        var dot = 0f
        var cross = 0f
        var norm = 0f
        for (i in points.indices step 2) {
            val x = points[i] - source.first
            val y = points[i + 1] - source.second
            val u = TEMPLATE[i] - target.first
            val v = TEMPLATE[i + 1] - target.second
            dot += x * u + y * v
            cross += x * v - y * u
            norm += x * x + y * y
        }
        val a = dot / norm
        val b = cross / norm
        return floatArrayOf(
            a,
            -b,
            target.first - (a * source.first - b * source.second),
            b,
            a,
            target.second - (b * source.first + a * source.second)
        )
    }

    private fun means(points: FloatArray): Pair<Float, Float> {
        var x = 0f
        var y = 0f
        for (i in points.indices step 2) {
            x += points[i]
            y += points[i + 1]
        }
        val count = points.size / 2
        return x / count to y / count
    }
}
