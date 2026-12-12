package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments

enum class SettingsTab { LOCK, STORAGE, MEDIA, AI, ABOUT }

/** The decoy vault has no backup or deleting, so no Storage tab, and its faces are never looked at. */
fun settingsTabs(decoy: Boolean): List<SettingsTab> =
    if (decoy) SettingsTab.entries - setOf(SettingsTab.STORAGE, SettingsTab.AI) else SettingsTab.entries

/** The tab asked for, or the first one when it is not on offer here. */
fun chosenTab(saved: SettingsTab, available: List<SettingsTab>): SettingsTab =
    saved.takeIf { it in available } ?: available.first()

/** Kept for as long as the app is open, so coming back to Settings finds the same tab. */
private var lastTab = SettingsTab.LOCK

internal fun rememberedTab() = lastTab

internal fun rememberTab(tab: SettingsTab) {
    lastTab = tab
}

@Composable
internal fun SettingsTabBar(
    tabs: List<SettingsTab>,
    selected: SettingsTab,
    onSelect: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    VoltSegments(tabs, selected, label = { stringResource(it.label()) }, onSelect = onSelect, modifier = modifier)
}

private fun SettingsTab.label() = when (this) {
    SettingsTab.LOCK -> R.string.settings_tab_lock
    SettingsTab.STORAGE -> R.string.settings_storage
    SettingsTab.MEDIA -> R.string.settings_media
    SettingsTab.AI -> R.string.settings_ai
    SettingsTab.ABOUT -> R.string.settings_about
}
