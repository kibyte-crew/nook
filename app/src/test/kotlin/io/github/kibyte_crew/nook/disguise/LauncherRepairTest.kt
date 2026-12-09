package io.github.kibyte_crew.nook.disguise

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class LauncherRepairTest {
    @Test
    fun `nothing enabled means the app has no launcher icon`() {
        assertTrue(launcherMissing { false })
    }

    @Test
    fun `a removed icon from an older release counts as missing`() {
        // 0.2.0 users could be on LauncherSunset, which no longer exists, with LauncherNook disabled.
        assertTrue(launcherMissing { it == "LauncherSunset" })
    }

    @Test
    fun `an accent icon is a launcher`() {
        assertFalse(launcherMissing { it == "LauncherAccentPink" })
    }

    @Test
    fun `the original icon is a launcher`() {
        assertFalse(launcherMissing { it == "LauncherNook" })
    }

    @Test
    fun `a disguise is a launcher`() {
        assertFalse(launcherMissing { it == "LauncherCalculator" })
    }

    @Test
    fun `the icon swaps only once nothing is showing and Nook is not mid-flow`() {
        assertTrue(shouldSwapIcon(startedActivities = 0, inExternalFlow = false))
        assertFalse(shouldSwapIcon(startedActivities = 1, inExternalFlow = false))
        assertFalse(shouldSwapIcon(startedActivities = 0, inExternalFlow = true))
    }

    @Test
    fun `swap decision matches the flow flag only when nothing is started`() {
        assertEquals(false, shouldSwapIcon(2, true))
    }
}
