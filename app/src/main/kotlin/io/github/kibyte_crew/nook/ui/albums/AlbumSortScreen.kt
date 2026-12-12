package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.gallery.Choices

/** The order inside one album, in the same huge words as the Pictures sort screen. */
@Composable
fun AlbumSortScreen(sort: AlbumSort, onChange: (AlbumSort) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Volt.Background).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                VoltLabel(stringResource(R.string.sort_by))
                Choices(AlbumSort.entries, sort, 44.sp, { stringResource(it.label()) }, onChange)
            }
            VoltButton(stringResource(R.string.action_done), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

internal fun AlbumSort.label() = when (this) {
    AlbumSort.NEWEST -> R.string.sort_newest
    AlbumSort.OLDEST -> R.string.sort_oldest
    AlbumSort.ADDED -> R.string.sort_recently_added
    AlbumSort.SIZE -> R.string.sort_largest
}
