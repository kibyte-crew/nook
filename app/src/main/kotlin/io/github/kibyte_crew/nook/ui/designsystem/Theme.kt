package io.github.kibyte_crew.nook.ui.designsystem

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AppFont
import io.github.kibyte_crew.nook.data.datastore.AppTheme
import io.github.kibyte_crew.nook.data.datastore.NookSettings

// Dynamic color is off on purpose: the looks below are the whole set.

private data class Accent(
    val primary: Long,
    val onPrimary: Long,
    val container: Long,
    val onContainer: Long,
    /** The colours of a gradient accent; empty for a plain one. */
    val gradient: List<Long> = emptyList()
)

private fun AccentColor.colors(theme: AppTheme): Accent = if (theme == AppTheme.LIGHT) {
    // Deeper shades, to read on white.
    when (this) {
        AccentColor.BLUE -> Accent(0xFF0B63CE, 0xFFFFFFFF, 0xFFD6E7FF, 0xFF001C3A)
        AccentColor.ORANGE -> Accent(0xFFB84E06, 0xFFFFFFFF, 0xFFFFDCC4, 0xFF331200)
        AccentColor.GREEN -> Accent(0xFF147538, 0xFFFFFFFF, 0xFFC8F5D8, 0xFF00210F)
        AccentColor.PURPLE -> Accent(0xFF6A45C9, 0xFFFFFFFF, 0xFFE9DDFF, 0xFF1D0A4A)
        AccentColor.PINK -> Accent(0xFFB82263, 0xFFFFFFFF, 0xFFFFD9E6, 0xFF3A001C)
        else -> Accent(0xFF1F1F23, 0xFFFFFFFF, 0xFFE2E2E8, 0xFF111113)
    }
} else {
    when (this) {
        AccentColor.WHITE, AccentColor.GRAPHITE -> Accent(0xFFF5F5F7, 0xFF111113, 0xFF3A3A3F, 0xFFFFFFFF)
        AccentColor.BLUE -> Accent(0xFF4C9BFF, 0xFF00172F, 0xFF123A66, 0xFFD6E7FF)
        AccentColor.ORANGE -> Accent(0xFFFF8A3D, 0xFF2B1200, 0xFF5C2B06, 0xFFFFDCC4)
        AccentColor.GREEN -> Accent(0xFF5BD68A, 0xFF00210F, 0xFF0F4D2A, 0xFFC8F5D8)
        AccentColor.PURPLE -> Accent(0xFFB69CFF, 0xFF1D0A4A, 0xFF3D2A78, 0xFFE9DDFF)
        AccentColor.PINK -> Accent(0xFFFF7BAC, 0xFF3A001C, 0xFF6B1F42, 0xFFFFD9E6)
        // All light enough for dark text on any part of the gradient.
        AccentColor.NEBULA ->
            Accent(0xFFB7A2FF, 0xFF120A2E, 0xFF3A2A74, 0xFFE9DDFF, listOf(0xFFA78BFA, 0xFF818CF8, 0xFFF472B6))
        AccentColor.OCEAN ->
            Accent(0xFF78D5FF, 0xFF04202E, 0xFF14466B, 0xFFD3F0FF, listOf(0xFF67E8F9, 0xFF60A5FA, 0xFF818CF8))
        AccentColor.SUNSET ->
            Accent(0xFFFF9EBB, 0xFF2E0A18, 0xFF6B2742, 0xFFFFDCE6, listOf(0xFFFDBA74, 0xFFF472B6, 0xFFC084FC))
        AccentColor.MINT ->
            Accent(0xFF6FE8C4, 0xFF032418, 0xFF12503F, 0xFFD0FBEC, listOf(0xFF6EE7B7, 0xFF67E8F9, 0xFF60A5FA))
        AccentColor.EMBER ->
            Accent(0xFFFFB26B, 0xFF2D1002, 0xFF6A2E0C, 0xFFFFE0C7, listOf(0xFFFDE047, 0xFFFB923C, 0xFFF87171))
        AccentColor.LIME ->
            Accent(0xFFA8EC6A, 0xFF122404, 0xFF2F5212, 0xFFE0FAC8, listOf(0xFFBEF264, 0xFF4ADE80, 0xFF2DD4BF))
    }
}

private fun Accent.stops() = gradient.ifEmpty { listOf(primary) }.map(::Color)

private fun Accent.brush(): Brush =
    if (gradient.isEmpty()) SolidColor(Color(primary)) else Brush.linearGradient(stops())

/** How a swatch for [this] accent is filled in Settings. */
fun AccentColor.swatch(theme: AppTheme): Brush = when {
    // Dark and light glass are picked by what the glass looks like, not by their highlight colour.
    theme == AppTheme.GLASS && this == AccentColor.WHITE ->
        Brush.linearGradient(listOf(Color(0xFF5A6078), Color(0xFF12141D)))
    theme == AppTheme.GLASS && this == AccentColor.GRAPHITE -> SolidColor(Color(0xFFD5DAE8))
    else -> colors(theme).brush()
}

/** The colour that reads on top of that swatch. */
fun AccentColor.onSwatch(theme: AppTheme): Color = when {
    theme == AppTheme.GLASS && this == AccentColor.WHITE -> Color.White
    theme == AppTheme.GLASS && this == AccentColor.GRAPHITE -> Color.Black
    else -> Color(colors(theme).onPrimary)
}

private val BlackColors = darkColorScheme(
    secondary = Color(0xFFB8BAC0),
    onSecondary = Color(0xFF1C1C1E),
    secondaryContainer = Color(0xFF2C2C30),
    onSecondaryContainer = Color(0xFFF2F2F4),
    tertiary = Color(0xFFD4B4F8),
    error = Color(0xFFFF6F66),
    errorContainer = Color(0xFF601410),
    // True black, so OLED pixels stay off behind the photos.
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

private val PaperColors = lightColorScheme(
    secondary = Color(0xFF55565D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E6EB),
    onSecondaryContainer = Color(0xFF17171A),
    tertiary = Color(0xFF6A45C9),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFEDEDF1),
    onBackground = Color(0xFF17171A),
    onSurface = Color(0xFF17171A),
    onSurfaceVariant = Color(0xFF5C5D64),
    outline = Color(0xFF85868E),
    outlineVariant = Color(0xFFD5D5DB),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7F9),
    surfaceContainer = Color(0xFFF2F2F5),
    surfaceContainerHigh = Color(0xFFEBEBEF),
    surfaceContainerHighest = Color(0xFFE2E2E8)
)

private val NightColors = BlackColors.copy(
    // Screens are see-through to the glow painted behind them; sheets and cards are not.
    background = Color.Transparent,
    surface = Color(0xFF0B0818),
    surfaceVariant = Color(0xFF1D1736),
    onSurfaceVariant = Color(0xFFABA6C4),
    outline = Color(0xFF746E94),
    outlineVariant = Color(0xFF332C55),
    surfaceContainerLowest = Color(0xFF0B0818),
    surfaceContainerLow = Color(0xFF130F26),
    surfaceContainer = Color(0xFF18132F),
    surfaceContainerHigh = Color(0xFF211A3F),
    surfaceContainerHighest = Color(0xFF2C2452)
)

/** Sheets and menus are separate windows with nothing to frost, so these stay solid. */
private val GlassColors = BlackColors.copy(
    background = Color.Transparent,
    surface = Color(0xFF0A0E1E),
    surfaceVariant = Color(0xFF1B2138),
    onSurfaceVariant = Color(0xFFB4B9D0),
    outline = Color(0xFF7A81A0),
    outlineVariant = Color(0x33FFFFFF),
    surfaceContainerLowest = Color(0xFF0A0E1E),
    surfaceContainerLow = Color(0xFF151A2F),
    surfaceContainer = Color(0xFF1A2038),
    surfaceContainerHigh = Color(0xFF222944),
    surfaceContainerHighest = Color(0xFF2C3453)
)

/** White glass over a pale backdrop. */
private val LightGlassColors = PaperColors.copy(
    background = Color.Transparent,
    surface = Color(0xFFEEF1F8),
    onSurfaceVariant = Color(0xFF4A4F63),
    outlineVariant = Color(0x33000000)
)

/** A soft light behind screens, placed in multiples of the screen's width. */
internal data class Orb(val color: Color, val x: Float, val y: Float, val radius: Float, val alpha: Float)

/** Four lights in the colours of the chosen glass. */
private fun glassOrbs(accent: AccentColor): List<Orb> {
    val colors = when (accent) {
        AccentColor.GRAPHITE -> listOf(0xFF9DB8FF, 0xFFD9B8FF, 0xFFA8E6E0, 0xFFFFC4D8)
        AccentColor.BLUE -> listOf(0xFF2F6BFF, 0xFF1E9BFF, 0xFF4C4DFF, 0xFF17B8C8)
        AccentColor.ORANGE -> listOf(0xFFFF7A1A, 0xFFFFB02E, 0xFFE8463A, 0xFFFF8A5C)
        AccentColor.NEBULA -> listOf(0xFF7C5CFF, 0xFFA855F7, 0xFF5B6CFF, 0xFFF472B6)
        AccentColor.SUNSET -> listOf(0xFFFF9A3D, 0xFFF4478F, 0xFF9B4DFF, 0xFFFF6B5C)
        else -> listOf(0xFF4A4F63, 0xFF3A3F55, 0xFF2E4450, 0xFF4A3A50)
    }
    return GlassOrbs.mapIndexed { index, orb -> orb.copy(color = Color(colors[index])) }
}

internal val GlassOrbs = listOf(
    Orb(Color(0xFF2F6BFF), 0.05f, 0.15f, 0.95f, 0.55f),
    Orb(Color(0xFF9B4DFF), 1.0f, 0.65f, 0.85f, 0.45f),
    Orb(Color(0xFF17B8C8), 0.0f, 1.35f, 0.85f, 0.35f),
    Orb(Color(0xFFFF5C9D), 0.9f, 1.95f, 0.9f, 0.40f)
)

private fun auroraOrbs(colors: List<Long>) = if (colors.isEmpty()) {
    emptyList()
} else {
    listOf(
        Orb(Color(colors.first()), 0.1f, 0f, 1f, 0.34f),
        Orb(Color(colors.last()), 1f, 0.35f, 0.85f, 0.22f)
    )
}

/** What the user picked in Settings. */
data class Look(val theme: AppTheme, val accent: AccentColor, val glassTint: Float, val font: AppFont)

val NookSettings.look get() = Look(theme, accent, glassTint, font)

/** Amber used for "not backed up" warnings. */
val WarningAmber = Color(0xFFFFB300)

/** Marks something finished. */
val SuccessGreen = Color(0xFF34C759)

val LocalAppTheme = staticCompositionLocalOf { AppTheme.DARK }

/** Dark text on pale surfaces: the Light theme, or light glass. */
val LocalLightLook = staticCompositionLocalOf { false }

/** The accent as a fill: a gradient under Aurora, otherwise the plain primary colour. */
val LocalAccentBrush = staticCompositionLocalOf<Brush> { SolidColor(Color.White) }

/** The glow behind screens; empty where the background is plain. */
private val LocalGlow = staticCompositionLocalOf { emptyList<Orb>() }

@Composable
fun NookTheme(
    theme: AppTheme = AppTheme.DARK,
    accent: AccentColor = theme.accents.first(),
    glassTint: Float = NookSettings.DEFAULT_GLASS_TINT,
    /** False while the saved choice is still loading. */
    ready: Boolean = false,
    font: AppFont = LocalAppFont.current,
    content: @Composable () -> Unit
) {
    val light = theme == AppTheme.LIGHT || (theme == AppTheme.GLASS && accent == AccentColor.GRAPHITE)
    // Light glass uses the deeper shades made for reading on white.
    val chosen = accent.colors(if (light) AppTheme.LIGHT else theme)
    val base = when (theme) {
        AppTheme.DARK -> BlackColors
        AppTheme.LIGHT -> PaperColors
        AppTheme.AURORA -> NightColors
        AppTheme.GLASS -> if (light) LightGlassColors else GlassColors
    }
    val colors = base.copy(
        primary = Color(chosen.primary),
        onPrimary = Color(chosen.onPrimary),
        primaryContainer = Color(chosen.container),
        onPrimaryContainer = Color(chosen.onContainer)
    )
    SystemBarIcons(dark = light)
    val fading = rememberFading(ready)
    val glow = if (theme == AppTheme.GLASS) glassOrbs(accent) else auroraOrbs(chosen.gradient)
    CompositionLocalProvider(
        LocalAppTheme provides theme,
        LocalLightLook provides light,
        LocalAccentBrush provides fadedBrush(chosen.stops(), fading),
        LocalGlow provides glow.faded(fading),
        LocalGlassTint provides glassTint,
        LocalAppFont provides font
    ) {
        val typography = remember(font) { typographyOf(font) }
        MaterialTheme(colorScheme = colors.faded(fading), typography = typography, content = content)
    }
}

/** Dark status and navigation bar icons for a light screen; put back when it goes. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, view, dark) {
        val controller = WindowCompat.getInsetsController(window, view)
        val before = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = dark
        controller.isAppearanceLightNavigationBars = dark
        onDispose {
            controller.isAppearanceLightStatusBars = before
            controller.isAppearanceLightNavigationBars = before
        }
    }
}

/** Photos are shown on black: under the light theme, [content] turns dark. */
@Composable
fun OnPhotos(content: @Composable () -> Unit) {
    if (LocalLightLook.current) NookTheme(AppTheme.DARK, content = content) else content()
}

/**
 * The screen's background: plain, or with a soft glow under Aurora and Glass. The glow is placed
 * by position in the window, so a header and the page under it join without a seam.
 */
fun Modifier.backdrop(): Modifier = composed {
    val surface = MaterialTheme.colorScheme.surface
    val glow = LocalGlow.current
    if (glow.none { it.alpha > 0f }) return@composed background(surface)
    var top by remember { mutableFloatStateOf(0f) }
    onGloballyPositioned { top = it.positionInWindow().y }
        .background(surface)
        .drawBehind {
            val width = size.width
            glow.forEach { orb ->
                drawRect(
                    Brush.radialGradient(
                        listOf(orb.color.copy(alpha = orb.alpha), Color.Transparent),
                        center = Offset(width * orb.x, width * orb.y - top),
                        radius = width * orb.radius
                    )
                )
            }
        }
}

/** Transparent bars; [NookTheme] sets the icon colour to suit the theme. */
fun ComponentActivity.enableDarkEdgeToEdge() {
    val style = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
