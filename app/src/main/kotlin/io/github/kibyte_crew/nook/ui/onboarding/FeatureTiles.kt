package io.github.kibyte_crew.nook.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.FanningCards
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.looping
import io.github.kibyte_crew.nook.ui.designsystem.ramp

// What Nook does, as tiles with a small moving picture each.

@Composable
internal fun FeatureTiles() {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Tile(R.string.feature_private_title, R.string.feature_private_body, Modifier.fillMaxWidth()) { PinDots() }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            val half = Modifier.weight(1f).fillMaxHeight()
            Tile(R.string.feature_space_title, R.string.feature_space_body, half) { ShrinkingBars() }
            Tile(R.string.feature_albums_title, R.string.feature_albums_body, half) { FanningCards(ART_HEIGHT) }
        }
    }
}

@Composable
private fun Tile(title: Int, note: Int, modifier: Modifier, art: @Composable () -> Unit) {
    Column(
        modifier.clip(SHAPE).background(Volt.Surface).semantics(mergeDescendants = true) {}
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        art()
        Column {
            VoltHeading(stringResource(title), size = 22.sp)
            Note(stringResource(note))
        }
    }
}

/** A PIN filling in, one dot after another. */
@Composable
internal fun PinDots(count: Int = PIN_DOTS) {
    val accent = MaterialTheme.colorScheme.primary
    val time = looping(PIN_MS)
    Art {
        val step = 18.dp.toPx()
        repeat(count) { i ->
            val t = (time.value - i * PIN_STAGGER + 1f) % 1f
            val filled = ramp(t, 0.1f, 0.2f) - ramp(t, 0.75f, 0.9f)
            val at = Offset(center.x + (i - (count - 1) / 2f) * step, center.y)
            drawCircle(Volt.Outline, 4.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            drawCircle(accent, 5.dp.toPx(), at, alpha = filled)
        }
    }
}

/** Files taking less room. */
@Composable
private fun ShrinkingBars() {
    val accent = MaterialTheme.colorScheme.primary
    val time = looping(SHRINK_MS)
    Art {
        val width = 12.dp.toPx()
        val step = 19.dp.toPx()
        repeat(BARS) { i ->
            val t = (time.value - i * BAR_STAGGER + 1f) % 1f
            val shrunk = ramp(t, 0.2f, 0.55f) - ramp(t, 0.85f, 1f)
            val height = size.height * (1f - 0.75f * shrunk)
            val left = center.x + (i - BARS / 2f) * step + (step - width) / 2
            drawRoundRect(
                accent,
                Offset(left, size.height - height),
                Size(width, height),
                CornerRadius(5.dp.toPx()),
                alpha = 1f - 0.4f * shrunk
            )
        }
    }
}

@Composable
private fun Art(draw: DrawScope.() -> Unit) {
    Canvas(Modifier.fillMaxWidth().height(ART_HEIGHT), draw)
}

private val ART_HEIGHT = 40.dp
private val GAP = 8.dp
private val SHAPE = RoundedCornerShape(22.dp)
private const val PIN_DOTS = 5
private const val PIN_MS = 3_000
private const val PIN_STAGGER = 0.05f
private const val BARS = 4
private const val SHRINK_MS = 3_400
private const val BAR_STAGGER = 0.03f
