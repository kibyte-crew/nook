package io.github.kibyte_crew.nook.data.media

import io.github.kibyte_crew.nook.data.faces.FaceBox
import io.github.kibyte_crew.nook.data.faces.FoundFace
import io.github.kibyte_crew.nook.data.faces.ModelFiles
import java.io.File

/** Implemented in `:media`. Everything runs on the phone. */
fun interface FaceEngine {
    /** Loads the models. Throws if they can't be used. */
    fun open(models: ModelFiles): FaceSession
}

interface FaceSession : AutoCloseable {
    /** The faces in [image], or null if it can't be decoded. */
    fun scan(image: File): List<FoundFace>?

    /**
     * Looks harder around one spot, given as fractions of [image]; [span] is how much of the long edge
     * was on screen. Null if no face is found there.
     */
    fun faceAt(image: File, x: Float, y: Float, span: Float): FoundFace?

    /** A small square WebP of the face at [box], or null if [image] can't be decoded. */
    fun crop(image: File, box: FaceBox): ByteArray?
}
