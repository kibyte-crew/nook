package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** [base] with the motion a closing sheet uses stretched out. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class SlowerClosing(private val base: MotionScheme) : MotionScheme by base {
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(SHEET_CLOSE_MS, easing = FastOutSlowInEasing)
}

private const val SHEET_CLOSE_MS = 300

/** Closes the sheet with its slide-down animation, then runs the action. */
typealias CloseSheet = (then: () -> Unit) -> Unit

/**
 * Every question, form and menu in the app comes up from the bottom through this. With
 * [dismissible] off, only the content can close it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    dismissible: Boolean = true,
    onOpened: () -> Unit = {},
    content: @Composable ColumnScope.(CloseSheet) -> Unit
) {
    val state = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { dismissible || it != SheetValue.Hidden }
    )
    val scope = rememberCoroutineScope()
    val opened by rememberUpdatedState(onOpened)
    // For work that would fight the slide-up, such as raising the keyboard.
    LaunchedEffect(state) {
        snapshotFlow { state.currentValue == SheetValue.Expanded && !state.isAnimationRunning }.first { it }
        opened()
    }
    var closing by remember { mutableStateOf(false) }
    val close: CloseSheet = { then ->
        // A second tap while sliding away must not run the action twice.
        if (!closing) {
            closing = true
            scope.launch { state.hide() }.invokeOnCompletion { then() }
        }
    }
    // Material closes a sheet with its quickest motion, which looks like it simply vanishes.
    val standard = MaterialTheme.motionScheme
    MaterialTheme(motionScheme = remember(standard) { SlowerClosing(standard) }) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = state,
            sheetGesturesEnabled = dismissible,
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissible)
        ) {
            // The slower closing is for the sheet alone.
            MaterialTheme(motionScheme = standard) {
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (title != null) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                    content(close)
                }
            }
        }
    }
}

/**
 * The buttons at the foot of a sheet: compact and side by side, cancel first. Either one can be
 * left out.
 */
@Composable
fun SheetActions(
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    onCancel: (() -> Unit)? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    confirmIcon: ImageVector? = null
) {
    val size = Modifier.widthIn(min = 120.dp).height(40.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        if (onCancel != null) {
            FilledTonalButton(
                onClick = onCancel,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = size
            ) { Text(stringResource(R.string.action_cancel)) }
        }
        if (confirmLabel != null) {
            Button(
                onClick = onConfirm,
                enabled = enabled,
                colors = if (destructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = size
            ) {
                if (confirmIcon != null) {
                    Icon(confirmIcon, contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                }
                Text(confirmLabel)
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    BottomSheet(onDismiss, title) { close ->
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        SheetActions(
            confirmLabel = confirmLabel,
            onConfirm = { close(onConfirm) },
            onCancel = { close(onDismiss) },
            destructive = destructive
        )
    }
}

/** One choice in a sheet of actions. */
@Composable
fun SheetRow(icon: ImageVector, label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, color = tint)
    }
}
