package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
/**
 * Layout of the lock and PIN screens: [content] from the top, [bottom] pinned to the end.
 * Scrolls when the screen is too short for both.
 */
@Composable
fun LockPage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = bottom)
        }
    }
}

/** Closes up the empty space the font leaves above and below capitals, so lines of a headline sit close. */
fun Modifier.tightLines() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height * TIGHT_LINE).toInt()
    layout(placeable.width, height) { placeable.place(0, -(placeable.height - height) / 2) }
}

private const val TIGHT_LINE = 0.74f
private const val LOCK_HEADLINE_SP = 72f

/** How wide a capital of the heading font is, in ems. A little over what it measures, to be safe. */
internal const val GLYPH_EM = 0.5f
internal const val MIN_HEADLINE_SP = 36f
private const val SIDE_PADDING_DP = 48f

/**
 * The headline's size in sp, kept so its widest word fits across the screen. Sp grows with the system
 * font, so at a large font a word would otherwise break in the middle.
 */
internal fun fitHeadlineSp(baseSp: Float, widestWordChars: Int, widthDp: Float, fontScale: Float): Float {
    val fits = widthDp / (widestWordChars * GLYPH_EM * fontScale.coerceAtLeast(1f))
    return maxOf(MIN_HEADLINE_SP, minOf(baseSp, fits))
}

/** [fitHeadlineSp] for these [lines] on this screen. */
@Composable
fun headlineSize(lines: List<String>, baseSp: Float): TextUnit {
    val width = LocalConfiguration.current.screenWidthDp - SIDE_PADDING_DP
    val fontScale = LocalDensity.current.fontScale
    return fitHeadlineSp(baseSp, lines.maxOf { it.length }, width, fontScale).sp
}

/** The title a word to a line, the last word in the accent, with the body or a problem under it. */
@Composable
fun LockHeading(title: String, body: String, problem: String = "") {
    val words = title.split(' ')
    val size = headlineSize(words, LOCK_HEADLINE_SP)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
        words.forEachIndexed { index, word ->
            VoltHeading(
                word,
                Modifier.tightLines(),
                size = size,
                color = if (index == words.lastIndex) MaterialTheme.colorScheme.primary else Volt.Text
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    // A problem takes the body's place; the room is kept, so the keypad below never moves.
    Text(
        problem.ifEmpty { body },
        style = MaterialTheme.typography.bodyMedium,
        color = if (problem.isEmpty()) Volt.TextDim else Volt.Destructive,
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
    )
}

private const val PIN_BARS = 6

/** The PIN as six bars that fill in, with the heading above it carrying any problem. */
@Composable
fun PinBars(length: Int, isError: Boolean, modifier: Modifier = Modifier) {
    PinDots(length, modifier.padding(vertical = 4.dp), PIN_BARS, isError)
}
