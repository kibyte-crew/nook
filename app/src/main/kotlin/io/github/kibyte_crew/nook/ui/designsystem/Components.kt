package io.github.kibyte_crew.nook.ui.designsystem

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppTheme

/** Centered empty-state message with an optional action (e.g. "No photos yet" + Import). */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .appear()
            .fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Six dots that fill as digits are entered. Announces progress, never the digits. */
@Composable
fun PinDots(length: Int, modifier: Modifier = Modifier, total: Int = 6, isError: Boolean = false) {
    val description = stringResource(R.string.pin_dots_description, length, total)
    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { i ->
            val filled = i < length
            val scale by animateFloatAsState(if (filled) 1f else EMPTY_DOT_SCALE, label = "dot")
            val color = when {
                isError -> MaterialTheme.colorScheme.error
                filled -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            Box(
                Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(color, CircleShape)
            )
        }
    }
}

private val KEY_ROWS = listOf(
    listOf('1' to "", '2' to "ABC", '3' to "DEF"),
    listOf('4' to "GHI", '5' to "JKL", '6' to "MNO"),
    listOf('7' to "PQRS", '8' to "TUV", '9' to "WXYZ")
)
private val KEY_SIZE = 76.dp
private val KEY_GAP = 22.dp
private const val EMPTY_DOT_SCALE = 0.6f
private const val PRESSED_KEY_SCALE = 0.9f
private const val DISABLED_ALPHA = 0.35f

/** Larger text than this leaves no room for the letters inside a key. */
private const val MAX_FONT_SCALE_FOR_LETTERS = 1.3f

/** Numeric keypad used for PIN entry (no system keyboard, so no keyboard learning or clipboard). */
@Composable
fun PinPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        KEY_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                row.forEach { (digit, letters) -> PinKey(digit, letters, enabled) { onDigit(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            Spacer(Modifier.size(KEY_SIZE))
            PinKey('0', "", enabled) { onDigit('0') }
            val tick = rememberKeyTick()
            IconButton(
                onClick = {
                    tick()
                    onBackspace()
                },
                enabled = enabled,
                modifier = Modifier.size(KEY_SIZE)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = stringResource(R.string.pin_backspace))
            }
        }
    }
}

/** A round key that shrinks and lights up while pressed. */
@Composable
private fun PinKey(digit: Char, letters: String, enabled: Boolean, onClick: () -> Unit) {
    val tick = rememberKeyTick()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_KEY_SCALE else 1f, label = "key")
    val colors = MaterialTheme.colorScheme
    val showLetters = LocalDensity.current.fontScale <= MAX_FONT_SCALE_FOR_LETTERS
    val glassy = LocalAppTheme.current == AppTheme.GLASS
    val rest = if (glassy) Color.Transparent else colors.surfaceContainerHigh
    Surface(
        onClick = {
            tick()
            onClick()
        },
        modifier = Modifier
            .size(KEY_SIZE)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (glassy) Modifier.glass(CircleShape) else Modifier),
        enabled = enabled,
        shape = CircleShape,
        color = if (pressed) colors.primary else rest,
        contentColor = if (pressed) colors.onPrimary else colors.onSurface,
        interactionSource = interaction
    ) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(digit.toString(), style = MaterialTheme.typography.headlineMedium)
            if (showLetters && letters.isNotEmpty()) {
                // Decoration only; screen readers say just the digit.
                Text(
                    letters,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.alpha(0.55f).clearAndSetSemantics {}
                )
            }
        }
    }
}

/** The system keypad vibration; it follows the phone's touch feedback setting. */
@Composable
private fun rememberKeyTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } }
}
