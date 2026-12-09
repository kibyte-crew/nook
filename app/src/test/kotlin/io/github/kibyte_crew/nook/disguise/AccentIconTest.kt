package io.github.kibyte_crew.nook.disguise

import io.github.kibyte_crew.nook.data.datastore.AccentColor
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class AccentIconTest {
    @Test fun `lime keeps the original launcher entry`() = assertEquals("LauncherNook", accentAlias(AccentColor.LIME))

    @Test fun `every accent has its own entry`() {
        val aliases = AccentColor.entries.map(::accentAlias)
        assertEquals(AccentColor.entries.size, aliases.toSet().size)
    }

    @Test fun `the others are named after their accent`() {
        assertTrue(
            AccentColor.entries.filter { it != AccentColor.LIME }.all {
                accentAlias(it) ==
                    "LauncherAccent" + it.name.lowercase().replaceFirstChar(Char::uppercase)
            }
        )
    }
}
