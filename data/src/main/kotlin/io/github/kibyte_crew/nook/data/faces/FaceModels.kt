package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.model.ItemId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Where a face is, as fractions of the upright picture. */
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    private val area get() = (right - left) * (bottom - top)

    /** Intersection over union: 1 for the same box, 0 for boxes that don't touch. */
    fun iou(other: FaceBox): Float {
        val width = max(0f, min(right, other.right) - max(left, other.left))
        val height = max(0f, min(bottom, other.bottom) - max(top, other.top))
        val shared = width * height
        val union = area + other.area - shared
        return if (union > 0f) shared / union else 0f
    }
}

/** A face the engine found; [embedding] has length 1. */
class FoundFace(val box: FaceBox, val embedding: FloatArray)

class Candidate(val personId: String, val centroid: FloatArray)

data class PersonSummary(
    val id: String,
    val name: String,
    val photos: Int,
    val cover: ByteArray?,
    /** A photo of them, to draw from while there is no [cover]. */
    val fallbackItem: ItemId?,
    val hidden: Boolean = false
)

/** A face, or a tag added by hand (no [box]), on one photo. */
data class PhotoFace(val id: String, val box: FaceBox?, val personId: String?, val name: String)

/** Two people can't share a name; letter case and outer spaces don't tell them apart. */
fun nameTaken(name: String, taken: Collection<String>): Boolean =
    name.isNotBlank() && taken.any { it.equals(name.trim(), ignoreCase = true) }

/** [values] scaled to length 1. */
fun normalised(values: FloatArray): FloatArray {
    val length = sqrt(values.fold(0f) { sum, v -> sum + v * v })
    return if (length > 0f) FloatArray(values.size) { values[it] / length } else values
}

fun encodeEmbedding(values: FloatArray): ByteArray {
    val buffer = ByteBuffer.allocate(values.size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    values.forEach(buffer::putFloat)
    return buffer.array()
}

fun decodeEmbedding(bytes: ByteArray): FloatArray {
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    return FloatArray(bytes.size / Float.SIZE_BYTES) { buffer.float }
}
