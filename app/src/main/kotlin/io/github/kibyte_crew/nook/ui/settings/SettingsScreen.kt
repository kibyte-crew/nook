package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.repository.Savings
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.swatch
import io.github.kibyte_crew.nook.ui.gallery.label

/** Settings: the vault at a glance, then grouped rows. Features not built yet are marked, not faked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val count by viewModel.itemCount.collectAsStateWithLifecycle()
    val bytes by viewModel.mediaBytes.collectAsStateWithLifecycle()
    val allowScreenshots by viewModel.allowScreenshots.collectAsStateWithLifecycle()
    val skipPin by viewModel.skipPin.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    val minBattery by viewModel.minBattery.collectAsStateWithLifecycle()
    val savings by viewModel.savings.collectAsStateWithLifecycle()
    val defaultSort by viewModel.defaultSort.collectAsStateWithLifecycle()
    val autoLockDelay by viewModel.autoLockDelay.collectAsStateWithLifecycle()
    val compressionLevel by viewModel.compressionLevel.collectAsStateWithLifecycle()
    val trashDays by viewModel.trashDays.collectAsStateWithLifecycle()
    val shorterTrash by viewModel.shorterTrash.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val repoUrl = "https://github.com/${viewModel.config.githubRepo}"
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }

    shorterTrash?.let {
        ConfirmSheet(
            title = pluralStringResource(R.plurals.trash_purge_title, it.count, it.count),
            text = pluralStringResource(R.plurals.trash_purge_body, it.days, it.days),
            confirmLabel = stringResource(R.string.trash_delete_now),
            onConfirm = viewModel::confirmShorterTrash,
            onDismiss = viewModel::dismissShorterTrash,
            destructive = true
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LargeTitleBar(stringResource(R.string.nav_settings), scrollBehavior) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            VaultCard(count, bytes, savings)
            Group(R.string.settings_look) {
                SettingRow(Icons.Outlined.Palette, stringResource(R.string.settings_theme))
                AccentPicker(accent, viewModel::setAccent)
                SettingRow(
                    Icons.AutoMirrored.Outlined.Sort,
                    stringResource(R.string.settings_default_sort),
                    stringResource(defaultSort.label())
                ) { picking = Picking.SORT }
            }
            Group(R.string.settings_media) {
                SettingRow(
                    Icons.Outlined.HighQuality,
                    stringResource(R.string.settings_default_quality),
                    stringResource(defaultQuality.label())
                ) { picking = Picking.QUALITY }
                SettingRow(
                    Icons.Outlined.Compress,
                    stringResource(R.string.settings_level),
                    stringResource(compressionLevel.label())
                ) { picking = Picking.LEVEL }
                SettingRow(
                    Icons.Outlined.BatteryChargingFull,
                    stringResource(R.string.settings_min_battery),
                    batteryLabel(minBattery)
                ) { picking = Picking.BATTERY }
            }
            Group(R.string.settings_security) {
                SettingRow(
                    Icons.Outlined.Timer,
                    stringResource(R.string.settings_auto_lock),
                    stringResource(autoLockDelay.label())
                ) { picking = Picking.AUTO_LOCK }
                SettingRow(
                    Icons.Outlined.Screenshot,
                    stringResource(R.string.settings_allow_screenshots),
                    stringResource(R.string.settings_allow_screenshots_body),
                    trailing = { Switch(allowScreenshots, onCheckedChange = null) }
                ) { viewModel.setAllowScreenshots(!allowScreenshots) }
                SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_change_pin), trailing = { Soon() })
            }
            Group(R.string.settings_storage) {
                SettingRow(
                    Icons.Outlined.AutoDelete,
                    stringResource(R.string.settings_trash),
                    trashLabel(trashDays)
                ) { picking = Picking.TRASH }
                SettingRow(
                    Icons.Outlined.CloudOff,
                    stringResource(R.string.settings_backup_google),
                    trailing = { Soon() }
                )
            }
            Group(R.string.settings_about) {
                SettingRow(Icons.Outlined.Info, stringResource(R.string.settings_version), viewModel.config.versionName)
                SettingRow(
                    Icons.Outlined.Groups,
                    stringResource(R.string.settings_publisher),
                    stringResource(R.string.publisher_name)
                )
                SettingRow(
                    Icons.Outlined.Code,
                    stringResource(R.string.settings_github),
                    repoUrl,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) }
                ) { uriHandler.openUri(repoUrl) }
                SettingRow(
                    Icons.Outlined.Gavel,
                    stringResource(R.string.settings_licence),
                    stringResource(R.string.settings_licence_name)
                )
            }
            if (viewModel.config.isDebug) {
                Group(R.string.settings_debug) {
                    SettingRow(
                        Icons.Outlined.BugReport,
                        stringResource(R.string.settings_skip_pin),
                        stringResource(R.string.settings_skip_pin_body),
                        trailing = { Switch(skipPin, onCheckedChange = null) }
                    ) { viewModel.setSkipPin(!skipPin) }
                }
            }
            Spacer(Modifier.height(24.dp + LocalTabBarInset.current))
        }
    }

    val dismiss = { picking = null }
    when (picking) {
        null -> Unit

        Picking.SORT -> ChoiceSheet(
            title = stringResource(R.string.settings_default_sort),
            note = stringResource(R.string.settings_default_sort_body),
            options = GallerySort.entries,
            selected = defaultSort,
            label = { stringResource(it.label()) },
            onSelect = viewModel::setDefaultSort,
            onDismiss = dismiss
        )

        Picking.QUALITY -> ChoiceSheet(
            title = stringResource(R.string.settings_default_quality),
            note = stringResource(R.string.settings_default_quality_body),
            options = MediaQuality.entries,
            selected = defaultQuality,
            label = { stringResource(it.label()) },
            description = {
                stringResource(
                    if (it == MediaQuality.ORIGINAL) {
                        R.string.quality_original_body
                    } else {
                        R.string.quality_compressed_body
                    }
                )
            },
            onSelect = viewModel::setDefaultQuality,
            onDismiss = dismiss
        )

        Picking.LEVEL -> ChoiceSheet(
            title = stringResource(R.string.settings_level),
            note = stringResource(R.string.settings_level_note),
            options = CompressionLevel.entries,
            selected = compressionLevel,
            label = { stringResource(it.label()) },
            description = {
                stringResource(
                    if (it == CompressionLevel.HIGH) {
                        R.string.settings_level_high_body
                    } else {
                        R.string.settings_level_medium_body
                    }
                )
            },
            onSelect = viewModel::setCompressionLevel,
            onDismiss = dismiss
        )

        Picking.BATTERY -> ChoiceSheet(
            title = stringResource(R.string.settings_min_battery),
            note = stringResource(R.string.settings_min_battery_body),
            options = NookSettings.COMPRESS_MIN_BATTERY_CHOICES,
            selected = minBattery,
            label = { batteryLabel(it) },
            onSelect = viewModel::setMinBattery,
            onDismiss = dismiss
        )

        Picking.AUTO_LOCK -> ChoiceSheet(
            title = stringResource(R.string.settings_auto_lock),
            note = stringResource(R.string.settings_auto_lock_body),
            options = AutoLockDelay.entries,
            selected = autoLockDelay,
            label = { stringResource(it.label()) },
            onSelect = viewModel::setAutoLockDelay,
            onDismiss = dismiss
        )

        Picking.TRASH -> ChoiceSheet(
            title = stringResource(R.string.settings_trash),
            note = stringResource(R.string.settings_trash_body),
            options = NookSettings.TRASH_DAY_CHOICES,
            selected = trashDays,
            label = { trashLabel(it) },
            onSelect = viewModel::setTrashDays,
            onDismiss = dismiss
        )
    }
}

private enum class Picking { SORT, QUALITY, LEVEL, BATTERY, AUTO_LOCK, TRASH }

/** How much is in the vault and what compression has saved. */
@Composable
private fun VaultCard(count: Int, bytes: Long, savings: Savings) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(colors.primary.copy(alpha = 0.22f), colors.surfaceContainer)
                )
            )
            .background(colors.surfaceContainer.copy(alpha = 0.35f))
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                stringResource(R.string.settings_vault),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant
            )
            Text(
                Format.bytes(bytes),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                pluralStringResource(R.plurals.settings_items, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        if (savings.count > 0) {
            val left = (savings.afterBytes.toFloat() / savings.beforeBytes.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(left).fillMaxHeight().clip(CircleShape).background(colors.primary))
            }
            Text(
                pluralStringResource(
                    R.plurals.settings_saved_summary,
                    savings.count,
                    Format.bytes(savings.savedBytes),
                    savings.percent,
                    savings.count
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 8.dp)
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 4.dp),
        content = content
    )
}

/** An icon in a tile, the name, and under it what is chosen now. */
@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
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

@Composable
private fun Soon() {
    Text(
        stringResource(R.string.settings_soon),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/** Picking a value applies it and closes the sheet. */
@Composable
private fun <T> ChoiceSheet(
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
private fun batteryLabel(percent: Int) = if (percent == 0) {
    stringResource(R.string.settings_battery_any)
} else {
    stringResource(R.string.settings_battery_percent, percent)
}

@Composable
private fun trashLabel(days: Int) = if (days == 0) {
    stringResource(R.string.settings_never)
} else {
    pluralStringResource(R.plurals.settings_days, days, days)
}

private fun MediaQuality.label() = when (this) {
    MediaQuality.ORIGINAL -> R.string.quality_original
    MediaQuality.COMPRESSED -> R.string.quality_compressed
}

private fun CompressionLevel.label() = when (this) {
    CompressionLevel.HIGH -> R.string.level_high
    CompressionLevel.MEDIUM -> R.string.level_medium
}

private fun AutoLockDelay.label() = when (this) {
    AutoLockDelay.IMMEDIATELY -> R.string.lock_delay_now
    AutoLockDelay.SECONDS_30 -> R.string.lock_delay_30s
    AutoLockDelay.MINUTE_1 -> R.string.lock_delay_1m
    AutoLockDelay.MINUTES_5 -> R.string.lock_delay_5m
    AutoLockDelay.NEVER -> R.string.settings_never
}

@Composable
private fun AccentPicker(selected: AccentColor, onSelect: (AccentColor) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 4.dp, end = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AccentColor.entries.forEach { accent ->
            val name = stringResource(accent.label())
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.swatch)
                    .selectable(selected = accent == selected, role = Role.RadioButton) { onSelect(accent) }
                    .semantics { contentDescription = name },
                Alignment.Center
            ) {
                if (accent == selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black)
            }
        }
    }
}

private fun AccentColor.label() = when (this) {
    AccentColor.WHITE -> R.string.accent_white
    AccentColor.BLUE -> R.string.accent_blue
    AccentColor.ORANGE -> R.string.accent_orange
    AccentColor.GREEN -> R.string.accent_green
    AccentColor.PURPLE -> R.string.accent_purple
    AccentColor.PINK -> R.string.accent_pink
    AccentColor.YELLOW -> R.string.accent_yellow
}
