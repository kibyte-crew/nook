package io.github.kibyte_crew.nook.processing

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.DownloadResult
import io.github.kibyte_crew.nook.data.faces.FaceActivity
import io.github.kibyte_crew.nook.data.faces.FaceScanner
import io.github.kibyte_crew.nook.data.faces.ModelStore
import io.github.kibyte_crew.nook.data.faces.ScanOutcome
import kotlinx.coroutines.flow.first

/** Fetches the face models if they are missing, then looks for faces. */
@HiltWorker
class FaceScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val settings: SettingsRepository,
    private val models: ModelStore,
    private val scanner: FaceScanner,
    private val activity: FaceActivity
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!settings.settings.first().faceRecognition) return Result.success()
        if (models.installed() == null) {
            activity.downloading(0f)
            val result = models.download(activity::downloading)
            activity.downloaded(result)
            // A bad file or a full phone won't mend itself; the user is shown and can retry.
            if (result != DownloadResult.OK) {
                return if (result == DownloadResult.OFFLINE) Result.retry() else Result.success()
            }
        }
        activity.scanned(null)
        val outcome = scanner.run()
        activity.scanned(outcome)
        return if (outcome == ScanOutcome.WAITING || outcome == ScanOutcome.PAUSED) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "face-scan"

        fun enqueue(context: Context) {
            val manager = WorkManager.getInstance(context)
            val queued = manager.getWorkInfosForUniqueWork(NAME)
            queued.addListener(
                {
                    faceScanPolicy(queued.get().map { it.state to it.runAttemptCount })?.let { policy ->
                        manager.enqueueUniqueWork(NAME, policy, OneTimeWorkRequestBuilder<FaceScanWorker>().build())
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}

/** How to add a run to what is [queued] (state and attempts so far); null if one is already coming. */
internal fun faceScanPolicy(queued: List<Pair<WorkInfo.State, Int>>): ExistingWorkPolicy? {
    val running = queued.any { it.first == WorkInfo.State.RUNNING }
    val waiting = queued.filter { it.first == WorkInfo.State.ENQUEUED || it.first == WorkInfo.State.BLOCKED }
    return when {
        // A run waiting to retry would hold everything behind it, so start afresh.
        !running && waiting.any { it.second > 0 } -> ExistingWorkPolicy.REPLACE
        waiting.isNotEmpty() -> null
        else -> ExistingWorkPolicy.APPEND_OR_REPLACE
    }
}
