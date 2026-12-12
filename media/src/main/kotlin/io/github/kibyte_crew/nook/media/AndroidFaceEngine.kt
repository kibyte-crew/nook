package io.github.kibyte_crew.nook.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import io.github.kibyte_crew.nook.data.faces.FaceBox
import io.github.kibyte_crew.nook.data.faces.FoundFace
import io.github.kibyte_crew.nook.data.faces.ModelFiles
import io.github.kibyte_crew.nook.data.faces.normalised
import io.github.kibyte_crew.nook.data.media.FaceEngine
import io.github.kibyte_crew.nook.data.media.FaceSession
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.tensorflow.lite.Interpreter

/** Long edge a photo is decoded at; small faces in group shots still have some detail. */
private const val DECODE_EDGE = 2048
private const val DETECT_SIZE = 640

/** Narrower faces are too small to tell apart, and would only make noise. */
private const val MIN_FACE_PX = 40f

/** A tapped face is looked for in a sharper copy: it was likely too small to be found. */
private const val TAP_DECODE_EDGE = 4096

/** The user has said there is a face there, so less sure ones count. */
private const val TAP_SCORE = 0.5f
private const val EMBEDDING = 128
private const val CROP_SIZE = 160
private const val CROP_PADDING = 0.25f
private const val CROP_QUALITY = 80
private const val THREADS = 2
private val STRIDES = listOf(8, 16, 32)

class AndroidFaceEngine @Inject constructor() : FaceEngine {
    override fun open(models: ModelFiles): FaceSession {
        val detector = interpreter(models.detector)
        return try {
            LiteRtFaceSession(detector, interpreter(models.recognizer))
        } catch (e: IllegalArgumentException) {
            detector.close()
            throw e
        }
    }

    private fun interpreter(model: File) = Interpreter(model, Interpreter.Options().setNumThreads(THREADS))
}

private class LiteRtFaceSession(private val detector: Interpreter, private val recognizer: Interpreter) : FaceSession {
    override fun scan(image: File): List<FoundFace>? {
        val photo = decode(image) ?: return null
        return try {
            detect(photo).filter { it.right - it.left >= MIN_FACE_PX }.map { found(photo, it) }
        } finally {
            photo.recycle()
        }
    }

    override fun faceAt(image: File, x: Float, y: Float, span: Float): FoundFace? {
        val photo = decode(image, TAP_DECODE_EDGE) ?: return null
        return try {
            val tapX = x * photo.width
            val tapY = y * photo.height
            val hits = TapSearch.areas(photo.width, photo.height, tapX, tapY, span).flatMap { area ->
                val part = Bitmap.createBitmap(photo, area.left, area.top, area.width, area.height)
                val faces = detect(part, TAP_SCORE).map { it.movedBy(area.left.toFloat(), area.top.toFloat()) }
                if (part !== photo) part.recycle()
                faces
            }
            TapSearch.pick(hits, tapX, tapY)?.let { found(photo, it) }
        } finally {
            photo.recycle()
        }
    }

    private fun found(photo: Bitmap, face: Detection): FoundFace {
        val box = FaceBox(
            (face.left / photo.width).coerceIn(0f, 1f),
            (face.top / photo.height).coerceIn(0f, 1f),
            (face.right / photo.width).coerceIn(0f, 1f),
            (face.bottom / photo.height).coerceIn(0f, 1f)
        )
        return FoundFace(box, embed(photo, face.landmarks))
    }

    private fun Detection.movedBy(x: Float, y: Float) = Detection(
        left + x,
        top + y,
        right + x,
        bottom + y,
        FloatArray(landmarks.size) { landmarks[it] + if (it % 2 == 0) x else y },
        score
    )

    /** Faces in [photo]'s own pixels. */
    private fun detect(photo: Bitmap, minScore: Float? = null): List<Detection> {
        val scale = min(DETECT_SIZE.toFloat() / photo.width, DETECT_SIZE.toFloat() / photo.height)
        val input = Bitmap.createBitmap(DETECT_SIZE, DETECT_SIZE, Bitmap.Config.ARGB_8888)
        // Placed top left, the rest black.
        val fitted = RectF(0f, 0f, photo.width * scale, photo.height * scale)
        Canvas(input).drawBitmap(photo, null, fitted, Paint(Paint.FILTER_BITMAP_FLAG))
        val outputs = HashMap<Int, Any>()
        val byName = HashMap<String, ByteBuffer>()
        for (i in 0 until detector.outputTensorCount) {
            val tensor = detector.getOutputTensor(i)
            val buffer = direct(tensor.numBytes())
            outputs[i] = buffer
            byName[tensor.name()] = buffer
        }
        detector.runForMultipleInputsOutputs(arrayOf<Any>(floats(input, blueFirst = true)), outputs)
        input.recycle()

        fun values(name: String): FloatArray {
            val buffer = byName.getValue(name)
            buffer.rewind()
            val floats = buffer.asFloatBuffer()
            return FloatArray(floats.remaining()).also(floats::get)
        }
        val levels = STRIDES.map {
            YuNetLevel(it, values("cls_$it"), values("obj_$it"), values("bbox_$it"), values("kps_$it"))
        }
        val faces = if (minScore == null) {
            YuNetDecoder.decode(levels, DETECT_SIZE)
        } else {
            YuNetDecoder.decode(levels, DETECT_SIZE, minScore)
        }
        return faces
            .map { face ->
                Detection(
                    face.left / scale,
                    face.top / scale,
                    face.right / scale,
                    face.bottom / scale,
                    FloatArray(face.landmarks.size) { face.landmarks[it] / scale },
                    face.score
                )
            }
    }

    private fun embed(photo: Bitmap, landmarks: FloatArray): FloatArray {
        val m = FaceAlign.toTemplate(landmarks)
        val matrix = Matrix().apply { setValues(floatArrayOf(m[0], m[1], m[2], m[3], m[4], m[5], 0f, 0f, 1f)) }
        val aligned = Bitmap.createBitmap(FaceAlign.SIZE, FaceAlign.SIZE, Bitmap.Config.ARGB_8888)
        Canvas(aligned).drawBitmap(photo, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        val output = Array(1) { FloatArray(EMBEDDING) }
        recognizer.run(floats(aligned, blueFirst = false), output)
        aligned.recycle()
        return normalised(output[0])
    }

    override fun crop(image: File, box: FaceBox): ByteArray? {
        val photo = decode(image) ?: return null
        val width = (box.right - box.left) * photo.width
        val height = (box.bottom - box.top) * photo.height
        val half = max(width, height) * (0.5f + CROP_PADDING)
        val x = (box.left + box.right) / 2 * photo.width
        val y = (box.top + box.bottom) / 2 * photo.height
        // A square that stays inside the picture.
        val side = min(half * 2, min(photo.width, photo.height).toFloat())
        val left = (x - side / 2).coerceIn(0f, photo.width - side).roundToInt()
        val top = (y - side / 2).coerceIn(0f, photo.height - side).roundToInt()
        val size = side.roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(CROP_SIZE, CROP_SIZE, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(
            photo,
            Rect(left, top, left + size, top + size),
            Rect(0, 0, CROP_SIZE, CROP_SIZE),
            Paint(Paint.FILTER_BITMAP_FLAG)
        )
        val bytes = ByteArrayOutputStream()
        out.compress(Bitmap.CompressFormat.WEBP_LOSSY, CROP_QUALITY, bytes)
        out.recycle()
        photo.recycle()
        return bytes.toByteArray()
    }

    /** Upright (ImageDecoder applies the EXIF rotation) and at most [DECODE_EDGE] long. */
    private fun decode(image: File, edge: Int = DECODE_EDGE): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(image)) { decoder, info, _ ->
            val longest = max(info.size.width, info.size.height)
            if (longest > edge) {
                val scale = edge.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: IOException) {
        null
    }

    /** Height x width x 3 floats from 0 to 255, as both models take them. */
    private fun floats(bitmap: Bitmap, blueFirst: Boolean): ByteBuffer {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val buffer = direct(pixels.size * 3 * Float.SIZE_BYTES)
        for (pixel in pixels) {
            val red = (pixel shr 16 and 0xff).toFloat()
            val green = (pixel shr 8 and 0xff).toFloat()
            val blue = (pixel and 0xff).toFloat()
            buffer.putFloat(if (blueFirst) blue else red)
            buffer.putFloat(green)
            buffer.putFloat(if (blueFirst) red else blue)
        }
        buffer.rewind()
        return buffer
    }

    private fun direct(bytes: Int): ByteBuffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())

    override fun close() {
        detector.close()
        recognizer.close()
    }
}
