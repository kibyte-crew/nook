package io.github.kibyte_crew.nook.ui.designsystem

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// What makes the floating bar look like it sits above the page: a shadow under it, light on top.

/**
 * A shadow around a capsule, never under it: a see-through bar would show it as a smudge inside.
 * Draws outside the bounds, so goes before any clip.
 */
@Composable
fun Modifier.lift(depth: Dp = 10.dp): Modifier {
    val strength = if (LocalLightLook.current) LIGHT_SHADOW else DARK_SHADOW
    return drawBehind {
        val corner = CornerRadius(size.minDimension / 2)
        val capsule = Path().apply { addRoundRect(RoundRect(size.toRect(), corner)) }
        clipPath(capsule, ClipOp.Difference) {
            // A wide soft shadow for height, and a tight one for the edge.
            shadow(corner, depth.toPx(), (depth * 2).toPx(), strength)
            shadow(corner, (depth / 5).toPx(), (depth / 2).toPx(), strength * CONTACT)
        }
    }
}

private fun DrawScope.shadow(corner: CornerRadius, drop: Float, blur: Float, alpha: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.Black.copy(alpha = alpha).toArgb()
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    drawIntoCanvas {
        it.nativeCanvas.drawRoundRect(0f, drop, size.width, size.height + drop, corner.x, corner.y, paint)
    }
}

/** The solid bar: a surface lit from above. */
@Composable
fun Modifier.raisedSurface(): Modifier {
    val light = LocalLightLook.current
    val sheen = Color.White.copy(alpha = if (light) 0.85f else 0.12f)
    val under = if (light) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.06f)
    val top = if (light) Color.White else Color.White.copy(alpha = 0.34f)
    return clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
        .background(Brush.verticalGradient(listOf(sheen, Color.Transparent)))
        .border(1.dp, Brush.verticalGradient(listOf(top, under)), CircleShape)
}

/** The selected tab, one step above the bar; [amount] goes from 0 to 1 as it becomes selected. */
@Composable
fun Modifier.selectedPill(amount: Float): Modifier {
    val light = LocalLightLook.current
    val fill = Color.White.copy(alpha = amount * if (light) 1f else 0.14f)
    val sheen = Color.White.copy(alpha = amount * if (light) 0f else 0.12f)
    val top = Color.White.copy(alpha = amount * if (light) 1f else 0.4f)
    val under = (if (light) Color.Black else Color.White).copy(alpha = amount * 0.08f)
    return clip(CircleShape)
        .background(fill)
        .background(Brush.verticalGradient(listOf(sheen, Color.Transparent)))
        .border(1.dp, Brush.verticalGradient(listOf(top, under)), CircleShape)
}

private const val DARK_SHADOW = 0.6f
private const val LIGHT_SHADOW = 0.2f
private const val CONTACT = 0.7f
