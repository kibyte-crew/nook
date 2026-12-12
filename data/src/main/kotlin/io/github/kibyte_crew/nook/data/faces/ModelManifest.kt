package io.github.kibyte_crew.nook.data.faces

data class ModelFile(val name: String, val url: String, val sha256: String, val bytes: Long)

/** The models that work together; [id] is stored with everything they produce. */
data class ModelSet(
    val id: String,
    val files: List<ModelFile>,
    val matchThreshold: Float,
    /** What a finished scan is filed under: change it to have every photo looked at again. */
    val scanId: String = id
)

object ModelManifest {
    private const val RELEASE = "https://github.com/kibyte-crew/kibyte-models/releases/download/nook-faces-v1/"

    private fun file(name: String, sha256: String, bytes: Long) = ModelFile(name, RELEASE + name, sha256, bytes)

    const val DETECTOR = "yunet.tflite"
    const val RECOGNIZER = "sface.tflite"

    /** The threshold is the cosine similarity OpenCV publishes for SFace. */
    val CURRENT = ModelSet(
        id = "yunet+sface-1",
        files = listOf(
            file(DETECTOR, "43c65782ae622ea5aefc97632f2c69033fb8a314469e4c30703c88f9907cc380", 236_564),
            file(RECOGNIZER, "9393ae534cae74199d37d185436f41c0f32d0183a1e97bb1355b0396865c9d34", 19_312_692)
        ),
        matchThreshold = 0.42f,
        // The detector's cut-off went from 0.9 to 0.8.
        scanId = "yunet+sface-1@0.8"
    )
}
