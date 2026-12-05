package io.github.kibyte_crew.nook.ui.designsystem

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.data.datastore.AppTheme

// Glass: see-through panels with a lit edge. Where the system can blur, bars frost what is behind them.

/** 0 is clear glass, 1 is fully tinted. */
val LocalGlassTint = staticCompositionLocalOf { 0f }

/** What a frosted panel may show blurred behind itself. */
class GlassSource(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

val LocalGlassSource = staticCompositionLocalOf<GlassSource?> { null }

@Composable
fun rememberGlassSource(): GlassSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassSource(layer) }
}

/** Marks the content that panels in front of it frost. */
@Composable
fun Modifier.glassSource(source: GlassSource): Modifier = if (LocalAppTheme.current != AppTheme.GLASS) {
    this
} else {
    onGloballyPositioned { source.origin = it.positionInWindow() }
        .drawWithContent {
            source.layer.record { this@drawWithContent.drawContent() }
            drawLayer(source.layer)
        }
}

/** A card or control: glass under the glass theme, otherwise filled with [color]. */
@Composable
fun Modifier.panel(shape: Shape, color: Color): Modifier =
    if (LocalAppTheme.current == AppTheme.GLASS) glass(shape) else clip(shape).background(color)

/** The glass itself. It frosts [LocalGlassSource] when there is one. */
fun Modifier.glass(shape: Shape): Modifier = composed {
    val tint = LocalGlassTint.current
    val light = LocalLightLook.current
    val source = LocalGlassSource.current?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
    clip(shape)
        .then(if (source != null) Modifier.frost(source, tint) else Modifier)
        // Thickens as it tints, so text stays readable over busy photos.
        .background((if (light) Color.White else Color(0xFF101528)).copy(alpha = tint * 0.7f))
        .background(
            Brush.verticalGradient(
                if (light) {
                    listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.40f))
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.10f + tint * 0.08f),
                        Color.White.copy(alpha = 0.04f + tint * 0.06f)
                    )
                }
            )
        )
        .border(1.dp, if (light) lightRim else rim, shape)
}

/** On pale glass the edge is white, shading to grey. */
private val lightRim = Brush.linearGradient(
    0f to Color.White,
    0.5f to Color.Black.copy(alpha = 0.10f),
    1f to Color.White
)

/** Light catching the top-left and bottom-right edges. */
private val rim = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.55f),
    0.35f to Color.White.copy(alpha = 0.08f),
    0.7f to Color.White.copy(alpha = 0.06f),
    1f to Color.White.copy(alpha = 0.32f)
)

private fun Modifier.frost(source: GlassSource, tint: Float): Modifier = composed {
    val blurred = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { position = it.positionInWindow() }
        .drawBehind {
            val radius = (MIN_BLUR + tint * EXTRA_BLUR).dp.toPx()
            blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            blurred.record {
                val shift = source.origin - position
                translate(shift.x, shift.y) { drawLayer(source.layer) }
            }
            drawLayer(blurred)
        }
}

private const val MIN_BLUR = 4f
private const val EXTRA_BLUR = 22f
