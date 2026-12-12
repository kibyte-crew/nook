package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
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
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments
import io.github.kibyte_crew.nook.ui.designsystem.accentBrush
import io.github.kibyte_crew.nook.ui.designsystem.panel

internal val BAR_FILTERS = listOf(GalleryFilter.ALL, GalleryFilter.PHOTOS, GalleryFilter.VIDEOS)

/** Under the title: what is shown, one tap each, and the order, with a sheet to change it. */
@Composable
fun ViewControls(
    view: GalleryView,
    onChange: (GalleryView) -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        // As wide as the screen, so scrolling doesn't cut the floating pills' shadows off beside them.
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VoltSegments(
            // Favourites and No album are chosen on the sort screen only.
            BAR_FILTERS,
            view.filter,
            label = { stringResource(it.label()) },
            onSelect = { onChange(view.copy(filter = it)) }
        )
        trailing()
    }
}

/** Opens the full-screen choice of what to show and how to order it. */
@Composable
internal fun SortButton(order: String, onClick: () -> Unit, hiddenFilter: String? = null) {
    // A dot says something is filtered that the bar below doesn't show.
    val state = listOfNotNull(hiddenFilter, order).joinToString()
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .pill()
            .clickable(role = Role.Button, onClick = onClick)
            // The icon alone doesn't say which order is on.
            .semantics { stateDescription = state },
        Alignment.Center
    ) {
        Icon(Icons.Outlined.SwapVert, stringResource(R.string.sort_by), Modifier.size(20.dp))
        if (hiddenFilter != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(8.dp).background(accent, CircleShape))
        }
    }
}

@Composable
internal fun Modifier.pill() = panel(CircleShape, Volt.Surface)

/** Censor mode, a tap away. */
@Composable
internal fun CensorButton(censored: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .pill()
            .then(if (censored) Modifier.clip(CircleShape).background(accentBrush()) else Modifier)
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

internal fun GallerySort.label() = when (this) {
    GallerySort.TAKEN -> R.string.sort_taken
    GallerySort.ADDED -> R.string.sort_added
    GallerySort.SIZE -> R.string.sort_size
}

internal fun GalleryFilter.label() = when (this) {
    GalleryFilter.ALL -> R.string.filter_all
    GalleryFilter.PHOTOS -> R.string.filter_photos
    GalleryFilter.VIDEOS -> R.string.filter_videos
    GalleryFilter.FAVOURITES -> R.string.filter_favourites
    GalleryFilter.UNSORTED -> R.string.filter_unsorted
}
