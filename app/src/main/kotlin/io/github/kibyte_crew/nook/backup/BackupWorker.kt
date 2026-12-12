package io.github.kibyte_crew.nook.backup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.BackupFrequency
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.sync.BackupRepository
import io.github.kibyte_crew.nook.data.sync.BackupRun
import java.util.concurrent.TimeUnit

/**
 * Uploads what is waiting. With Nook in front it shows a notification and can run as long as it
 * likes; otherwise Android allows a few minutes, and the next run carries on where this one stopped.
 */
@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backup: BackupRepository,
    private val space: VaultSpace
) : CoroutineWorker(context, params) {
    private var inForeground = false

    override suspend fun doWork(): Result {
        val result = backup.run { done, left ->
            setProgress(workDataOf(DONE to done, LEFT to left))
            // Not while the decoy vault is open: it has no backup.
            if (!space.decoy.value) showForeground(done, left)
        }
        return if (result == BackupRun.RETRY) Result.retry() else Result.success()
    }

    /**
     * WorkManager is asked once a run, and later counts are posted straight to the notification. Asked
     * again, it can post an earlier run's notification back over this one, leaving the count stuck.
     */
    private suspend fun showForeground(done: Int, left: Int) {
        val notification = notification(done, left)
        if (inForeground) {
            applicationContext.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
            return
        }
        try {
            setForeground(
                ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            )
            inForeground = true
        } catch (_: IllegalStateException) {
            // Nook isn't in front, so Android won't allow it. The upload carries on without.
        }
    }

    private fun notification(done: Int, left: Int): Notification {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val name = applicationContext.getString(R.string.notification_channel_backup)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW))
        // Counts only: notifications can be read over a locked screen.
        return NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(applicationContext.getString(R.string.notification_backing_up, done + 1, done + left))
            .setProgress(done + left, done, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                applicationContext.getString(R.string.action_cancel),
                WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
            )
            .build()
    }

    companion object {
        const val NAME = "backup"
        const val DONE = "done"
        const val LEFT = "left"
        const val PERIODIC = "backup-check"
        private const val CATCH_UP_HOURS = 6L
        private const val DAY_HOURS = 24L
        private const val CHANNEL = "backup"
        private const val NOTIFICATION_ID = 2

        private fun constraints(mobileData: Boolean) = Constraints.Builder()
            .setRequiredNetworkType(if (mobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()

        /** Runs as soon as it can. [replace] when the person asked for a run now. */
        fun enqueue(context: Context, settings: NookSettings, replace: Boolean = false) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<BackupWorker>()
                    .setConstraints(constraints(settings.backupOverMobileData))
                    .build()
            )
            schedule(context, settings)
        }

        /**
         * The runs that come round by themselves. On a schedule they are the only ones; when
         * automatic, they catch whatever a run after a change missed.
         */
        fun schedule(context: Context, settings: NookSettings) {
            val hours = when (settings.backupFrequency) {
                BackupFrequency.AUTOMATIC -> CATCH_UP_HOURS
                BackupFrequency.HOURLY -> 1L
                BackupFrequency.DAILY -> DAY_HOURS
            }
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BackupWorker>(hours, TimeUnit.HOURS)
                    .setConstraints(constraints(settings.backupOverMobileData))
                    .build()
            )
        }

        /** Drops a run still waiting to start, which a schedule wouldn't want. */
        fun cancelPending(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }

        fun cancel(context: Context) {
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork(NAME)
            work.cancelUniqueWork(PERIODIC)
        }
    }
}
