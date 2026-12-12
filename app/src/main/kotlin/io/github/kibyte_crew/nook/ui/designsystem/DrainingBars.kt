package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/** Small bars emptying one after another, while space is being cleared. Decoration only. */
@Composable
fun DrainingBars(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val time = looping(DRAIN_MS)
    Canvas(modifier.size(24.dp, 20.dp)) {
        val step = size.width / BARS
        val width = step * BAR_SHARE
        repeat(BARS) { i ->
            val t = (time.value - i * STAGGER + 1f) % 1f
            val drained = ramp(t, 0.1f, 0.7f) - ramp(t, 0.85f, 1f)
            val height = size.height * (1f - DEPTH * drained)
            drawRoundRect(
                accent,
                Offset(i * step + (step - width) / 2, size.height - height),
                Size(width, height),
                CornerRadius(width / 2)
            )
        }
    }
}

private const val BARS = 4
private const val BAR_SHARE = 0.6f
private const val DEPTH = 0.8f
private const val STAGGER = 0.08f
private const val DRAIN_MS = 900
