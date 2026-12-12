package io.github.kibyte_crew.nook.ui.designsystem

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.data.datastore.AccentColor

/** The Volt palette. The accent is [MaterialTheme.colorScheme]'s primary. */
object Volt {
    val Background = Color(0xFF050505)
    val Surface = Color(0xFF171715)
    val Divider = Color(0xFF1E1E1B)
    val Outline = Color(0xFF33332F)
    val Text = Color(0xFFF4F4EE)
    val TextDim = Color(0xFF8A8A82)
    val Destructive = Color(0xFFFF5C4D)
}

val AccentColor.color: Color
    get() = when (this) {
        AccentColor.LIME -> Color(0xFFD4FF3F)
        AccentColor.CYAN -> Color(0xFF3FE8FF)
        AccentColor.ORANGE -> Color(0xFFFF9F2E)
        AccentColor.PINK -> Color(0xFFFF6FD0)
        AccentColor.VIOLET -> Color(0xFFB99CFF)
        AccentColor.WHITE -> Color(0xFFF4F4EE)
    }

/** Amber used for "not backed up" warnings. */
val WarningAmber = Color(0xFFFFB300)

/** Marks something finished. */
val SuccessGreen = Color(0xFF34C759)

private fun voltColors(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.Black,
    primaryContainer = Volt.Surface,
    onPrimaryContainer = Volt.Text,
    secondary = Volt.TextDim,
    onSecondary = Color.Black,
    secondaryContainer = Volt.Surface,
    onSecondaryContainer = Volt.Text,
    tertiary = accent,
    error = Volt.Destructive,
    errorContainer = Color(0xFF3A1511),
    inverseSurface = Volt.Surface,
    inverseOnSurface = Volt.Text,
    background = Volt.Background,
    surface = Volt.Background,
    surfaceVariant = Volt.Surface,
    onBackground = Volt.Text,
    onSurface = Volt.Text,
    onSurfaceVariant = Volt.TextDim,
    outline = Volt.Outline,
    outlineVariant = Volt.Divider,
    surfaceContainerLowest = Volt.Background,
    surfaceContainerLow = Volt.Surface,
    surfaceContainer = Volt.Surface,
    surfaceContainerHigh = Volt.Surface,
    surfaceContainerHighest = Color(0xFF22221F)
)

/** The accent as a fill. */
@Composable
fun accentBrush(): Brush = SolidColor(MaterialTheme.colorScheme.primary)

private val VoltShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = TrayShape
)

// Dynamic color is off on purpose: Volt is the whole look.
// [accent] is null until the saved one has been read.
@Composable
fun NookTheme(accent: AccentColor? = AccentColor.LIME, content: @Composable () -> Unit) {
    // A change fades across. The animation only starts once the accent is known, so it begins
    // there and nothing fades from the default as the app opens.
    val color = if (accent == null) {
        AccentColor.LIME.color
    } else {
        animateColorAsState(accent.color, tween(MOTION_MS), label = "accent").value
    }
    MaterialTheme(
        colorScheme = voltColors(color),
        typography = remember { voltTypography() },
        shapes = VoltShapes,
        content = content
    )
}

/** Transparent bars with light icons. */
fun ComponentActivity.enableDarkEdgeToEdge() {
    val style = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
