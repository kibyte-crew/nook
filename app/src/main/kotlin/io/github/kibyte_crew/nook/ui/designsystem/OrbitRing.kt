package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** A dashed ring with an accent dot going round it, around [content]. */
@Composable
fun OrbitRing(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val accent = MaterialTheme.colorScheme.primary
    val time = looping(ORBIT_MS)
    Box(modifier.size(RING_SIZE), Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val dot = 5.dp.toPx()
            val radius = size.minDimension / 2 - dot
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawCircle(Volt.Outline, radius, style = Stroke(1.dp.toPx(), pathEffect = dash))
            rotate(time.value * FULL_TURN) { drawCircle(accent, dot, Offset(center.x, center.y - radius)) }
        }
        content()
    }
}

private val RING_SIZE = 190.dp
private const val ORBIT_MS = 8_000
private const val FULL_TURN = 360f
