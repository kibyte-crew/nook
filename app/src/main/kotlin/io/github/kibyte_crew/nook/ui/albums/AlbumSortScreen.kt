package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import io.github.kibyte_crew.nook.ui.gallery.Choices
import io.github.kibyte_crew.nook.ui.gallery.OptionsScreen
import io.github.kibyte_crew.nook.ui.gallery.STAGGER_MS

/** The order inside one album, in the same huge words as the Pictures sort screen. */
@Composable
fun AlbumSortScreen(sort: AlbumSort, onChange: (AlbumSort) -> Unit, onDismiss: () -> Unit) {
    OptionsScreen(onDismiss) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            VoltLabel(stringResource(R.string.sort_by), Modifier.riseIn(0, STAGGER_MS))
            Choices(
                AlbumSort.entries,
                sort,
                44.sp,
                { stringResource(it.label()) },
                onSelect = onChange,
                itemModifier = { Modifier.riseIn(1 + it, STAGGER_MS) }
            )
        }
    }
}

internal fun AlbumSort.label() = when (this) {
    AlbumSort.NEWEST -> R.string.sort_newest
    AlbumSort.OLDEST -> R.string.sort_oldest
    AlbumSort.ADDED -> R.string.sort_recently_added
    AlbumSort.SIZE -> R.string.sort_largest
}
