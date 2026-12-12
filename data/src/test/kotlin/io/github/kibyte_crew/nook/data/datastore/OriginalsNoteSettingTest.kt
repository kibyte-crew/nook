package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OriginalsNoteSettingTest {
    @get:Rule val tmp = TemporaryFolder()

    private val repository by lazy {
        PreferencesSettingsRepository(PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") })
    }

    @Test fun `the note about originals is due until it has been read`() = runTest {
        assertFalse(repository.settings.first().originalsNoteShown)

        repository.setOriginalsNoteShown()

        assertTrue(repository.settings.first().originalsNoteShown)
    }
}
