package io.github.kibyte_crew.nook.ui.gallery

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet

/** Under the title: what is shown, one tap each, and the order, with a sheet to change it. */
@Composable
fun ViewControls(
    view: GalleryView,
    onChange: (GalleryView) -> Unit,
    onPickSort: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.pill().padding(3.dp).selectableGroup()) {
            GalleryFilter.entries.forEach { filter ->
                val chosen = filter == view.filter
                Segment(
                    stringResource(filter.label()),
                    chosen,
                    Modifier.selectable(selected = chosen, role = Role.RadioButton) {
                        onChange(view.copy(filter = filter))
                    }
                )
            }
        }
        Row(
            Modifier
                .pill()
                .clickable(onClickLabel = stringResource(R.string.sort_by), onClick = onPickSort)
                .height(40.dp)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(view.sort.label()), style = MaterialTheme.typography.labelLarge)
        }
        trailing()
    }
}

@Composable
private fun Modifier.pill() = clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)

@Composable
private fun Segment(label: String, chosen: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (chosen) colors.primary else Color.Transparent)
            .then(modifier)
            .height(34.dp)
            .padding(horizontal = 10.dp),
        Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (chosen) colors.onPrimary else colors.onSurfaceVariant
        )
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
                        .selectable(selected = chosen, role = Role.RadioButton) {
                            onChange(view.copy(sort = sort))
                            close(onDismiss)
                        }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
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
}
