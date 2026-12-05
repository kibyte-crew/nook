package io.github.kibyte_crew.nook.ui.designsystem

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.kibyte_crew.nook.data.datastore.AccentColor

// Dark only, on true black, so OLED pixels stay off behind the photos. Dynamic color is off on purpose.

private data class Accent(val primary: Long, val onPrimary: Long, val container: Long, val onContainer: Long)

private fun AccentColor.colors() = when (this) {
    AccentColor.WHITE -> Accent(0xFFF5F5F7, 0xFF111113, 0xFF3A3A3F, 0xFFFFFFFF)
    AccentColor.BLUE -> Accent(0xFF4C9BFF, 0xFF00172F, 0xFF123A66, 0xFFD6E7FF)
    AccentColor.ORANGE -> Accent(0xFFFF8A3D, 0xFF2B1200, 0xFF5C2B06, 0xFFFFDCC4)
    AccentColor.GREEN -> Accent(0xFF5BD68A, 0xFF00210F, 0xFF0F4D2A, 0xFFC8F5D8)
    AccentColor.PURPLE -> Accent(0xFFB69CFF, 0xFF1D0A4A, 0xFF3D2A78, 0xFFE9DDFF)
    AccentColor.PINK -> Accent(0xFFFF7BAC, 0xFF3A001C, 0xFF6B1F42, 0xFFFFD9E6)
    AccentColor.YELLOW -> Accent(0xFFFFD43B, 0xFF241A00, 0xFF544200, 0xFFFFEFB8)
}

/** The swatch shown for an accent in Settings. */
val AccentColor.swatch: Color get() = Color(colors().primary)

private val BlackColors = darkColorScheme(
    secondary = Color(0xFFB8BAC0),
    onSecondary = Color(0xFF1C1C1E),
    secondaryContainer = Color(0xFF2C2C30),
    onSecondaryContainer = Color(0xFFF2F2F4),
    tertiary = Color(0xFFD4B4F8),
    error = Color(0xFFFF6F66),
    errorContainer = Color(0xFF601410),
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF1C1C1E),
    onBackground = Color(0xFFF2F2F4),
    onSurface = Color(0xFFF2F2F4),
    onSurfaceVariant = Color(0xFF9B9CA3),
    outline = Color(0xFF6E7077),
    outlineVariant = Color(0xFF2E2E32),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF121214),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF202024),
    surfaceContainerHighest = Color(0xFF2A2A2F)
)

/** Amber used for "not backed up" warnings. */
val WarningAmber = Color(0xFFFFB300)

@Composable
fun NookTheme(accent: AccentColor = AccentColor.WHITE, content: @Composable () -> Unit) {
    val chosen = accent.colors()
    val colors = BlackColors.copy(
        primary = Color(chosen.primary),
        onPrimary = Color(chosen.onPrimary),
        primaryContainer = Color(chosen.container),
        onPrimaryContainer = Color(chosen.onContainer)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

/** Light system bar icons over transparent bars, whatever the phone's own theme is. */
fun ComponentActivity.enableDarkEdgeToEdge() {
    val style = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
