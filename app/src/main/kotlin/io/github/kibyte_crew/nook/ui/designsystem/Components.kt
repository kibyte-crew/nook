package io.github.kibyte_crew.nook.ui.designsystem

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R

private val EMPTY_ART_HEIGHT = 100.dp

/** Centered empty-state message with an optional action (e.g. "No photos yet" + Import). */
@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .appear()
            .fillMaxSize()
            // Scrolls rather than clipping on a short screen or at a large font size.
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FanningCards(EMPTY_ART_HEIGHT)
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            VoltButton(actionLabel, onAction)
        }
    }
}

/** Six dots that fill as digits are entered. Announces progress, never the digits. */
@Composable
fun PinDots(length: Int, modifier: Modifier = Modifier, total: Int = 6, isError: Boolean = false) {
    val description = stringResource(R.string.pin_dots_description, length, total)
    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { i ->
            val color by animateColorAsState(
                when {
                    isError -> Volt.Destructive
                    i < length -> MaterialTheme.colorScheme.primary
                    else -> Volt.Outline
                },
                label = "bar"
            )
            Box(Modifier.size(width = 36.dp, height = 6.dp).background(color, CircleShape))
        }
    }
}

private val KEY_ROWS = listOf(
    listOf('1', '2', '3'),
    listOf('4', '5', '6'),
    listOf('7', '8', '9')
)
private val MAX_KEY_HEIGHT = 72.dp
private val MIN_KEY_HEIGHT = 44.dp
private val KEY_GAP = 8.dp
private val KEY_SHAPE = RoundedCornerShape(16.dp)
private const val KEY_SHARE_OF_HEIGHT = 0.085f
private const val PRESSED_KEY_SCALE = 0.95f
private const val DISABLED_ALPHA = 0.35f

/**
 * The size of a key's digit in sp. Sp grows with the system font, so a short key at a large font would
 * clip it; this keeps the digit's height within [DIGIT_SHARE_OF_KEY] of the key.
 */
internal fun keyDigitSp(keyHeightDp: Float, fontScale: Float): Float =
    minOf(MAX_DIGIT_SP, keyHeightDp * DIGIT_SHARE_OF_KEY / fontScale.coerceAtLeast(1f))

private const val MAX_DIGIT_SP = 34f
private const val DIGIT_SHARE_OF_KEY = 0.6f

/** Numeric keypad used for PIN entry (no system keyboard, so no keyboard learning or clipboard). */
@Composable
fun PinPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    // Shorter on a short screen or at a large font size, so the whole pad stays in view.
    val density = LocalDensity.current
    val height = (LocalConfiguration.current.screenHeightDp * KEY_SHARE_OF_HEIGHT / density.fontScale.coerceAtLeast(1f))
        .dp.coerceIn(MIN_KEY_HEIGHT, MAX_KEY_HEIGHT)
    Column(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalArrangement = Arrangement.spacedBy(KEY_GAP)
    ) {
        KEY_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                row.forEach { digit -> PinKey(digit, height, enabled, Modifier.weight(1f)) { onDigit(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            Spacer(Modifier.weight(1f).height(height))
            PinKey('0', height, enabled, Modifier.weight(1f)) { onDigit('0') }
            val tick = rememberKeyTick()
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(KEY_SHAPE)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = enabled, role = Role.Button) {
                        tick()
                        onBackspace()
                    },
                Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = stringResource(R.string.pin_backspace),
                    tint = Color.Black
                )
            }
        }
    }
}

/** A square-cornered key that shrinks and lights up while pressed. */
@Composable
private fun PinKey(digit: Char, height: Dp, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tick = rememberKeyTick()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_KEY_SCALE else 1f, label = "key")
    Surface(
        onClick = {
            tick()
            onClick()
        },
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        shape = KEY_SHAPE,
        color = if (pressed) MaterialTheme.colorScheme.primary else Volt.Surface,
        contentColor = if (pressed) Color.Black else Volt.Text,
        interactionSource = interaction
    ) {
        Box(contentAlignment = Alignment.Center) {
            VoltHeading(
                digit.toString(),
                size = keyDigitSp(height.value, LocalDensity.current.fontScale).sp,
                color = LocalContentColor.current
            )
        }
    }
}

/** The system keypad vibration; it follows the phone's touch feedback setting. */
@Composable
private fun rememberKeyTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } }
}
