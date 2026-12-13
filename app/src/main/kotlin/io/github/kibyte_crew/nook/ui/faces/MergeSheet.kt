package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel

/** Shows both faces, so a wrong pick is obvious, and which way they go together. */
@Composable
internal fun MergeSheet(
    from: PersonSummary,
    into: PersonSummary,
    kept: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BottomSheet(onDismiss, stringResource(R.string.faces_merge_confirm_title)) { close ->
        // The two lean together as the sheet arrives.
        val apart = remember { Animatable(1f) }
        LaunchedEffect(Unit) { apart.animateTo(0f, tween(LEAN_MS, delayMillis = LEAN_DELAY_MS)) }
        Row(
            Modifier.fillMaxWidth(),
            Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            Alignment.CenterVertically
        ) {
            PersonFace(from, Modifier.size(84.dp).graphicsLayer { translationX = -apart.value * LEAN.dp.toPx() })
            VoltLabel("→", color = MaterialTheme.colorScheme.primary, size = 24.sp)
            PersonFace(into, Modifier.size(84.dp).graphicsLayer { translationX = apart.value * LEAN.dp.toPx() })
        }
        Text(
            stringResource(R.string.faces_merge_body, kept),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        SheetActions(
            confirmLabel = stringResource(R.string.faces_merge),
            onConfirm = { close(onConfirm) },
            onCancel = { close(onDismiss) }
        )
    }
}

private const val LEAN = 40
private const val LEAN_MS = 350
private const val LEAN_DELAY_MS = 150
