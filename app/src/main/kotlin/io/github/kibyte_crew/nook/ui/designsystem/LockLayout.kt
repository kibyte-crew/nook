package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R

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

@Composable
fun LockHeading(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
fun LockCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/** The app icon inside rings of the accent colour that slowly breathe. */
@Composable
fun LockArt() {
    val accent = MaterialTheme.colorScheme.primary
    val breath = rememberInfiniteTransition(label = "lock").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    Box(Modifier.size(220.dp), Alignment.Center) {
        // Drawn, not laid out, so the animation costs no recomposition.
        Canvas(Modifier.fillMaxSize()) {
            val grow = breath.value
            val outer = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent), radius = outer))
            drawCircle(
                accent.copy(alpha = 0.05f + 0.05f * grow),
                outer * (0.84f + 0.1f * grow),
                style = Stroke(1.dp.toPx())
            )
            drawCircle(
                accent.copy(alpha = 0.10f + 0.08f * grow),
                outer * (0.64f + 0.05f * grow),
                style = Stroke(1.dp.toPx())
            )
        }
        Image(painterResource(R.drawable.app_art), contentDescription = null, modifier = Modifier.size(104.dp))
    }
}

private const val BREATH_MS = 2_600

data class LockPoint(val icon: ImageVector, val title: String, val value: String)

/** A single card with the vault's protections side by side. */
@Composable
fun LockStatus(points: List<LockPoint>) {
    Row(
        Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(28.dp))
            .padding(horizontal = 6.dp, vertical = 16.dp)
    ) {
        points.forEach { point ->
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    point.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    point.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(point.value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The dots, centred in their card, and under it the line that says what went wrong. */
@Composable
fun PinCard(length: Int, isError: Boolean, message: String) {
    LockCard { PinDots(length, Modifier.padding(vertical = 4.dp), isError = isError) }
    Spacer(Modifier.height(8.dp))
    // Always two lines tall, so a message appearing doesn't move the keypad.
    Text(
        message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        minLines = 2
    )
}
