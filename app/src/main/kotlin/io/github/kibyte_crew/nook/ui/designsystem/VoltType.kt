package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R

// The bundled fonts are under the SIL Open Font License; the texts are in assets/licenses.

private val Barlow = FontFamily(Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold))

@OptIn(ExperimentalTextApi::class)
private val Mono = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map { weight ->
        Font(
            R.font.jetbrains_mono,
            weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

private val Heading = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp)
private val Label = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)

/** Material's type scale in Volt: tall condensed headings, mono labels, system body. */
fun voltTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = Heading.copy(fontSize = 64.sp, lineHeight = 64.sp),
        displayMedium = Heading.copy(fontSize = 52.sp, lineHeight = 52.sp),
        displaySmall = Heading.copy(fontSize = 40.sp, lineHeight = 40.sp),
        headlineLarge = Heading.copy(fontSize = 36.sp, lineHeight = 36.sp),
        headlineMedium = Heading.copy(fontSize = 30.sp, lineHeight = 30.sp),
        headlineSmall = Heading.copy(fontSize = 26.sp, lineHeight = 26.sp),
        titleLarge = Heading.copy(fontSize = 24.sp, lineHeight = 26.sp),
        labelLarge = Label.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp),
        labelMedium = Label.copy(fontSize = 11.sp, lineHeight = 16.sp),
        labelSmall = Label.copy(fontSize = 11.sp, lineHeight = 16.sp)
    )
}

/**
 * A heading in Barlow Condensed, drawn in capitals. Screen readers get the text as written, so words
 * are not spelled letter by letter.
 */
@Composable
fun VoltHeading(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 36.sp,
    color: Color = Volt.Text,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(
        text.uppercase(),
        modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
        color = color,
        style = Heading.copy(fontSize = size, lineHeight = size),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/** A small mono label, in capitals, never below 11sp. */
@Composable
fun VoltLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Volt.TextDim,
    size: TextUnit = 11.sp,
    maxLines: Int = 1,
    align: TextAlign? = null,
    bold: Boolean = false
) {
    Text(
        text.uppercase(),
        modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
        color = color,
        style = Label.copy(
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontSize = maxOf(size.value, MIN_LABEL_SP).sp,
            lineHeight = (
                maxOf(size.value, MIN_LABEL_SP) +
                    5
                ).sp
        ),
        maxLines = maxLines,
        textAlign = align,
        overflow = TextOverflow.Ellipsis
    )
}

private const val MIN_LABEL_SP = 11f
