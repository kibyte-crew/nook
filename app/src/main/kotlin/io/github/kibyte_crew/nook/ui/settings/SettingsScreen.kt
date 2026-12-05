package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.QualityPicker
import io.github.kibyte_crew.nook.ui.designsystem.swatch
import io.github.kibyte_crew.nook.ui.gallery.label

/** Settings. Rows for features not built yet say so instead of pretending to work. */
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
    val autoLock by viewModel.autoLock.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val later = stringResource(R.string.settings_coming_later)
    val repoUrl = "https://github.com/${viewModel.config.githubRepo}"

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LargeTitleBar(stringResource(R.string.nav_settings), scrollBehavior) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).verticalScroll(rememberScrollState())
        ) {
            SettingsGroup(R.string.settings_theme) {
                AccentPicker(accent, viewModel::setAccent)
            }
            SettingsGroup(R.string.settings_photos_page) {
                SettingLabel(R.string.settings_default_sort, R.string.settings_default_sort_body)
                SortChoices(defaultSort, viewModel::setDefaultSort)
            }
            SettingsGroup(R.string.settings_media) {
                SettingLabel(R.string.settings_default_quality, R.string.settings_default_quality_body)
                QualityPicker(defaultQuality, viewModel::setDefaultQuality, Modifier.padding(horizontal = 16.dp))
                SettingLabel(R.string.settings_min_battery, R.string.settings_min_battery_body)
                BatteryChoices(minBattery, viewModel::setMinBattery)
            }
            SettingsGroup(R.string.settings_backup) {
                SettingsRow(stringResource(R.string.settings_backup_google), later)
            }
            SettingsGroup(R.string.settings_storage) {
                SettingsRow(
                    stringResource(R.string.settings_storage_usage),
                    pluralStringResource(R.plurals.settings_usage, count, count, Format.bytes(bytes))
                )
                SettingsRow(
                    stringResource(R.string.settings_saved),
                    if (savings.count == 0) {
                        stringResource(R.string.settings_saved_none)
                    } else {
                        pluralStringResource(
                            R.plurals.settings_saved_detail,
                            savings.count,
                            savings.count,
                            Format.bytes(savings.beforeBytes),
                            Format.bytes(savings.afterBytes),
                            Format.bytes(savings.savedBytes),
                            savings.percent
                        )
                    }
                )
            }
            SettingsGroup(R.string.settings_security) {
                SettingsRow(stringResource(R.string.settings_change_pin), later)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_auto_lock)) },
                    supportingContent = {
                        Text(
                            stringResource(
                                if (autoLock) R.string.settings_auto_lock_body else R.string.settings_auto_lock_off
                            )
                        )
                    },
                    trailingContent = { Switch(autoLock, onCheckedChange = viewModel::setAutoLock) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
            SettingsGroup(R.string.settings_about) {
                SettingsRow(stringResource(R.string.settings_version), viewModel.config.versionName)
                SettingsRow(stringResource(R.string.settings_publisher), stringResource(R.string.publisher_name))
                SettingsRow(stringResource(R.string.settings_github), repoUrl) { uriHandler.openUri(repoUrl) }
                SettingsRow(stringResource(R.string.settings_licence), stringResource(R.string.settings_licence_name))
            }
            if (viewModel.config.isDebug) {
                SettingsGroup(R.string.settings_debug) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.settings_allow_screenshots)) },
                        trailingContent = {
                            Switch(allowScreenshots, onCheckedChange = viewModel::setAllowScreenshots)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.settings_skip_pin)) },
                        supportingContent = { Text(stringResource(R.string.settings_skip_pin_body)) },
                        trailingContent = { Switch(skipPin, onCheckedChange = viewModel::setSkipPin) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
            Spacer(Modifier.height(24.dp + LocalTabBarInset.current))
        }
    }
}

@Composable
private fun SettingLabel(title: Int, body: Int) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SortChoices(selected: GallerySort, onSelect: (GallerySort) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GallerySort.entries.forEach { sort ->
            FilterChip(
                selected = sort == selected,
                onClick = { onSelect(sort) },
                label = { Text(stringResource(sort.label())) }
            )
        }
    }
}

@Composable
private fun BatteryChoices(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NookSettings.COMPRESS_MIN_BATTERY_CHOICES.forEach { percent ->
            FilterChip(
                selected = percent == selected,
                onClick = { onSelect(percent) },
                label = {
                    Text(
                        if (percent == 0) {
                            stringResource(R.string.settings_battery_any)
                        } else {
                            stringResource(R.string.settings_battery_percent, percent)
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun AccentPicker(selected: AccentColor, onSelect: (AccentColor) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp).selectableGroup(),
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

@Composable
private fun SettingsGroup(title: Int, content: @Composable () -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 8.dp)
    )
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        Column(Modifier.padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun SettingsRow(title: String, summary: String, onClick: (() -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    )
}
