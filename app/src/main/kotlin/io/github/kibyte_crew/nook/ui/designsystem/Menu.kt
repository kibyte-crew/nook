package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/** What a [MenuPanel] is drawn with. */
data class MenuColors(val fill: Color, val edge: Color, val content: Color)

/** Volt's menu colours: a near-black panel with a hairline edge. */
@Composable
fun themedMenuColors() = MenuColors(fill = Volt.Surface, edge = Volt.Outline, content = Volt.Text)

/**
 * A small panel hanging under the button that opened it, as wide as its longest row. Put it in a
 * box with that button. [upward] sits it above instead, for a button at the foot of the screen.
 */
@Composable
fun MenuPanel(
    onDismiss: () -> Unit,
    colors: MenuColors,
    upward: Boolean = false,
    rows: @Composable ColumnScope.() -> Unit
) {
    val drop = with(LocalDensity.current) { if (upward) -MENU_RISE.roundToPx() else MENU_DROP.roundToPx() }
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        alignment = if (upward) Alignment.BottomEnd else Alignment.TopEnd,
        offset = IntOffset(0, drop),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val corner = TransformOrigin(1f, if (upward) 1f else 0f)
        AnimatedVisibility(
            shown,
            enter = fadeIn(tween(MENU_MS)) + scaleIn(tween(MENU_MS), initialScale = 0.85f, transformOrigin = corner)
        ) {
            val shape = RoundedCornerShape(18.dp)
            CompositionLocalProvider(LocalContentColor provides colors.content) {
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .clip(shape)
                        .background(colors.fill)
                        .border(1.dp, colors.edge, shape)
                        .padding(6.dp),
                    content = rows
                )
            }
        }
    }
}

/** A row of a [MenuPanel]. [checked] makes it a switch. */
@Composable
fun MenuRow(
    icon: ImageVector,
    label: String,
    checked: Boolean? = null,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val color = if (destructive) Volt.Destructive else LocalContentColor.current
    // The accent marks what is on, and the icons, so the panel reads as part of the theme.
    val accent = if (destructive) Volt.Destructive else MaterialTheme.colorScheme.primary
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
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        VoltLabel(label, Modifier.weight(1f), color = color, size = 12.sp)
        if (checked == true) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

/** The button's height and a small gap. */
private val MENU_DROP = 52.dp

/** The height of an action in a bottom bar and a small gap. */
private val MENU_RISE = 72.dp
private const val MENU_MS = 120
