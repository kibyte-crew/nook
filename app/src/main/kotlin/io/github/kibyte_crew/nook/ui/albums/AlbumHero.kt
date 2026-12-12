package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.censor
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import java.io.File

/**
 * One album as a wide cover playing through its latest photos, the name over it. A chosen cover is
 * the only preview, so it stays still. An album with nothing in it is an outline.
 */
@Composable
fun AlbumHero(
    name: String,
    count: Int,
    pinned: Boolean,
    previews: List<ItemId>,
    order: Int,
    coverFile: suspend (ItemId) -> File,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val items = if (count == 0) {
        stringResource(R.string.album_no_items)
    } else {
        pluralStringResource(R.plurals.item_count, count, count)
    }
    val description = listOfNotNull(name, items, stringResource(R.string.album_pinned).takeIf { pinned })
        .joinToString()
    val shape = RoundedCornerShape(CORNER)
    BoxWithConstraints(
        modifier
            .pressDown(interaction)
            .clip(shape)
            .background(Volt.Surface)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        val least = maxWidth / COVER_ASPECT
        if (previews.isEmpty()) {
            Box(
                Modifier.matchParentSize().drawBehind {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
                    drawRoundRect(
                        Volt.Outline,
                        cornerRadius = CornerRadius(CORNER.toPx()),
                        style = Stroke(3.dp.toPx(), pathEffect = dash)
                    )
                }
            )
        } else {
            Slideshow(previews, order, coverFile, Modifier.matchParentSize())
            Box(
                Modifier.matchParentSize()
                    .background(Brush.verticalGradient(SHADE_FROM to Color.Transparent, 1f to SHADE))
            )
        }
        // The text sets the height when a large font needs more than the cover's shape.
        Column(
            Modifier.fillMaxWidth().heightIn(min = least).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            VoltHeading(name, size = 34.sp, maxLines = 2)
            VoltLabel(items, color = MaterialTheme.colorScheme.primary)
        }
        if (pinned) {
            Icon(
                Icons.Outlined.PushPin,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(14.dp)
            )
        }
    }
}

/** Each photo fades in over the last and drifts closer. Stands still when "remove animations" is on. */
@Composable
private fun Slideshow(ids: List<ItemId>, order: Int, coverFile: suspend (ItemId) -> File, modifier: Modifier) {
    if (ids.size == 1) {
        Slide(ids.single(), coverFile, modifier)
        return
    }
    val time: State<Float> = rememberInfiniteTransition(label = "cover").animateFloat(
        initialValue = 0f,
        targetValue = ids.size.toFloat(),
        animationSpec = infiniteRepeatable(
            tween(ids.size * SLIDE_MS, easing = LinearEasing),
            initialStartOffset = StartOffset(order * STAGGER_MS, StartOffsetType.FastForward)
        ),
        label = "time"
    )
    val index by remember(ids) { derivedStateOf { time.value.toInt() % ids.size } }
    Box(modifier) {
        // Keyed by photo, so the one that faded in is kept as it becomes the current one.
        listOf(index, (index + 1) % ids.size).forEachIndexed { layer, at ->
            key(ids[at]) {
                Slide(
                    ids[at],
                    coverFile,
                    Modifier.fillMaxSize().graphicsLayer {
                        val within = time.value - time.value.toInt()
                        // How long this photo has been showing, counted from when it began to fade in.
                        val shown = if (layer == 0) within + FADE else within - (1f - FADE)
                        alpha = if (layer == 0) 1f else (shown / FADE).coerceIn(0f, 1f)
                        val scale = 1f + ZOOM * shown.coerceAtLeast(0f) / (1f + FADE)
                        scaleX = scale
                        scaleY = scale
                    }
                )
            }
        }
    }
}

@Composable
private fun Slide(id: ItemId, coverFile: suspend (ItemId) -> File, modifier: Modifier) {
    val file by produceState<File?>(null, id) { value = coverFile(id) }
    val context = LocalContext.current
    val censored = LocalCensored.current
    val request = remember(file, censored) {
        file?.let { ImageRequest.Builder(context).data(it).censor(censored).build() }
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.censor(censored)
    )
}

private val CORNER = 22.dp
private val SHADE = Color(0xB3000000)
private const val SHADE_FROM = 0.35f
private const val COVER_ASPECT = 2.1f
private const val SLIDE_MS = 3_000
private const val STAGGER_MS = 1_000
private const val FADE = 0.27f
private const val ZOOM = 0.12f
