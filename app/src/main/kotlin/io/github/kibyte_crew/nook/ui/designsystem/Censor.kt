package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.size.Precision

/** Censor mode: thumbnails everywhere are unrecognisable. Opening an item still shows it. */
val LocalCensored = compositionLocalOf { false }

/** The shorter side, in pixels, a censored thumbnail is decoded at. Detail is gone, not merely hidden. */
private const val CENSOR_PIXELS = 10

/** Decodes a tiny copy when [censored], which works on every Android version. */
fun ImageRequest.Builder.censor(censored: Boolean): ImageRequest.Builder =
    if (censored) size(CENSOR_PIXELS).precision(Precision.EXACT) else this

/** Smooths the tiny copy's blocks. Has no effect before Android 12, where the copy alone does the job. */
fun Modifier.censor(censored: Boolean): Modifier = if (censored) blur(10.dp) else this
