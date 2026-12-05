package io.github.kibyte_crew.nook.processing

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import java.util.concurrent.TimeUnit

/**
 * Converts queued photos. Plain background work with no notification: it only handles photos,
 * which are quick enough for that.
 */
@HiltWorker
class ProcessingWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val processing: ProcessingRepository
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        processing.processPending()
        return Result.success()
    }

    companion object {
        private const val NAME = "photo-compression"
        private const val CHECK_NAME = "photo-compression-check"
        private const val CHECK_MINUTES = 30L

        fun enqueue(context: Context) {
            // Appending means photos queued while a run is finishing aren't missed.
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<ProcessingWorker>().build()
            )
        }

        /** Picks up photos that were waiting for the battery while Nook was closed. */
        fun schedulePeriodicCheck(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                CHECK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ProcessingWorker>(CHECK_MINUTES, TimeUnit.MINUTES).build()
            )
        }
    }
}
