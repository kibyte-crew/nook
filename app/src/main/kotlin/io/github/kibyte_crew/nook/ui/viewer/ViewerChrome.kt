package io.github.kibyte_crew.nook.ui.viewer

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.BarAction
import io.github.kibyte_crew.nook.ui.designsystem.MenuColors
import io.github.kibyte_crew.nook.ui.designsystem.MenuPanel
import io.github.kibyte_crew.nook.ui.designsystem.MenuRow
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown

// The viewer's controls: see-through, rounded, and out of the picture's way.

internal val ViewerGlass = Color.White.copy(alpha = 0.14f)
internal val ViewerGlassEdge = Color.White.copy(alpha = 0.16f)
private val Scrim = Color.Black.copy(alpha = 0.8f)
private const val FADE_IN = 0.35f

private val PLAIN_ICON = 22.dp

/** A round see-through button, or with [plain] just its icon. */
@Composable
internal fun ViewerButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    size: Int = 44,
    tint: Color = Color.White,
    fill: Color = ViewerGlass,
    plain: Boolean = false,
    iconScale: () -> Float = { 1f },
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressDown(interaction)
            .size(size.dp)
            .clip(CircleShape)
            // Plain: only the icon, nothing drawn behind it.
            .then(if (plain) Modifier else Modifier.background(fill).border(1.dp, ViewerGlassEdge, CircleShape))
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick),
        Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(if (plain) PLAIN_ICON else (size / 2).dp).graphicsLayer {
                scaleX = iconScale()
                scaleY = iconScale()
            }
        )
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
            VoltHeading(title, size = 26.sp, color = Color.White, maxLines = 1)
            VoltLabel(subtitle, color = Color.White.copy(alpha = 0.7f), size = 12.sp, maxLines = 1)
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
            MenuPanel(onDismiss = { open = false }, ViewerMenuColors) {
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

/** Darker than the buttons: it has text to keep readable over any picture. */
private val ViewerMenuColors =
    MenuColors(fill = Volt.Surface.copy(alpha = 0.96f), edge = Volt.Outline, content = Volt.Text)

private const val DISABLED_ALPHA = 0.38f
private val BAR_GAP = 14.dp

/** Video controls or the thumbnail [strip], above a flat row of [actions] if given. */
@Composable
internal fun ViewerBottomBar(
    actions: List<BarAction>?,
    strip: (@Composable () -> Unit)? = null,
    video: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            // Darker sooner, so the times and buttons read over a bright picture.
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    FADE_IN to Color.Black.copy(alpha = 0.55f),
                    1f to Scrim
                )
            )
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(top = if (actions == null) 12.dp else 16.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        video()
        // The same room above the strip as above the actions, so the three sit evenly.
        strip?.let { Box(Modifier.padding(top = BAR_GAP)) { it() } }
        if (actions == null) return@Column
        // Flat on the picture, so as little of it as possible is covered.
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = BAR_GAP)) {
            actions.forEach { action ->
                val tint = if (action.destructive) Volt.Destructive else Color.White
                val iconTint = if (action.highlighted) MaterialTheme.colorScheme.primary else tint
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        action.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp).graphicsLayer {
                            scaleX = action.iconScale()
                            scaleY = action.iconScale()
                        }
                    )
                    VoltLabel(action.label, color = tint.copy(alpha = 0.85f), size = 11.sp, maxLines = 1)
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
internal fun RotateButton(size: Int = 44) {
    val rotate = rememberRotate()
    ViewerButton(
        Icons.Rounded.ScreenRotation,
        stringResource(R.string.viewer_rotate),
        size = size,
        plain = true,
        onClick = rotate
    )
}

/** Goes on the viewer itself, not the button, which leaves the screen when the controls hide. */
@Composable
internal fun RestoreOrientationOnLeave() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}
