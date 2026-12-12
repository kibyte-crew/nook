package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel

/** What to show and how to order it, in huge words. A tap applies it at once; Done closes. */
@Composable
fun SortScreen(view: GalleryView, onChange: (GalleryView) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Volt.Background).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                VoltLabel(stringResource(R.string.sort_show))
                Choices(GalleryFilter.entries, view.filter, 60.sp, { stringResource(it.label()) }) {
                    onChange(view.copy(filter = it))
                }
                Spacer(Modifier.height(24.dp))
                VoltLabel(stringResource(R.string.sort_by))
                Choices(GallerySort.entries, view.sort, 44.sp, { stringResource(it.label()) }) {
                    onChange(view.copy(sort = it))
                }
            }
            VoltButton(stringResource(R.string.action_done), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun <T> Choices(
    options: List<T>,
    selected: T,
    size: TextUnit,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { option ->
            val chosen = option == selected
            Box(
                Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton) {
                    onSelect(option)
                }.padding(vertical = 2.dp)
            ) {
                VoltHeading(
                    label(option),
                    size = size,
                    color = if (chosen) MaterialTheme.colorScheme.primary else Volt.TextDim
                )
            }
        }
    }
}
