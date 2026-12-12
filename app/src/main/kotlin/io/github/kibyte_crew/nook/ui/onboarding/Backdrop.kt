package io.github.kibyte_crew.nook.ui.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import kotlin.math.PI
import kotlin.math.sin

// The moving backdrop of the first run, taken from the website's home page. It loops, unlike the rest of
// Nook's motion, and stands still when the system's "remove animations" setting is on. Purely decoration.

/** A faint field of dots with a slow wave running through it. */
@Composable
internal fun DotField(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val phase by rememberInfiniteTransition(label = "dots").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(WAVE_MS, easing = LinearEasing)),
        label = "wave"
    )
    Canvas(modifier) {
        val step = DOT_SPACING.toPx()
        var x = step / 2
        while (x < size.width) {
            var y = step / 2
            while (y < size.height) {
                val wave = (sin(x.toDp().value / 90f + y.toDp().value / 120f + phase) + 1) / 2
                drawCircle(
                    color = if (wave > CREST) accent else Volt.TextDim,
                    radius = (1 + wave).dp.toPx(),
                    center = Offset(x, y),
                    alpha = 0.07f + wave * 0.14f
                )
                y += step
            }
            x += step
        }
    }
}

/**
 * Three tilted rows of large words sliding past each other: plain, outlined the other way, then accent.
 * [rows] are drawn in capitals; a "·" in a plain row takes the accent colour. It draws nothing useful to
 * a screen reader, so it has no semantics.
 */
@Composable
internal fun MarqueeBand(rows: Array<String>, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer(cacheSize = rows.size)
    // Sized in dp: the words are a picture, and growing with the font setting would only crowd the page.
    val style = with(LocalDensity.current) {
        TextStyle(
            fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = WORD_SIZE.toSp()
        )
    }
    // A fresh array arrives on every recomposition, so the text is what is compared.
    val words = remember(rows.contentHashCode(), style, accent, measurer) {
        rows.mapIndexed { index, row ->
            val unit = buildAnnotatedString {
                "${row.uppercase()} ".forEach { c ->
                    if (c == '·' && index == 0) withStyle(SpanStyle(color = accent)) { append(c) } else append(c)
                }
            }
            measurer.measure(unit, style, softWrap = false, maxLines = 1)
        }
    }
    val transition = rememberInfiniteTransition(label = "marquee")
    val progress = words.indices.map { index ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(if (index == 2) SLOW_ROW_MS else ROW_MS, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "row$index"
        )
    }
    Canvas(modifier.clipToBounds().clearAndSetSemantics {}) {
        val gap = 4.dp.toPx()
        val total = words.sumOf { it.size.height } + gap * (words.size - 1)
        var top = (size.height - total) / 2
        rotate(TILT_DEGREES) {
            words.forEachIndexed { index, word ->
                val width = word.size.width
                if (width > 0) {
                    // The second row runs the other way.
                    val shift = if (index == 1) 1 - progress[index].value else progress[index].value
                    // Starts and ends past the edges, so tilting never shows a bare corner.
                    var left = -width * (1 + shift)
                    while (left < size.width + width) {
                        when (index) {
                            1 -> drawText(word, Volt.TextDim, Offset(left, top), drawStyle = Stroke(1.dp.toPx()))
                            2 -> drawText(word, accent, Offset(left, top))
                            else -> drawText(word, Volt.Text, Offset(left, top))
                        }
                        left += width
                    }
                }
                top += word.size.height + gap
            }
        }
    }
}

private val DOT_SPACING = 28.dp
private val WORD_SIZE = 64.dp
private const val CREST = 0.93f
private const val WAVE_MS = 5_600
private const val ROW_MS = 9_000
private const val SLOW_ROW_MS = 13_000
private const val TILT_DEGREES = -6f
