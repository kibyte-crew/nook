package io.github.kibyte_crew.nook.ui.viewer

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.media3.common.Player
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.pressDown

// The viewer's controls: see-through, rounded, and out of the picture's way.

internal val ViewerGlass = Color.White.copy(alpha = 0.14f)
internal val ViewerGlassEdge = Color.White.copy(alpha = 0.16f)
private val Scrim = Color.Black.copy(alpha = 0.72f)

/** A round see-through button. */
@Composable
internal fun ViewerButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    size: Int = 44,
    tint: Color = Color.White,
    fill: Color = ViewerGlass,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressDown(interaction)
            .size(size.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, ViewerGlassEdge, CircleShape)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick),
        Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}

/** Back and the date on the left, [actions] on the right, over a soft shade. */
@Composable
internal fun ViewerTopBar(
    title: String,
    subtitle: String,
    back: @Composable () -> Unit,
    actions: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Scrim, Color.Transparent)))
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        back()
        // Takes what the buttons leave, so the two never overlap.
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
    }
}

/**
 * What is used less often than the buttons on screen: [actions], then screen rotation for a
 * [photo] (videos have it among their controls) and looping for [player], the video on screen.
 */
@Composable
internal fun ViewerMenu(actions: List<BarAction>, photo: Boolean, player: Player?) {
    if (actions.isEmpty() && !photo && player == null) return
    var open by remember { mutableStateOf(false) }
    val rotate = rememberRotate()
    var looping by remember(player) { mutableStateOf(player?.repeatMode == Player.REPEAT_MODE_ONE) }

    Box {
        ViewerButton(Icons.Rounded.MoreVert, stringResource(R.string.viewer_more)) { open = true }
        if (open) {
            MenuPanel(onDismiss = { open = false }) {
                fun then(action: () -> Unit): () -> Unit = {
                    open = false
                    action()
                }
                actions.forEach { MenuRow(it.icon, it.label, onClick = then(it.onClick)) }
                if (photo) {
                    MenuRow(
                        Icons.Rounded.ScreenRotation,
                        stringResource(R.string.viewer_rotate),
                        onClick = then(rotate)
                    )
                }
                if (player != null) {
                    MenuRow(
                        Icons.Rounded.Repeat,
                        stringResource(R.string.viewer_loop),
                        checked = looping,
                        onClick = then {
                            looping = !looping
                            player.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            // One that has already finished starts over.
                            if (looping && player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                        }
                    )
                }
            }
        }
    }
}

/** A small panel hanging under the button that opened it, as wide as its longest row. */
@Composable
private fun MenuPanel(onDismiss: () -> Unit, rows: @Composable ColumnScope.() -> Unit) {
    val below = with(LocalDensity.current) { MENU_DROP.roundToPx() }
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, below),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val corner = TransformOrigin(1f, 0f)
        AnimatedVisibility(
            shown,
            enter = fadeIn(tween(MENU_MS)) + scaleIn(tween(MENU_MS), initialScale = 0.85f, transformOrigin = corner)
        ) {
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier
                    .width(IntrinsicSize.Max)
                    .clip(shape)
                    .background(MenuFill)
                    .border(1.dp, ViewerGlassEdge, shape)
                    .padding(6.dp),
                content = rows
            )
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, checked: Boolean? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (checked == null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier.toggleable(checked, role = Role.Switch) { onClick() }
                }
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.bodyMedium)
        if (checked == true) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** The button's height and a small gap. */
private val MENU_DROP = 52.dp
private const val MENU_MS = 120

/** Darker than the buttons: it has text to keep readable over any picture. */
private val MenuFill = Color(0xE61E1E21)

/** Video controls, when there is a video, above a floating capsule of [actions] if given. */
@Composable
internal fun ViewerBottomBar(actions: List<BarAction>?, video: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Scrim)))
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(top = if (actions == null) 16.dp else 32.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        video()
        if (actions == null) return@Column
        val capsule = RoundedCornerShape(32.dp)
        Row(
            Modifier.clip(capsule).background(ViewerGlass).border(1.dp, ViewerGlassEdge, capsule).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            actions.forEach { action ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(26.dp))
                        .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .widthIn(min = 88.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text(
                        action.label,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Turns the screen between upright and sideways, whatever the phone's rotation lock says. */
@Composable
internal fun rememberRotate(): () -> Unit {
    val activity = LocalActivity.current
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    return {
        activity?.requestedOrientation = if (sideways) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

@Composable
internal fun RotateButton() {
    val rotate = rememberRotate()
    ViewerButton(Icons.Rounded.ScreenRotation, stringResource(R.string.viewer_rotate), onClick = rotate)
}

/** Goes on the viewer itself, not the button, which leaves the screen when the controls hide. */
@Composable
internal fun RestoreOrientationOnLeave() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}
