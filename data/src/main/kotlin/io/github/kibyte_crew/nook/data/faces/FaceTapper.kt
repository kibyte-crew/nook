package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.media.FaceEngine
import io.github.kibyte_crew.nook.data.model.ItemId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/** Half the side of a box for a face that couldn't be found, of the photo's short edge. */
private const val GUESS_HALF = 0.06f
private const val SAME_FACE = 0.5f

/** What a tap on a photo led to. */
sealed interface TapResult {
    val item: ItemId

    /** A face to name; without an [embedding] nothing was found and [box] is just where the tap was. */
    class New(override val item: ItemId, val box: FaceBox, val embedding: FloatArray?) : TapResult

    /** There is already a box for this face. */
    class Existing(override val item: ItemId, val faceId: String) : TapResult

    /** The photo or the models couldn't be had. */
    class Unreadable(override val item: ItemId) : TapResult
}

/** Finds the face the user tapped on. Nothing is saved here. */
@Singleton
class FaceTapper @Inject constructor(
    private val db: NookDatabase,
    private val engine: FaceEngine,
    private val store: ModelStore,
    private val images: FaceImages,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    /** [x] and [y] are fractions of the photo, [aspect] its width over its height, [zoom] how far in. */
    suspend fun find(item: ItemId, x: Float, y: Float, aspect: Float, zoom: Float): TapResult = withContext(
        dispatchers.default
    ) {
        val files = store.installed()
        val entity = db.itemDao().getAll(listOf(item.value)).firstOrNull()
        if (files == null || entity == null) return@withContext TapResult.Unreadable(item)
        images.use(entity) { image ->
            if (image !is ImageFile.Ready) return@use TapResult.Unreadable(item)
            try {
                val found = engine.open(files).use { it.faceAt(image.file, x, y, 1f / zoom.coerceAtLeast(1f)) }
                val box = found?.box ?: guessBox(x, y, aspect, 1f, zoom)
                val boxes = db.faceDao().facesOf(item.value).mapNotNull { face ->
                    val left = face.left ?: return@mapNotNull null
                    face.id to FaceBox(left, face.top!!, face.right!!, face.bottom!!)
                }.toMap()
                sameFace(box, boxes)?.let { TapResult.Existing(item, it) }
                    ?: TapResult.New(item, box, found?.embedding)
            } catch (e: IllegalArgumentException) {
                logger.w(TAG, "The models couldn't be used", e)
                TapResult.Unreadable(item)
            }
        }
    }

    private companion object {
        const val TAG = "NookFaces"
    }
}

/** A square around the tap, for a photo [width] by [height]; smaller the further in [zoom] was. */
internal fun guessBox(x: Float, y: Float, width: Float, height: Float, zoom: Float = 1f): FaceBox {
    val half = GUESS_HALF * minOf(width, height) / zoom.coerceAtLeast(1f)
    val across = half / width
    val down = half / height
    return FaceBox(
        (x - across).coerceAtLeast(0f),
        (y - down).coerceAtLeast(0f),
        (x + across).coerceAtMost(1f),
        (y + down).coerceAtMost(1f)
    )
}

internal fun sameFace(box: FaceBox, boxes: Map<String, FaceBox>): String? =
    boxes.entries.map { it.key to it.value.iou(box) }.filter { it.second >= SAME_FACE }.maxByOrNull { it.second }?.first
