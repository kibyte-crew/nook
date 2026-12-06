package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.CompressionActivity
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import io.github.kibyte_crew.nook.ui.designsystem.gliding

/**
 * Beside the sort control while something is going on in the background. Turns while it is being
 * worked on, and holds still while it waits. Backup will report here too.
 */
@Composable
fun ActivityButton(activity: CompressionActivity, onClick: () -> Unit) {
    val angle = if (activity.current != null) {
        rememberInfiniteTransition(label = "activity").animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(TURN_MS, easing = LinearEasing)),
            label = "turn"
        )
    } else {
        null
    }
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .pill()
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center
    ) {
        Icon(
            if (activity.waitingForBattery != null) Icons.Outlined.BatteryAlert else Icons.Rounded.Sync,
            contentDescription = stringResource(R.string.activity_title),
            // Read while drawing, so turning doesn't recompose.
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = angle?.value ?: 0f },
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun ActivitySheet(activity: CompressionActivity, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.activity_title)) { close ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompressionSection(activity)
        }
        SheetActions(stringResource(R.string.action_close), { close(onDismiss) })
    }
}

@Composable
private fun CompressionSection(activity: CompressionActivity) {
    val battery = activity.waitingForBattery
    val headline = when {
        activity.pending == 0 -> stringResource(R.string.activity_done)
        activity.current == ItemKind.VIDEO -> stringResource(R.string.activity_video)
        activity.current == ItemKind.PHOTO -> stringResource(R.string.activity_photo)
        battery != null -> stringResource(R.string.compression_battery_low)
        activity.pausedForHeat -> stringResource(R.string.compression_hot)
        else -> stringResource(R.string.activity_waiting)
    }
    Text(headline, style = MaterialTheme.typography.titleMedium)
    if (activity.pending == 0) return

    if (activity.current == ItemKind.VIDEO) {
        val shown = gliding(activity.fraction)
        LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth())
        Detail(stringResource(R.string.activity_percent, (activity.fraction * 100).toInt()))
    } else if (activity.current == ItemKind.PHOTO) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else if (battery != null) {
        Detail(stringResource(R.string.activity_battery, battery))
    } else if (activity.pausedForHeat) {
        Detail(stringResource(R.string.compression_hot_body))
    } else {
        Detail(stringResource(R.string.activity_waiting_body))
    }
    val left = listOfNotNull(
        activity.photos.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.activity_photos, it, it) },
        activity.videos.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.activity_videos, it, it) }
    )
    Detail(stringResource(R.string.activity_left, left.joinToString(", ")))
}

@Composable
private fun Detail(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private const val TURN_MS = 1_400
