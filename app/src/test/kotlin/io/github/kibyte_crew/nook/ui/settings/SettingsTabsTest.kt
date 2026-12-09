package io.github.kibyte_crew.nook.ui.settings

import kotlin.test.assertEquals
import org.junit.Test

class SettingsTabsTest {
    @Test fun `the real vault has all four tabs`() =
        assertEquals(
            listOf(SettingsTab.LOCK, SettingsTab.STORAGE, SettingsTab.MEDIA, SettingsTab.ABOUT),
            settingsTabs(decoy = false)
        )

    @Test fun `the decoy vault has no storage tab`() =
        assertEquals(listOf(SettingsTab.LOCK, SettingsTab.MEDIA, SettingsTab.ABOUT), settingsTabs(decoy = true))

    @Test fun `a tab that is gone falls back to the first`() =
        assertEquals(SettingsTab.LOCK, chosenTab(SettingsTab.STORAGE, settingsTabs(decoy = true)))

    @Test fun `a tab that is there is kept`() =
        assertEquals(SettingsTab.MEDIA, chosenTab(SettingsTab.MEDIA, settingsTabs(decoy = true)))
}
