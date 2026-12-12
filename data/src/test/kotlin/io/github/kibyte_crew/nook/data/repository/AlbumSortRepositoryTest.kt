package io.github.kibyte_crew.nook.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.data.datastore.PreferencesSettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlbumSortRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val store by lazy { PreferenceDataStoreFactory.create { tmp.newFile("settings.preferences_pb") } }
    private val settings by lazy { PreferencesSettingsRepository(store) }
    private val space = VaultSpace()
    private val sorts by lazy { AlbumSortRepository(settings, space) }

    @Test fun `the order is remembered per album`() = runTest {
        sorts.set(AlbumId("x"), AlbumSort.OLDEST)

        assertEquals(AlbumSort.OLDEST, sorts.observe(AlbumId("x")).first())
        assertEquals(AlbumSort.NEWEST, sorts.observe(AlbumId("y")).first())
    }

    @Test fun `a decoy album's order is not stored`() = runTest {
        space.enter(decoy = true)

        sorts.set(AlbumId("x"), AlbumSort.SIZE)

        assertEquals(AlbumSort.SIZE, sorts.observe(AlbumId("x")).first())
        assertEquals(AlbumSort.NEWEST, settings.albumSort("x").first())
    }
}
