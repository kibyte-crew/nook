package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PhotoFace
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.designsystem.riseIn

/** Boxes over the faces in a photo fitted to the screen. [aspect] is its width over its height. */
@Composable
internal fun FaceBoxes(faces: List<PhotoFace>, aspect: Float, onTap: (PhotoFace) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val density = LocalDensity.current
        faces.forEachIndexed { index, face ->
            val box = face.box ?: return@forEachIndexed
            val rect = onScreen(box, Size(aspect, 1f), viewport)
            val label = face.name.ifBlank { stringResource(R.string.faces_add_name) }
            with(density) {
                Box(
                    Modifier
                        .offset(rect.left.toDp(), rect.top.toDp())
                        .size(rect.width.toDp(), rect.height.toDp())
                        .closingIn(index)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { onTap(face) }
                        .semantics { contentDescription = label }
                )
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(rect.left.toDp(), rect.bottom.toDp() + 4.dp)
                        .riseIn(index + 1)
                        .clip(CircleShape)
                        .background(ViewerGlass)
                        .clickable { onTap(face) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * The face view's controls, in place of the strip and actions: what a tap does, then the way out,
 * the people tagged without a box and the way to tag another.
 */
@Composable
internal fun FaceControls(
    faces: List<PhotoFace>,
    searching: Boolean,
    onDone: () -> Unit,
    onRemove: (PhotoFace) -> Unit,
    onAdd: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VoltLabel(
            stringResource(if (searching) R.string.faces_looking else R.string.faces_tap),
            color = Color.White.copy(alpha = 0.7f),
            size = 12.sp,
            maxLines = 2
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            val done = stringResource(R.string.action_done)
            Chip(done, Icons.Rounded.Check, done, onDone, main = true)
            val add = stringResource(R.string.faces_add_person)
            Chip(add, Icons.Rounded.PersonAdd, add, onAdd)
            faces.filter { it.box == null }.forEach { face ->
                val name = face.name.ifBlank { stringResource(R.string.faces_unnamed) }
                Chip(name, Icons.Rounded.Close, stringResource(R.string.faces_remove, name), { onRemove(face) })
            }
        }
    }
}

/** A see-through pill like the viewer's buttons; the [main] one is filled with the accent. */
@Composable
private fun Chip(text: String, icon: ImageVector, description: String, onClick: () -> Unit, main: Boolean = false) {
    val interaction = remember { MutableInteractionSource() }
    val content = if (main) Color.Black else Color.White
    Row(
        Modifier
            .pressDown(interaction)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (main) MaterialTheme.colorScheme.primary else ViewerGlass)
            .then(if (main) Modifier else Modifier.border(1.dp, ViewerGlassEdge, CircleShape))
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, Modifier.size(18.dp), tint = content)
        VoltLabel(text, color = content, size = 12.sp, maxLines = 1)
    }
}

/** Comes down onto its face from a little wider. */
private fun Modifier.closingIn(order: Int): Modifier = composed {
    val away = remember { Animatable(1f) }
    LaunchedEffect(Unit) { away.animateTo(0f, tween(MOTION_MS, delayMillis = order * BOX_STAGGER_MS)) }
    graphicsLayer {
        scaleX = 1f + away.value * BOX_GROW
        scaleY = 1f + away.value * BOX_GROW
        alpha = 1f - away.value
    }
}

private const val BOX_STAGGER_MS = 70
private const val BOX_GROW = 0.4f
