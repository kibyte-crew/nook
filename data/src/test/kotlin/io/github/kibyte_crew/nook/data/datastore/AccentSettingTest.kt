package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccentSettingTest {
    @get:Rule val tmp = TemporaryFolder()

    private val store by lazy { PreferenceDataStoreFactory.create { tmp.newFile("settings.preferences_pb") } }
    private val repository by lazy { PreferencesSettingsRepository(store) }

    @Test fun `a new install is lime`() = runTest {
        assertEquals(AccentColor.LIME, repository.settings.first().accent)
    }

    @Test fun `the old accent is not carried over`() = runTest {
        store.edit {
            it[stringPreferencesKey("accent")] = "WHITE"
            it[stringPreferencesKey("theme")] = "AURORA"
        }
        assertEquals(AccentColor.LIME, repository.settings.first().accent)
    }

    @Test fun `a chosen accent is kept`() = runTest {
        repository.setAccent(AccentColor.PINK)
        assertEquals(AccentColor.PINK, repository.settings.first().accent)
    }

    @Test fun `an unknown stored value is lime`() = runTest {
        store.edit { it[stringPreferencesKey("volt_accent")] = "TEAL" }
        assertEquals(AccentColor.LIME, repository.settings.first().accent)
    }
}
