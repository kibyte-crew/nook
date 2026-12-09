package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Space the floating tab bar covers at the bottom of a tab screen. Scrolling content ends above it. */
val LocalTabBarInset = compositionLocalOf { 0.dp }

/** The bar's capsules: solid and raised. */
@Composable
internal fun Modifier.bar(): Modifier = lift().then(Modifier.raisedSurface())

data class Tab(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

data class TabBarAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** A capsule of icon tabs, with the accent Add button beside it when the screen has one. */
@Composable
fun FloatingTabBar(tabs: List<Tab>, modifier: Modifier = Modifier, action: TabBarAction? = null) {
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TabCapsule(tabs)
        ExtraButton(action)
    }
}

/** The tabs share one raised pill, which slides to the chosen one. */
@Composable
private fun TabCapsule(tabs: List<Tab>) {
    val slots = rememberSlots()
    Box(Modifier.bar().padding(4.dp)) {
        SlidingHighlight(slots, tabs.indexOfFirst { it.selected }) { place -> Box(place.selectedPill(1f)) }
        Row(Modifier.selectableGroup()) {
            tabs.forEachIndexed { index, tab ->
                Box(
                    Modifier
                        .then(slots.slot(index))
                        .clip(CircleShape)
                        .selectable(selected = tab.selected, role = Role.Tab, onClick = tab.onClick)
                        .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                        .padding(horizontal = 14.dp),
                    Alignment.Center
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = tab.label,
                        tint = if (tab.selected) MaterialTheme.colorScheme.primary else Volt.TextDim
                    )
                }
            }
        }
    }
}

/**
 * Grows in beside the fixed button. One value drives its width (gap included), size and opacity, so
 * the rest of the bar glides over and the circle is never clipped.
 */
@Composable
private fun ExtraButton(action: TabBarAction?) {
    val progress by animateFloatAsState(if (action != null) 1f else 0f, tween(MOTION_MS))
    // Keeps drawing while it animates away, after [action] has become null.
    val last = remember { mutableStateOf(action) }
    if (action != null) last.value = action
    val shown = last.value ?: return
    if (action == null && progress == 0f) return
    Box(
        Modifier
            .layout { measurable, constraints ->
                val button = measurable.measure(constraints)
                layout((button.width * progress).roundToInt(), button.height) {
                    button.placeWithLayer(0, 0) {
                        alpha = progress
                        // An offscreen layer would cut the shadow off at the button's edge.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        scaleX = MIN_SCALE + (1 - MIN_SCALE) * progress
                        scaleY = scaleX
                    }
                }
            }
            .padding(start = 12.dp)
    ) {
        AddButton(
            shown.icon,
            shown.label,
            Modifier.clickable(enabled = action != null, role = Role.Button, onClick = shown.onClick)
        )
    }
}

private const val MIN_SCALE = 0.6f

/** The accent round button. */
@Composable
private fun AddButton(icon: ImageVector, label: String, modifier: Modifier) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .then(modifier),
        Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.Black)
    }
}
