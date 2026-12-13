package io.github.kibyte_crew.nook.ui.viewer

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments
import io.github.kibyte_crew.nook.ui.designsystem.appear
import io.github.kibyte_crew.nook.ui.designsystem.pop
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The shapes offered; [ratio] is width over height, and null leaves it free. */
private enum class CropShape(val ratio: Float?, val label: String?) {
    FREE(null, null),
    SQUARE(1f, "1:1"),
    PORTRAIT(4f / 5f, "4:5"),
    WIDE(16f / 9f, "16:9")
}

/**
 * Straighten on the dial, turn in quarters, and crop to a free or fixed shape. [onSave] is given
 * the finished picture, which is kept beside the original.
 */
@Composable
fun CropScreen(file: File, saving: Boolean, onSave: (Bitmap) -> Unit, onDismiss: () -> Unit) {
    var turns by remember { mutableIntStateOf(0) }
    var tilt by remember { mutableFloatStateOf(0f) }
    var shape by remember { mutableStateOf(CropShape.FREE) }
    // A fixed shape tapped again stands the other way.
    var flipped by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(WholePicture) }
    val decoded by produceState<Bitmap?>(null, file) { value = decode(file) }
    val shown = remember(decoded, turns) { decoded?.let { turned(it, turns) } }
    val aspect = shown?.let { it.width.toFloat() / it.height } ?: 1f
    fun ratioOf(of: CropShape, stood: Boolean) = of.ratio?.let { (if (stood) 1f / it else it) / aspect }
    // The box and the tilt glide to a chosen value; a finger on either takes over at once.
    val scope = rememberCoroutineScope()
    var boxGlide by remember { mutableStateOf<Job?>(null) }
    var tiltGlide by remember { mutableStateOf<Job?>(null) }
    fun glideBox(to: Rect) {
        boxGlide?.cancel()
        boxGlide =
            scope.launch {
                animate(Rect.VectorConverter, box, to, animationSpec = tween(MOTION_MS)) { at, _ -> box = at }
            }
    }
    fun glideTilt(to: Float) {
        tiltGlide?.cancel()
        tiltGlide = scope.launch { animate(tilt, to, animationSpec = tween(MOTION_MS)) { at, _ -> tilt = at } }
    }
    fun clearShape() {
        shape = CropShape.FREE
        flipped = false
    }
    // How far the picture still has to turn after a rotate, and how many there have been.
    val spin = remember { Animatable(0f) }
    var spins by remember { mutableIntStateOf(0) }
    val spun by animateFloatAsState(spins * QUARTER_TURN, tween(MOTION_MS), label = "rotate icon")
    // The degrees give a little bounce on coming back to level.
    val bounce = remember { Animatable(1f) }
    var tilted by remember { mutableStateOf(false) }
    LaunchedEffect(tilt == 0f) {
        if (tilt != 0f) {
            tilted = true
        } else if (tilted) {
            tilted = false
            bounce.pop()
        }
    }
    val changed = turns != 0 || tilt != 0f || box != WholePicture
    Dialog({
        if (!saving) onDismiss()
    }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Volt.Background).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().riseIn(0), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                IconButton(onClick = onDismiss, enabled = !saving) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.action_cancel))
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        boxGlide?.cancel()
                        tiltGlide?.cancel()
                        turns = (turns + 1) % QUARTERS
                        clearShape()
                        box = WholePicture
                        tilt = 0f
                        spins++
                        // Set before the turned picture is first drawn, so it starts where the old one was.
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            spin.snapTo(-QUARTER_TURN)
                            spin.animateTo(0f, tween(MOTION_MS))
                        }
                    },
                    enabled = !saving
                ) {
                    Icon(
                        Icons.Outlined.RotateRight,
                        stringResource(R.string.crop_rotate),
                        Modifier.graphicsLayer { rotationZ = spun }
                    )
                }
                TextButton(
                    onClick = {
                        clearShape()
                        if (turns == 0) {
                            glideBox(WholePicture)
                            glideTilt(0f)
                        } else {
                            turns = 0
                            box = WholePicture
                            tilt = 0f
                        }
                    },
                    enabled = !saving && changed
                ) { Text(stringResource(R.string.crop_reset)) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp), Alignment.Center) {
                if (shown == null || saving) {
                    CircularProgressIndicator()
                } else {
                    Box(
                        Modifier.fillMaxSize().appear().graphicsLayer {
                            rotationZ = spin.value
                            val shrunk = 1f - SPIN_SHRINK * kotlin.math.abs(spin.value) / QUARTER_TURN
                            scaleX = shrunk
                            scaleY = shrunk
                        }
                    ) {
                        Picture(shown, tilt, box, ratioOf(shape, flipped)) {
                            boxGlide?.cancel()
                            box = it
                        }
                    }
                }
            }
            VoltLabel(
                stringResource(R.string.crop_degrees, tilt.roundToInt()),
                Modifier.riseIn(1).graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                },
                color = MaterialTheme.colorScheme.primary,
                size = 16.sp
            )
            Box(Modifier.riseIn(2)) {
                Dial(tilt, enabled = !saving) {
                    tiltGlide?.cancel()
                    tilt = it
                }
            }
            val portrait = stringResource(R.string.crop_free)
            Row(Modifier.riseIn(3).horizontalScroll(rememberScrollState())) {
                VoltSegments(
                    CropShape.entries,
                    shape,
                    label = {
                        val name = it.label ?: portrait
                        if (it == shape && flipped) name.split(':').reversed().joinToString(":") else name
                    },
                    onSelect = {
                        flipped = it == shape && !flipped
                        shape = it
                        ratioOf(it, flipped)?.let { ratio -> glideBox(centred(ratio)) }
                    }
                )
            }
            VoltButton(
                stringResource(R.string.crop_save_copy),
                { shown?.let { onSave(cut(it, box, tilt)) } },
                Modifier.fillMaxWidth().riseIn(4),
                enabled = shown != null && !saving && changed
            )
        }
    }
}

/** A ruler to drag for straightening, a degree to a tick. */
@Composable
private fun Dial(degrees: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val latest by rememberUpdatedState(degrees)
    val change by rememberUpdatedState(onChange)
    val label = stringResource(R.string.crop_straighten)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(degrees, -MOST_TILT..MOST_TILT)
                setProgress {
                    change(it.coerceIn(-MOST_TILT, MOST_TILT))
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                // The finger's own count, so snapping to level doesn't swallow small movements.
                var raw = 0f
                detectHorizontalDragGestures(onDragStart = { raw = latest }) { event, by ->
                    event.consume()
                    raw = (raw - by / TICK.toPx()).coerceIn(-MOST_TILT, MOST_TILT)
                    change(if (kotlin.math.abs(raw) < LEVEL) 0f else raw)
                }
            }
    ) {
        val gap = TICK.toPx()
        val reach = (size.width / 2 / gap).toInt()
        for (tick in (degrees - reach).roundToInt()..(degrees + reach).roundToInt()) {
            if (kotlin.math.abs(tick) > MOST_TILT) continue
            val x = center.x + (tick - degrees) * gap
            val tall = if (tick % 5 == 0) 24.dp.toPx() else 14.dp.toPx()
            val fade = 1f - (kotlin.math.abs(x - center.x) / center.x).coerceIn(0f, 1f)
            drawLine(
                Volt.Text.copy(alpha = fade),
                Offset(x, center.y - tall / 2),
                Offset(x, center.y + tall / 2),
                1.5.dp.toPx()
            )
        }
        drawLine(
            accent,
            Offset(center.x, 2.dp.toPx()),
            Offset(center.x, size.height - 2.dp.toPx()),
            3.dp.toPx(),
            StrokeCap.Round
        )
    }
}

/** The tilted picture fitted to the space, with the box to keep and its thirds drawn over it. */
@Composable
private fun Picture(bitmap: Bitmap, tilt: Float, box: Rect, ratio: Float?, onChange: (Rect) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val latest by rememberUpdatedState(box)
    val shape by rememberUpdatedState(ratio)
    val change by rememberUpdatedState(onChange)
    // While a finger is on the box its corners grow and the grid brightens.
    var held by remember { mutableStateOf(false) }
    val grip by animateFloatAsState(if (held) 1f else 0f, tween(MOTION_MS), label = "held")
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        val fit = minOf(constraints.maxWidth.toFloat() / bitmap.width, constraints.maxHeight.toFloat() / bitmap.height)
        val frame =
            with(LocalDensity.current) { Modifier.size((bitmap.width * fit).toDp(), (bitmap.height * fit).toDp()) }
        val grown = coverScale(tilt, bitmap.width.toFloat() / bitmap.height)
        Box(frame.clipToBounds()) {
            Image(
                remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    rotationZ = tilt
                    scaleX = grown
                    scaleY = grown
                }
            )
        }
        Canvas(
            frame.pointerInput(bitmap) {
                var taken: Grip? = null
                detectDragGestures(
                    onDragEnd = { held = false },
                    onDragCancel = { held = false },
                    onDragStart = {
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        val reach = Offset(REACH.toPx() / width, REACH.toPx() / height)
                        taken = gripAt(latest, Offset(it.x / width, it.y / height), reach)
                        held = taken != null
                    }
                ) { event, by ->
                    event.consume()
                    taken?.let { change(dragged(latest, it, Offset(by.x / size.width, by.y / size.height), shape)) }
                }
            }
        ) {
            val at = Offset(box.left * size.width, box.top * size.height)
            val kept = Size(box.width * size.width, box.height * size.height)
            val dim = Color.Black.copy(alpha = 0.6f)
            drawRect(dim, size = Size(size.width, at.y))
            drawRect(dim, Offset(0f, at.y + kept.height), Size(size.width, size.height - at.y - kept.height))
            drawRect(dim, Offset(0f, at.y), Size(at.x, kept.height))
            drawRect(dim, Offset(at.x + kept.width, at.y), Size(size.width - at.x - kept.width, kept.height))
            val line = 1.dp.toPx()
            drawRect(Color.White, at, kept, style = Stroke(line))
            for (third in 1..2) {
                val x = at.x + kept.width * third / 3
                val y = at.y + kept.height * third / 3
                drawLine(
                    Color.White.copy(alpha = 0.3f + 0.5f * grip),
                    Offset(x, at.y),
                    Offset(x, at.y + kept.height),
                    line
                )
                drawLine(
                    Color.White.copy(alpha = 0.3f + 0.5f * grip),
                    Offset(at.x, y),
                    Offset(at.x + kept.width, y),
                    line
                )
            }
            // An accent bracket on each corner.
            val arm = (20 + 8 * grip).dp.toPx()
            val thick = (4 + 2 * grip).dp.toPx()
            for (right in listOf(false, true)) {
                for (bottom in listOf(false, true)) {
                    val corner = Offset(at.x + if (right) kept.width else 0f, at.y + if (bottom) kept.height else 0f)
                    drawLine(accent, corner, corner + Offset(if (right) -arm else arm, 0f), thick, StrokeCap.Round)
                    drawLine(accent, corner, corner + Offset(0f, if (bottom) -arm else arm), thick, StrokeCap.Round)
                }
            }
        }
    }
}

/** Upright as its EXIF says, and no longer than [LONGEST] a side, to stay within memory. */
internal suspend fun decode(file: File, atMost: Int = LONGEST): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > atMost) {
                decoder.setTargetSize(info.size.width * atMost / longest, info.size.height * atMost / longest)
            }
        }
    }.getOrNull()
}

private fun turned(bitmap: Bitmap, turns: Int): Bitmap = if (turns == 0) {
    bitmap
} else {
    val matrix = Matrix().apply { postRotate(turns * 90f) }
    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/** The part inside [box] of the picture tilted by [tilt], drawn straight into a picture that size. */
private fun cut(bitmap: Bitmap, box: Rect, tilt: Float): Bitmap {
    val x = (box.left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
    val y = (box.top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
    val width = (box.width * bitmap.width).roundToInt().coerceIn(1, bitmap.width - x)
    val height = (box.height * bitmap.height).roundToInt().coerceIn(1, bitmap.height - y)
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val grown = coverScale(tilt, bitmap.width.toFloat() / bitmap.height)
    val matrix = Matrix().apply {
        postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
        postScale(grown, grown)
        postRotate(tilt)
        postTranslate(bitmap.width / 2f - x, bitmap.height / 2f - y)
    }
    android.graphics.Canvas(out).drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

private val REACH = 32.dp
private const val QUARTERS = 4
private const val LONGEST = 4096
private const val QUARTER_TURN = 90f
private const val SPIN_SHRINK = 0.2f
private const val MOST_TILT = 45f
private const val LEVEL = 0.5f
private val TICK = 9.dp
