package io.github.kibyte_crew.nook.ui.settings

import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceActivity
import io.github.kibyte_crew.nook.data.faces.FaceScanner
import io.github.kibyte_crew.nook.data.faces.ModelStore
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** What face recognition is doing, for every screen that says so. */
class FaceStatusSource @Inject constructor(
    private val settings: SettingsRepository,
    private val models: ModelStore,
    private val activity: FaceActivity,
    private val scanner: FaceScanner
) {
    fun observe(): Flow<FaceStatus> = combine(
        settings.settings.map { it.faceRecognition },
        activity.work,
        scanner.observeProgress()
    ) { enabled, work, (scanned, total) ->
        faceStatus(
            enabled,
            models.installed() != null,
            work.download,
            work.downloadFailure != null,
            scanned,
            total,
            work.outcome
        )
    }
}
