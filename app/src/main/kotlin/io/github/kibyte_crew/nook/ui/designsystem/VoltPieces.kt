package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.model.ItemId
import java.io.File

/** Quick to start, with a slight overshoot. */
val VoltEasing: Easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.15f)

/** Rises into place the first time it is shown; [order] staggers neighbours by 40ms each. */
fun Modifier.rise(order: Int = 0): Modifier = composed {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(MOTION_MS, delayMillis = order.coerceAtMost(MAX_STAGGER) * STAGGER_MS, easing = VoltEasing)
        )
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * RISE_PX
    }
}

private const val STAGGER_MS = 40
private const val MAX_STAGGER = 6
private const val RISE_PX = 24f

/** A pill button: accent filled, or the destructive colour. */
@Composable
fun VoltButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    big: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val fill = if (destructive) Volt.Destructive else MaterialTheme.colorScheme.primary
    Row(
        modifier
            .pressDown(interaction)
            .height(if (big) 72.dp else 48.dp)
            .clip(CircleShape)
            .background(if (enabled) fill else Volt.Surface)
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val content = if (enabled) Color.Black else Volt.TextDim
        if (icon !=
            null
        ) {
            Icon(icon, contentDescription = null, Modifier.size(if (big) 26.dp else 18.dp), tint = content)
        }
        if (big) VoltHeading(text, size = 28.sp, color = content) else VoltLabel(text, color = content, size = 12.sp)
    }
}

/** A row of pill choices; an accent fill slides to the chosen one. */
@Composable
fun <T> VoltSegments(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    // Where each pill sits, so the fill knows where to go.
    val places = remember { mutableStateMapOf<Int, Rect>() }
    // Null for a choice this row doesn't show. Starts where it is, so nothing slides in on arrival.
    val fill = places[options.indexOf(selected)]?.let { animateRectAsState(it, tween(MOTION_MS), label = "segment") }
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .clip(CircleShape)
            .background(Volt.Surface)
            .padding(4.dp)
            .drawBehind {
                fill?.value?.let { drawRoundRect(accent, it.topLeft, it.size, CornerRadius(it.height / 2)) }
            }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, option ->
            val chosen = option == selected
            val content by animateColorAsState(if (chosen) Color.Black else Volt.Text, tween(MOTION_MS), label = "text")
            Box(
                Modifier
                    .onPlaced { places[index] = it.boundsInParent() }
                    .clip(CircleShape)
                    .selectable(chosen, role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                Alignment.Center
            ) {
                VoltLabel(label(option), color = content, size = 11.sp)
            }
        }
    }
}

/** A large number with two lines of small text beside it: a day, a count, a countdown. */
@Composable
fun BigNumberHeader(
    number: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VoltHeading(number, size = 52.sp, color = color)
        Column {
            VoltLabel(title, color = Volt.Text)
            VoltLabel(detail)
        }
    }
}

private const val THUMB_PIXELS = 256

/**
 * A user's photo as a small tile. The one place new Volt screens draw a thumbnail, so censor mode
 * always applies.
 */
@Composable
fun VaultThumbnail(id: ItemId, file: File, modifier: Modifier = Modifier, label: String? = null) {
    val context = LocalContext.current
    val censored = LocalCensored.current
    val key = if (censored) censoredCacheKey(id) else thumbnailCacheKey(id)
    val placeholderKey = censorPlaceholderKey(id, censored)
    val request = remember(file, censored) {
        ImageRequest.Builder(context)
            .data(file)
            .size(THUMB_PIXELS)
            .censor(censored)
            .crossfade(MOTION_MS)
            .memoryCacheKey(key)
            .placeholderMemoryCacheKey(placeholderKey)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = label,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Volt.Surface).censor(censored)
    )
}

/** The six accent colours; tap one to apply it. */
@Composable
fun AccentSwatches(selected: AccentColor, onSelect: (AccentColor) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        AccentColor.entries.forEach { accent ->
            val name = stringResource(accent.nameRes())
            val chosen = accent == selected
            Box(
                Modifier
                    // The circle stays 32dp; the tap area is the usual 48dp.
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .then(if (chosen) Modifier.border(BorderStroke(2.dp, Volt.Text), CircleShape) else Modifier)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(accent.color)
                    .selectable(chosen, role = Role.RadioButton) { onSelect(accent) }
                    .semantics { contentDescription = name },
                Alignment.Center
            ) {
                if (chosen) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        Modifier.size(14.dp),
                        tint = Color.Black
                    )
                }
            }
        }
    }
}

private fun AccentColor.nameRes() = when (this) {
    AccentColor.LIME -> R.string.accent_lime
    AccentColor.CYAN -> R.string.accent_cyan
    AccentColor.ORANGE -> R.string.accent_orange
    AccentColor.PINK -> R.string.accent_pink
    AccentColor.VIOLET -> R.string.accent_violet
    AccentColor.WHITE -> R.string.accent_white
}
