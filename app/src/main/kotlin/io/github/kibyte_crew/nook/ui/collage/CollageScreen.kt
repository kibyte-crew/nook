package io.github.kibyte_crew.nook.ui.collage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments
import io.github.kibyte_crew.nook.ui.designsystem.appear
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Returns what starts a collage of the items given, and shows it until it is closed. */
@Composable
fun rememberCollageStarter(viewModel: CollageViewModel = hiltViewModel()): (List<ItemId>) -> Unit {
    val context = LocalContext.current.applicationContext
    val pick = stringResource(R.string.collage_pick)
    val failed = stringResource(R.string.save_failed)
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    if (viewModel.open) CollageScreen(viewModel)
    return { viewModel.start(it, onRefused = { say(pick) }, onFailed = { say(failed) }) }
}

private enum class Tab { LAYOUT, STYLE }

/** The output's shape, as width over height. */
private enum class Shape(val label: String, val ratio: Float) {
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f),
    TALL("9:16", 9f / 16f)
}

@Composable
private fun CollageScreen(viewModel: CollageViewModel) {
    val context = LocalContext.current
    val app = context.applicationContext
    val work = viewModel.work
    val count = work?.photos?.size ?: COLLAGE_PHOTOS.first
    val layouts = remember(count) { layoutsFor(count) }
    var layout by remember { mutableIntStateOf(0) }
    var shape by remember { mutableStateOf(Shape.PORTRAIT) }
    var style by remember { mutableStateOf(CollageStyle()) }
    var tab by remember { mutableStateOf(Tab.LAYOUT) }
    // Which photo is in each cell, and how each photo is framed.
    var order by remember(work) { mutableStateOf(List(count) { it }) }
    var framings by remember(work) { mutableStateOf(List(count) { Framing() }) }
    var picked by remember(work) { mutableStateOf<Int?>(null) }
    val month = remember(work) {
        work?.like?.displayTime?.let {
            DateTimeFormatter.ofPattern("MMM yyyy").format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
        }.orEmpty()
    }
    val font = remember { ResourcesCompat.getFont(context, R.font.barlow_condensed_extrabold) }
    val saved = stringResource(R.string.new_saved)
    val failed = stringResource(R.string.save_failed)
    val suffix = stringResource(R.string.new_collage_suffix)

    Dialog(
        { if (!viewModel.saving) viewModel.close() },
        DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            Modifier.fillMaxSize().background(Volt.Background).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().riseIn(0), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::close, enabled = !viewModel.saving) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.action_cancel))
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        layout = (layout + 1) % layouts.size
                        order = order.shuffled()
                        picked = null
                    },
                    enabled = work != null
                ) { Text(stringResource(R.string.collage_shuffle)) }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                if (work == null || viewModel.saving) {
                    CircularProgressIndicator()
                } else {
                    val ratio by animateFloatAsState(shape.ratio, tween(MOTION_MS), label = "shape")
                    val width = minOf(constraints.maxWidth.toFloat(), constraints.maxHeight * ratio)
                    val frame = with(LocalDensity.current) { Modifier.size(width.toDp(), (width / ratio).toDp()) }
                    Preview(
                        cells = layouts[layout],
                        photos = order.map { work.photos[it] },
                        framings = order.map { framings[it] },
                        style = style,
                        month = month,
                        font = font,
                        picked = picked,
                        onTap = { cell ->
                            // The second tap on another photo swaps the two.
                            val first = picked
                            picked = if (first == null) cell else null
                            if (first != null && first != cell) {
                                order = order.toMutableList().also { java.util.Collections.swap(it, first, cell) }
                            }
                        },
                        onReframe = { cell, to ->
                            framings = framings.toMutableList().also { it[order[cell]] = to }
                        },
                        modifier = frame.appear()
                    )
                }
            }
            VoltLabel(stringResource(R.string.collage_hint), color = Volt.TextDim)
            Column(
                Modifier.fillMaxWidth().riseIn(
                    1
                ).clip(RoundedCornerShape(28.dp)).background(Volt.Surface).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val layoutName = stringResource(R.string.collage_layout)
                val styleName = stringResource(R.string.collage_style)
                VoltSegments(Tab.entries, tab, label = {
                    if (it ==
                        Tab.LAYOUT
                    ) {
                        layoutName
                    } else {
                        styleName
                    }
                }, onSelect = { tab = it })
                // Both halves take the same room, so the preview doesn't jump between them.
                Box(contentAlignment = Alignment.Center) {
                    Column(Modifier.hidden(tab != Tab.LAYOUT), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            layouts.forEachIndexed { index, cells ->
                                Thumb(cells, index == layout, enabled = tab == Tab.LAYOUT) {
                                    layout = index
                                    picked = null
                                }
                            }
                        }
                        VoltSegments(Shape.entries, shape, label = { it.label }, onSelect = {
                            if (tab ==
                                Tab.LAYOUT
                            ) {
                                shape = it
                            }
                        })
                    }
                    val styling = tab == Tab.STYLE
                    StyleControls(style, styling, Modifier.hidden(!styling)) { style = it }
                }
            }
            VoltButton(
                stringResource(R.string.collage_save),
                {
                    val ready = work ?: return@VoltButton
                    val width = (LONG_SIDE * minOf(1f, shape.ratio)).toInt()
                    val height = (width / shape.ratio).toInt()
                    val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    paint(
                        Canvas(picture),
                        width.toFloat(),
                        height.toFloat(),
                        layouts[layout],
                        order.map { ready.photos[it] },
                        order.map { framings[it] },
                        style,
                        month,
                        font
                    )
                    viewModel.save(picture, suffix) {
                        Toast.makeText(app, if (it) saved else failed, Toast.LENGTH_SHORT).show()
                        if (it) viewModel.close()
                    }
                },
                Modifier.fillMaxWidth().riseIn(2),
                enabled = work != null && !viewModel.saving
            )
        }
    }
}

/** Takes its room without being seen or heard. */
private fun Modifier.hidden(hide: Boolean): Modifier =
    if (hide) alpha(0f).clearAndSetSemantics {} else this

/** The collage as it will be saved. Drag or pinch a photo to frame it; tap two to swap them. */
@Composable
private fun Preview(
    cells: List<Rect>,
    photos: List<Bitmap>,
    framings: List<Framing>,
    style: CollageStyle,
    month: String,
    font: android.graphics.Typeface?,
    picked: Int?,
    onTap: (Int) -> Unit,
    onReframe: (Int, Framing) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val label = stringResource(R.string.collage_hint)
    // A new layout grows out of the last one.
    var from by remember { mutableStateOf(cells) }
    var to by remember { mutableStateOf(cells) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(cells) {
        if (cells == to) return@LaunchedEffect
        from = to
        to = cells
        progress.snapTo(0f)
        progress.animateTo(1f, tween(MOTION_MS))
    }
    val shown = if (from.size == to.size) to.indices.map { lerp(from[it], to[it], progress.value) } else to
    val now by rememberUpdatedState(cells)
    val sizes by rememberUpdatedState(photos.map { Size(it.width.toFloat(), it.height.toFloat()) })
    val framed by rememberUpdatedState(framings)
    val looks by rememberUpdatedState(style)
    val tap by rememberUpdatedState(onTap)
    val reframe by rememberUpdatedState(onReframe)
    androidx.compose.foundation.Canvas(
        modifier
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectTapGestures { at -> cellAt(at, size.width, size.height, now, looks)?.let { tap(it.first) } }
            }
            .pointerInput(Unit) {
                // The photo under the first finger is the one that moves, wherever the finger goes.
                var held: Pair<Int, Rect>? = null
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = cellAt(down.position, size.width, size.height, now, looks)
                }
                held = null
            }
            .pointerInput(Unit) {
                var held: Pair<Int, Rect>? = null
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val cell = held?.takeIf { it.second.inflate(pan.getDistance()).contains(centroid) }
                        ?: cellAt(centroid - pan, size.width, size.height, now, looks)
                    held = cell
                    cell?.let { (index, box) -> reframe(index, reframed(framed[index], box, sizes[index], pan, zoom)) }
                }
            }
    ) {
        drawIntoCanvas {
            paint(it.nativeCanvas, size.width, size.height, shown, photos, framings, style, month, font)
        }
        picked?.let { index ->
            val box = placed(shown, photoArea(size.width, size.height, style), size.width * style.gap).getOrNull(index)
            if (box != null) drawRect(accent, box.topLeft, box.size, style = Stroke(3.dp.toPx()))
        }
    }
}

/** The cell at [at], with where it is. */
private fun cellAt(at: Offset, width: Int, height: Int, cells: List<Rect>, style: CollageStyle): Pair<Int, Rect>? {
    val boxes = placed(cells, photoArea(width.toFloat(), height.toFloat(), style), width * style.gap)
    val index = boxes.indexOfFirst { it.contains(at) }
    return if (index < 0) null else index to boxes[index]
}

/** A small drawing of a layout. */
@Composable
private fun Thumb(cells: List<Rect>, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val name = stringResource(R.string.collage_layout)
    androidx.compose.foundation.Canvas(
        Modifier
            .size(48.dp, 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else Volt.Background)
            .selectable(selected, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(5.dp)
    ) {
        placed(cells, Rect(Offset.Zero, size), 3.dp.toPx()).forEach {
            drawRect(if (selected) Color.Black else Volt.TextDim, it.topLeft, it.size)
        }
    }
}

@Composable
private fun StyleControls(
    style: CollageStyle,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (CollageStyle) -> Unit
) {
    val spacing = stringResource(R.string.collage_spacing)
    val corners = stringResource(R.string.collage_corners)
    val colourName = stringResource(R.string.collage_colour)
    val card = stringResource(R.string.collage_card)
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier.fillMaxWidth()) {
        VoltLabel(spacing, color = Volt.TextDim)
        Slider(
            style.gap,
            { onChange(style.copy(gap = it)) },
            Modifier.semantics { contentDescription = spacing },
            valueRange = 0f..MOST_GAP,
            enabled = enabled
        )
        VoltLabel(corners, color = Volt.TextDim)
        Slider(
            style.corner,
            { onChange(style.copy(corner = it)) },
            Modifier.semantics { contentDescription = corners },
            valueRange = 0f..MOST_CORNER,
            enabled = enabled
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFF4F1EA.toInt(), accent.toArgb(), 0xFF2B3A55.toInt())
                    .forEach { colour ->
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(colour))
                                .border(2.dp, if (colour == style.colour) accent else Volt.Outline, CircleShape)
                                .clickable(enabled = enabled) { onChange(style.copy(colour = colour)) }
                                .semantics { contentDescription = colourName }
                        )
                    }
            }
            VoltLabel(card, Modifier.padding(end = 8.dp), color = Volt.TextDim)
            Switch(
                style.card,
                // A black card would look like no card, so it starts as paper.
                { on ->
                    val paper = on && style.colour == 0xFF000000.toInt()
                    onChange(style.copy(card = on, colour = if (paper) 0xFFF4F1EA.toInt() else style.colour))
                },
                Modifier.semantics { contentDescription = card },
                enabled = enabled
            )
        }
    }
}

private const val MOST_GAP = 0.06f
private const val MOST_CORNER = 0.08f
private const val LONG_SIDE = 2400
