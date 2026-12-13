package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.security.LockSetup
import io.github.kibyte_crew.nook.data.sync.Freeable
import io.github.kibyte_crew.nook.data.sync.Freed
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.panel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.gallery.label
import io.github.kibyte_crew.nook.ui.lock.PinTask
import io.github.kibyte_crew.nook.ui.lock.deviceHasScreenLock
import io.github.kibyte_crew.nook.ui.lock.rememberDeviceAuth

@Composable
internal fun Group(title: Int, step: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    if (step != null) {
        // A numbered step: the number big, the title beside it.
        Row(
            Modifier.padding(start = 12.dp, top = 22.dp, bottom = 8.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoltHeading("%02d".format(step), size = 40.sp, color = MaterialTheme.colorScheme.primary)
            VoltHeading(stringResource(title), size = 24.sp)
        }
    } else {
        VoltLabel(
            stringResource(title),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 8.dp)
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .panel(RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 4.dp),
        content = content
    )
}

/** An icon in a tile, the name, and under it what is chosen now. */
@Composable
internal fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Drawn under the value, such as a progress bar. */
    below: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            // The sink comes before the rounding so the highlight keeps its shape while it shrinks.
            .then(if (onClick != null) Modifier.pressDown(interaction) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.surfaceContainerHighest),
            Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            below?.invoke()
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.outline
            )
        }
    }
}

/** Picking a value applies it and closes the sheet. */
@Composable
internal fun <T> ChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
    description: (@Composable (T) -> String)? = null
) {
    val colors = MaterialTheme.colorScheme
    BottomSheet(onDismiss, title) { close ->
        if (note != null) {
            Text(note, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        }
        Column(
            Modifier.padding(horizontal = 16.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val chosen = option == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (chosen) colors.surfaceContainerHighest else Color.Transparent)
                        .selectable(selected = chosen, role = Role.RadioButton) {
                            onSelect(option)
                            close(onDismiss)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(label(option))
                        if (description != null) {
                            Text(
                                description(option),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (chosen) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary)
                }
            }
        }
    }
}

@Composable
internal fun batteryLabel(percent: Int) = if (percent == 0) {
    stringResource(R.string.settings_battery_any)
} else {
    stringResource(R.string.settings_battery_percent, percent)
}

@Composable
internal fun trashLabel(days: Int) = if (days == 0) {
    stringResource(R.string.settings_never)
} else {
    pluralStringResource(R.plurals.settings_days, days, days)
}

internal fun MediaQuality.label() = when (this) {
    MediaQuality.ORIGINAL -> R.string.quality_original
    MediaQuality.COMPRESSED -> R.string.quality_compressed
}

internal fun CompressionLevel.label() = when (this) {
    CompressionLevel.HIGH -> R.string.level_high
    CompressionLevel.MEDIUM -> R.string.level_medium
}

internal fun AutoLockDelay.label() = when (this) {
    AutoLockDelay.IMMEDIATELY -> R.string.lock_delay_now
    AutoLockDelay.SECONDS_30 -> R.string.lock_delay_30s
    AutoLockDelay.MINUTE_1 -> R.string.lock_delay_1m
    AutoLockDelay.MINUTES_5 -> R.string.lock_delay_5m
    AutoLockDelay.NEVER -> R.string.settings_never
}

@Composable
internal fun LockRows(locks: LockSetup?, viewModel: SettingsViewModel, onPin: (PinTask) -> Unit) {
    val hasScreenLock = deviceHasScreenLock()
    val ask = rememberDeviceAuth(viewModel::onDeviceAuthAsking, viewModel::onDeviceAuthAnswered)
    val fingerprint = locks?.deviceAuth == true
    val toggle: () -> Unit = {
        if (!hasScreenLock) {
            // Nothing to ask for, so only switching it off makes sense.
            viewModel.setDeviceAuthLock(false)
        } else {
            ask { viewModel.setDeviceAuthLock(!fingerprint) }
        }
    }
    SettingRow(
        Icons.Outlined.Fingerprint,
        stringResource(R.string.settings_fingerprint),
        stringResource(if (hasScreenLock) R.string.settings_fingerprint_body else R.string.settings_fingerprint_none),
        trailing = { Switch(fingerprint, onCheckedChange = null) },
        onClick = if (hasScreenLock || fingerprint) toggle else null
    )
    if (locks?.pin == true) {
        SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_change_pin)) { onPin(PinTask.CHANGE) }
        SettingRow(Icons.Outlined.LockOpen, stringResource(R.string.settings_remove_pin)) { onPin(PinTask.REMOVE) }
    } else {
        SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_set_pin)) { onPin(PinTask.SET) }
    }
}

@Composable
internal fun freeUpLabel(freeable: Freeable, freed: FreeUpState, connected: Boolean): String = when {
    freed == FreeUpState.Working -> stringResource(R.string.free_up_working)
    freed is FreeUpState.Done -> stringResource(R.string.free_up_done, Format.bytes(freed.bytes))
    freed is FreeUpState.Failed -> stringResource(
        when (freed.why) {
            Freed.Why.NOT_CONNECTED -> R.string.free_up_not_connected
            Freed.Why.SIGN_IN -> R.string.free_up_sign_in
            Freed.Why.OFFLINE -> R.string.free_up_offline
            Freed.Why.OTHER -> R.string.free_up_failed
        }
    )
    !connected -> stringResource(R.string.free_up_not_connected)
    freeable.items == 0 -> stringResource(R.string.free_up_nothing)
    else -> stringResource(R.string.free_up_available, Format.bytes(freeable.bytes))
}
