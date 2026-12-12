package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Three cards spreading like an album, drawn to fit [height]. Decoration only. */
@Composable
fun FanningCards(height: Dp, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val time = looping(FAN_MS, RepeatMode.Reverse)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val open = ramp(time.value, 0.2f, 0.7f)
        val unit = size.height / DESIGN_HEIGHT
        // The middle card last, so it lies on top.
        card(-1, open, unit, Volt.Outline)
        card(1, open, unit, Volt.Outline)
        card(0, open, unit, accent)
    }
}

private fun DrawScope.card(side: Int, open: Float, unit: Float, color: Color) {
    val card = Size(CARD_WIDTH * unit, CARD_HEIGHT * unit)
    val corner = Offset(center.x - card.width / 2, center.y - card.height / 2)
    // The side cards already show past the middle one when closed.
    val aside = side * (CLOSED_APART + open * OPENS_BY) * CARD_WIDTH * unit
    val lift = -open * LIFT * unit
    withTransform({
        translate(aside, lift)
        rotate(side * open * FAN_DEGREES)
    }) { drawRoundRect(color, corner, card, CornerRadius(CORNER * unit)) }
}

/** 0 to 1 over and over. Stands still when "remove animations" is on. */
@Composable
internal fun looping(millis: Int, mode: RepeatMode = RepeatMode.Restart): State<Float> =
    rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), mode),
        label = "time"
    )

/** 0 before [from], 1 after [to], eased in between. */
internal fun ramp(t: Float, from: Float, to: Float): Float =
    FastOutSlowInEasing.transform(((t - from) / (to - from)).coerceIn(0f, 1f))

/** The height in dp that the card sizes above are measured against. */
private val DESIGN_HEIGHT = 45.dp.value
private const val CARD_WIDTH = 28f
private const val CARD_HEIGHT = 36f
private const val CORNER = 6.3f
private const val LIFT = 2.7f

/** How far a side card sits from the middle one, in card widths. */
private const val CLOSED_APART = 0.55f
private const val OPENS_BY = 0.29f
private const val FAN_MS = 3_600
private const val FAN_DEGREES = 14f
