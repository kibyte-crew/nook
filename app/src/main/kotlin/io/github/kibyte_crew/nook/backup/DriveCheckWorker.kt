package io.github.kibyte_crew.nook.backup

import android.app.ActivityManager
import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.data.drive.DriveAccess
import java.util.concurrent.TimeUnit

/**
 * Tries Drive while Nook is closed, to show whether access can be renewed without a screen. A
 * backup that runs in the background depends on that.
 */
@HiltWorker
class DriveCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val access: DriveAccess
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        // With Nook on screen it would prove nothing.
        if (process.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
            access.check(closed = true)
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC = "drive-check"
        private const val FIRST = "drive-check-first"

        /** A token lasts about an hour, so only a later check shows it being renewed. */
        private const val FIRST_AFTER_MINUTES = 75L
        private const val EVERY_HOURS = 6L

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniqueWork(
                FIRST,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<DriveCheckWorker>()
                    .setInitialDelay(FIRST_AFTER_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(online)
                    .build()
            )
            work.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<DriveCheckWorker>(EVERY_HOURS, TimeUnit.HOURS)
                    .setInitialDelay(EVERY_HOURS, TimeUnit.HOURS)
                    .setConstraints(online)
                    .build()
            )
        }

        fun cancel(context: Context) {
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork(FIRST)
            work.cancelUniqueWork(PERIODIC)
        }
    }
}
