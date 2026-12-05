package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppFont

// The bundled fonts are under the SIL Open Font License; the texts are in assets/licenses.

/** One variable file serves every weight the type scale asks for. */
@OptIn(ExperimentalTextApi::class)
private fun variable(file: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(file, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
)

private val Nunito = variable(R.font.nunito)
private val Figtree = variable(R.font.figtree)
private val DmSans = variable(R.font.dm_sans)
private val Manrope = variable(R.font.manrope)
private val PlusJakarta = variable(R.font.plus_jakarta_sans)

val AppFont.family: FontFamily
    get() = when (this) {
        AppFont.SYSTEM -> FontFamily.Default
        AppFont.NUNITO -> Nunito
        AppFont.FIGTREE -> Figtree
        AppFont.DM_SANS -> DmSans
        AppFont.MANROPE -> Manrope
        AppFont.PLUS_JAKARTA -> PlusJakarta
    }

/** So a nested theme keeps the chosen font. */
val LocalAppFont = staticCompositionLocalOf { AppFont.SYSTEM }

/** The type scale in [font]. */
fun typographyOf(font: AppFont): Typography {
    val base = Typography()
    if (font == AppFont.SYSTEM) return base
    fun TextStyle.set() = copy(fontFamily = font.family)
    return Typography(
        displayLarge = base.displayLarge.set(),
        displayMedium = base.displayMedium.set(),
        displaySmall = base.displaySmall.set(),
        headlineLarge = base.headlineLarge.set(),
        headlineMedium = base.headlineMedium.set(),
        headlineSmall = base.headlineSmall.set(),
        titleLarge = base.titleLarge.set(),
        titleMedium = base.titleMedium.set(),
        titleSmall = base.titleSmall.set(),
        bodyLarge = base.bodyLarge.set(),
        bodyMedium = base.bodyMedium.set(),
        bodySmall = base.bodySmall.set(),
        labelLarge = base.labelLarge.set(),
        labelMedium = base.labelMedium.set(),
        labelSmall = base.labelSmall.set()
    )
}
