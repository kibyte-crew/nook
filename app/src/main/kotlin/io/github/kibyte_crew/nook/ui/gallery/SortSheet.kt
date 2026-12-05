package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.LocalAccentBrush
import io.github.kibyte_crew.nook.ui.designsystem.LocalFloatingControls
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.SlidingHighlight
import io.github.kibyte_crew.nook.ui.designsystem.floating
import io.github.kibyte_crew.nook.ui.designsystem.panel
import io.github.kibyte_crew.nook.ui.designsystem.rememberSlots

/** Under the title: what is shown, one tap each, and the order, with a sheet to change it. */
@Composable
fun ViewControls(
    view: GalleryView,
    onChange: (GalleryView) -> Unit,
    onPickSort: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        // As wide as the screen, so scrolling doesn't cut the floating pills' shadows off beside them.
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterSegments(view.filter) { onChange(view.copy(filter = it)) }
        val order = stringResource(view.sort.label())
        Box(
            Modifier
                .size(40.dp)
                .pill()
                .clickable(role = Role.Button, onClick = onPickSort)
                // The icon alone doesn't say which order is on.
                .semantics { stateDescription = order },
            Alignment.Center
        ) {
            Icon(Icons.Outlined.SwapVert, stringResource(R.string.sort_by), Modifier.size(20.dp))
        }
        trailing()
    }
}

@Composable
internal fun Modifier.pill() = if (LocalFloatingControls.current) {
    floating(CircleShape)
} else {
    panel(CircleShape, MaterialTheme.colorScheme.surfaceContainerHigh)
}

/** Censor mode, a tap away. */
@Composable
internal fun CensorButton(censored: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(40.dp)
            .pill()
            .then(if (censored) Modifier.clip(CircleShape).background(LocalAccentBrush.current) else Modifier)
            .toggleable(censored, role = Role.Switch, onValueChange = onToggle),
        Alignment.Center
    ) {
        Icon(
            if (censored) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            contentDescription = stringResource(R.string.settings_censor),
            modifier = Modifier.size(20.dp),
            tint = if (censored) colors.onPrimary else colors.onSurfaceVariant
        )
    }
}

/** What is shown, with one highlight sliding between the choices. */
@Composable
private fun FilterSegments(selected: GalleryFilter, onSelect: (GalleryFilter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val slots = rememberSlots()
    val fill = LocalAccentBrush.current
    Box(Modifier.pill().padding(3.dp)) {
        SlidingHighlight(slots, selected.ordinal) { place -> Box(place.clip(CircleShape).background(fill)) }
        Row(Modifier.selectableGroup()) {
            GalleryFilter.entries.forEach { filter ->
                val chosen = filter == selected
                val text by animateColorAsState(
                    if (chosen) colors.onPrimary else colors.onSurfaceVariant,
                    tween(MOTION_MS),
                    label = "segment"
                )
                Box(
                    Modifier
                        .then(slots.slot(filter.ordinal))
                        .clip(CircleShape)
                        .selectable(selected = chosen, role = Role.RadioButton) { onSelect(filter) }
                        .height(34.dp)
                        .padding(horizontal = 8.dp),
                    Alignment.Center
                ) {
                    if (filter.favorites) {
                        Icon(
                            Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(filter.label()),
                            modifier = Modifier.size(18.dp),
                            tint = text
                        )
                    } else {
                        Text(stringResource(filter.label()), style = MaterialTheme.typography.labelLarge, color = text)
                    }
                }
            }
        }
    }
}

/** Picking an order applies it and closes the sheet. */
@Composable
fun SortSheet(view: GalleryView, onChange: (GalleryView) -> Unit, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.sort_by)) { close ->
        Column(Modifier.selectableGroup()) {
            GallerySort.entries.forEach { sort ->
                val chosen = sort == view.sort
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .selectable(selected = chosen, role = Role.RadioButton) {
                            onChange(view.copy(sort = sort))
                            close(onDismiss)
                        }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(sort.label()), Modifier.weight(1f))
                    if (chosen) Icon(Icons.Rounded.Check, contentDescription = null)
                }
            }
        }
    }
}

internal fun GallerySort.label() = when (this) {
    GallerySort.TAKEN -> R.string.sort_taken
    GallerySort.ADDED -> R.string.sort_added
    GallerySort.SIZE -> R.string.sort_size
}

private fun GalleryFilter.label() = when (this) {
    GalleryFilter.ALL -> R.string.filter_all
    GalleryFilter.PHOTOS -> R.string.filter_photos
    GalleryFilter.VIDEOS -> R.string.filter_videos
    GalleryFilter.FAVOURITES -> R.string.filter_favourites
}
