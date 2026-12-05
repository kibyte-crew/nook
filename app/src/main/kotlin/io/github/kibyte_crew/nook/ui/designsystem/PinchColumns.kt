package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Slack before adding a column, so finger jitter doesn't flip the layout back and forth. */
private const val ADD_COLUMN_BELOW = 0.96f

/** How far the grid gives when pinched past its first or last size. */
private const val OVERSCALE_MAX = 1.08f
private const val OVERSCALE_MIN = 0.94f
private const val SETTLE_MS = 220
private const val CROSS_FADE_MS = 240

/**
 * Pinch-to-resize for a grid. The grid is scaled to follow the fingers and gains or loses a column
 * where the new cells are the same size as the stretched old ones. Photos land in new places at that
 * point, so a picture of the old layout fades out over the new one.
 */
class PinchColumns(initial: Int, private val layer: GraphicsLayer, private val scope: CoroutineScope) {
    var columns by mutableIntStateOf(initial)
    private var scale by mutableFloatStateOf(1f)
    private var origin by mutableStateOf(TransformOrigin.Center)

    private var oldLayout by mutableStateOf<ImageBitmap?>(null)
    private var oldScale by mutableFloatStateOf(1f)
    private var oldAlpha by mutableFloatStateOf(0f)

    /** The grid is only recorded while a pinch is under way, so scrolling costs nothing extra. */
    private var recording by mutableStateOf(false)
    private var switching: Job? = null
    private var fading: Job? = null
    private var settling: Job? = null

    /** While the pinch moves cells itself. */
    val pinching get() = recording

    /** What the grid sits on. */
    var ground = Color.Black

    /** Goes on the grid itself. */
    val scaling = Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            transformOrigin = origin
        }
        .drawWithContent {
            if (recording) {
                layer.record {
                    drawRect(ground)
                    this@drawWithContent.drawContent()
                }
                drawLayer(layer)
            } else {
                drawContent()
            }
        }

    /** Draw this over the grid, inside the same parent. */
    @Composable
    fun OldLayout() {
        val picture = oldLayout ?: return
        Image(
            picture,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = oldScale
                scaleY = oldScale
                transformOrigin = origin
                alpha = oldAlpha
            }
        )
    }

    /** Goes on an unscaled parent of the grid, so finger positions aren't scaled as well. */
    fun detector(onSettled: () -> (Int) -> Unit) = Modifier.pointerInput(this) {
        awaitEachGesture {
            // Watch before the grid does, so two fingers never scroll it or open a photo.
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinching = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    if (!pinching) {
                        pinching = true
                        settling?.cancel()
                        recording = true
                        val centre = event.calculateCentroid()
                        origin = TransformOrigin(centre.x / size.width, centre.y / size.height)
                    }
                    zoomBy(event.calculateZoom())
                }
                if (pinching) event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            if (pinching) settle(onSettled())
        }
    }

    private fun zoomBy(zoom: Float) {
        val range = NookSettings.GRID_COLUMN_RANGE
        var next = scale * zoom
        if (columns == range.first) next = next.coerceAtMost(OVERSCALE_MAX)
        if (columns == range.last) next = next.coerceAtLeast(OVERSCALE_MIN)
        scale = next
        oldScale *= zoom
        if (switching?.isActive == true) return
        val target = when {
            columns > range.first && next >= columns / (columns - 1f) -> columns - 1
            columns < range.last && next < ADD_COLUMN_BELOW -> columns + 1
            else -> return
        }
        switching = scope.launch { switchTo(target) }
    }

    private suspend fun switchTo(target: Int) {
        // One frame, so the layer holds what is on screen now.
        withFrameNanos {}
        withFrameNanos {}
        val picture = layer.toImageBitmap()
        fading?.cancel()
        oldLayout = picture
        oldScale = scale
        oldAlpha = 1f
        // Keeps the cells the same size on screen across the change.
        scale *= target.toFloat() / columns
        columns = target
        fading = scope.launch {
            animate(1f, 0f, animationSpec = tween(CROSS_FADE_MS)) { value, _ -> oldAlpha = value }
            oldLayout = null
        }
    }

    /** Rounds to the nearer size, then eases back to normal scale. */
    private fun settle(onSettled: (Int) -> Unit) {
        settling = scope.launch {
            switching?.join()
            val fewer = columns - 1
            if (columns > NookSettings.GRID_COLUMN_RANGE.first && scale > (1f + columns / fewer.toFloat()) / 2f) {
                switchTo(fewer)
            }
            onSettled(columns)
            val start = scale
            val oldStart = oldScale
            animate(start, 1f, animationSpec = tween(SETTLE_MS)) { value, _ ->
                scale = value
                oldScale = oldStart * value / start
            }
            fading?.join()
            recording = false
        }
    }
}

@Composable
fun rememberPinchColumns(columns: Int): PinchColumns {
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val state = remember { PinchColumns(columns, layer, scope) }
    LaunchedEffect(columns) { state.columns = columns }
    return state
}
