package io.github.kibyte_crew.nook.media

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** YuNet's raw outputs for one stride, a row of cells after another. */
internal class YuNetLevel(
    val stride: Int,
    val cls: FloatArray,
    val obj: FloatArray,
    val bbox: FloatArray,
    val kps: FloatArray
)

/** A face in input pixels; [landmarks] are five x, y pairs. */
internal class Detection(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val landmarks: FloatArray,
    val score: Float
)

/** The same decoding as OpenCV's FaceDetectorYN. */
internal object YuNetDecoder {
    private const val MIN_SCORE = 0.8f
    private const val MAX_OVERLAP = 0.3f
    private const val POINTS = 10

    fun decode(levels: List<YuNetLevel>, inputSize: Int, minScore: Float = MIN_SCORE): List<Detection> {
        val found = levels.flatMap { cells(it, inputSize / it.stride, minScore) }.sortedByDescending { it.score }
        val kept = mutableListOf<Detection>()
        found.forEach { face -> if (kept.none { overlap(it, face) > MAX_OVERLAP }) kept += face }
        return kept
    }

    private fun cells(level: YuNetLevel, cells: Int, minScore: Float): List<Detection> =
        (0 until cells * cells).mapNotNull { i ->
            val score = sqrt(level.cls[i].coerceIn(0f, 1f) * level.obj[i].coerceIn(0f, 1f))
            if (score < minScore) return@mapNotNull null
            val col = i % cells
            val row = i / cells
            val stride = level.stride
            val x = (col + level.bbox[i * 4]) * stride
            val y = (row + level.bbox[i * 4 + 1]) * stride
            val width = exp(level.bbox[i * 4 + 2]) * stride
            val height = exp(level.bbox[i * 4 + 3]) * stride
            val landmarks = FloatArray(POINTS) { (level.kps[i * POINTS + it] + if (it % 2 == 0) col else row) * stride }
            Detection(x - width / 2, y - height / 2, x + width / 2, y + height / 2, landmarks, score)
        }

    private fun overlap(a: Detection, b: Detection): Float {
        val shared = max(0f, min(a.right, b.right) - max(a.left, b.left)) *
            max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val union = (a.right - a.left) * (a.bottom - a.top) + (b.right - b.left) * (b.bottom - b.top) - shared
        return if (union > 0f) shared / union else 0f
    }
}
