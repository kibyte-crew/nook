package io.github.kibyte_crew.nook.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel

private val CHART_HEIGHT = 80.dp

/** The largest text scale at which six columns still hold their month names. */
private const val CHART_FONT_SCALE = 1.3f
private val BAR_SHAPE = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)

@Composable
internal fun StatsSection(title: String) {
    VoltHeading(title, Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() }, size = 24.sp)
}

@Composable
internal fun StatsCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Volt.Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (title != null) VoltLabel(title, maxLines = 2)
        content()
    }
}

/**
 * A name and its number on one line, or the number on its own line below when both don't fit, so neither is
 * squeezed at large font sizes. [mark] is the colour key beside the name.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatRow(label: String, value: String, mark: Float? = null) {
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            Modifier.padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (mark != null) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(accent(mark)))
            }
            Text(label, color = Volt.TextDim, fontSize = 14.sp)
        }
        Text(value, color = Volt.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun accent(alpha: Float) = MaterialTheme.colorScheme.primary.copy(alpha = alpha)

@Composable
internal fun StatBar(label: String, value: String, fraction: Float) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StatRow(label, value)
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Volt.Text.copy(alpha = 0.1f))) {
            Box(
                Modifier.fillMaxWidth(
                    fraction.coerceIn(0f, 1f)
                ).fillMaxHeight().clip(CircleShape).background(accent(1f))
            )
        }
    }
}

/** One bar cut into shares; the rows under it name them, so it says nothing to a screen reader. */
@Composable
internal fun SplitBar(parts: List<Pair<Long, Float>>) {
    Row(
        Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        parts.filter { it.first > 0 }.forEach { (bytes, alpha) ->
            Box(Modifier.weight(bytes.toFloat()).fillMaxHeight().background(accent(alpha)))
        }
    }
}

@Composable
internal fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Volt.Surface).padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        VoltHeading(value, size = 32.sp)
        VoltLabel(label, maxLines = 2)
    }
}

/** Two tiles to a row, level with each other. */
@Composable
internal fun StatTiles(tiles: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (value, label) -> StatTile(value, label, Modifier.weight(1f)) }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** Upright bars for counts over time. Only the tallest is numbered on screen; all are read aloud. */
@Composable
internal fun ColumnChart(title: String, bars: List<Pair<String, Int>>) {
    val most = bars.maxOf { it.second }.coerceAtLeast(1)
    val peak = bars.indexOfFirst { it.second == most }
    val spoken = bars.joinToString { "${it.first}: ${it.second}" }
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(CHART_FONT_SCALE))
    StatsCard(title) {
        CompositionLocalProvider(LocalDensity provides capped) {
            Bars(bars, most, peak, spoken)
        }
    }
}

@Composable
private fun Bars(bars: List<Pair<String, Int>>, most: Int, peak: Int, spoken: String) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEachIndexed { index, (label, count) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                VoltLabel(
                    if (index == peak) count.toString() else " ",
                    Modifier.wrapContentWidth(unbounded = true),
                    color = Volt.Text
                )
                Box(Modifier.height(CHART_HEIGHT), Alignment.BottomCenter) {
                    if (count > 0) {
                        val tall = (CHART_HEIGHT * (count.toFloat() / most)).coerceAtLeast(3.dp)
                        Box(Modifier.size(24.dp, tall).clip(BAR_SHAPE).background(accent(1f)))
                    }
                }
                VoltLabel(label, Modifier.padding(top = 4.dp))
            }
        }
    }
}
