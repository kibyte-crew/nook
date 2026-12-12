package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FaceSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val repository by lazy {
        PreferencesSettingsRepository(PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") })
    }

    @Test fun `face recognition is off until turned on`() = runTest {
        val before = repository.settings.first()
        assertEquals(
            listOf(false, false, false),
            with(before) {
                listOf(faceRecognition, faceRestorePrompt, facePurgePending)
            }
        )

        repository.setFaceRecognition(true)
        repository.setFaceRestorePrompt(true)
        repository.setFacePurgePending(true)

        val after = repository.settings.first()
        assertEquals(
            listOf(true, true, true),
            with(after) {
                listOf(faceRecognition, faceRestorePrompt, facePurgePending)
            }
        )
    }
}
