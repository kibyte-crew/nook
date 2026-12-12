package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.size.Precision
import io.github.kibyte_crew.nook.data.model.ItemId

/** Censor mode: thumbnails everywhere are unrecognisable. Opening an item still shows it. */
val LocalCensored = compositionLocalOf { false }

/** The shorter side, in pixels, a censored thumbnail is decoded at. Detail is gone, not merely hidden. */
private const val CENSOR_PIXELS = 10

/** Decodes a tiny copy when [censored], which works on every Android version. */
fun ImageRequest.Builder.censor(censored: Boolean): ImageRequest.Builder =
    if (censored) size(CENSOR_PIXELS).precision(Precision.EXACT) else this

/** Smooths the tiny copy's blocks. Has no effect before Android 12, where the copy alone does the job. */
fun Modifier.censor(censored: Boolean): Modifier = composed {
    // Eases when switched; something first shown censored starts fully blurred.
    val radius by animateDpAsState(if (censored) CENSOR_BLUR else 0.dp, tween(MOTION_MS), label = "censor")
    if (radius > 0.dp) blur(radius) else this
}

private val CENSOR_BLUR = 10.dp

/**
 * The picture to stand in while this one is decoded. After a switch it is the other version, so one
 * eases into the other; something first shown censored never borrows the clear one.
 */
@Composable
fun censorPlaceholderKey(id: ItemId, censored: Boolean): String {
    val atFirst = remember(id) { censored }
    val showCensored = if (censored == atFirst) censored else !censored
    return if (showCensored) censoredCacheKey(id) else thumbnailCacheKey(id)
}
