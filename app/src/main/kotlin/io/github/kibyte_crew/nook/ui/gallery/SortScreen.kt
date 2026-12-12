package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import kotlinx.coroutines.launch

/** What to show and how to order it, in huge words. A tap applies it at once; Done closes. */
@Composable
fun SortScreen(view: GalleryView, onChange: (GalleryView) -> Unit, onDismiss: () -> Unit) {
    OptionsScreen(onDismiss) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            VoltLabel(stringResource(R.string.sort_show), Modifier.riseIn(0, STAGGER_MS))
            Choices(
                GalleryFilter.entries,
                view.filter,
                60.sp,
                { stringResource(it.label()) },
                onSelect = { onChange(view.copy(filter = it)) },
                itemModifier = { Modifier.riseIn(1 + it, STAGGER_MS) }
            )
            Spacer(Modifier.height(24.dp))
            val sortStart = GalleryFilter.entries.size + 1
            VoltLabel(stringResource(R.string.sort_by), Modifier.riseIn(sortStart, STAGGER_MS))
            Choices(
                GallerySort.entries,
                view.sort,
                44.sp,
                { stringResource(it.label()) },
                onSelect = { onChange(view.copy(sort = it)) },
                itemModifier = { Modifier.riseIn(sortStart + 1 + it, STAGGER_MS) }
            )
        }
    }
}

/** A full screen of options that fades in and out, over a Done button. */
@Composable
internal fun OptionsScreen(onDismiss: () -> Unit, options: @Composable ColumnScope.() -> Unit) {
    val open = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { open.animateTo(1f, tween(MOTION_MS)) }
    // Fades away before the window goes.
    val close: () -> Unit = {
        scope.launch {
            open.animateTo(0f, tween(MOTION_MS))
            onDismiss()
        }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The window's own dim and animation would fight this one.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setWindowAnimations(0)
            window?.setDimAmount(0f)
        }
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = open.value
                    translationY = (1f - open.value) * -SLIDE.toPx()
                }
                .background(Volt.Background).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            options()
            VoltButton(stringResource(R.string.action_done), close, Modifier.fillMaxWidth())
        }
    }
}

internal const val STAGGER_MS = 30
private val SLIDE = 24.dp

@Composable
internal fun <T> Choices(
    options: List<T>,
    selected: T,
    size: TextUnit,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    itemModifier: (Int) -> Modifier = { Modifier }
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, option ->
            val chosen = option == selected
            Box(
                itemModifier(index).fillMaxWidth().selectable(chosen, role = Role.RadioButton) {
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
