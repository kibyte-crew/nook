package io.github.kibyte_crew.nook.processing

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.data.repository.VideoStatus
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Background upkeep: empties expired Trash and compresses what is queued.
 * Photos run as plain background work. Videos take long enough to need
 * a foreground service with a notification, which Android only allows to start while Nook is in
 * use; otherwise they wait until it next is.
 */
@HiltWorker
class ProcessingWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val processing: ProcessingRepository,
    private val trash: TrashRepository,
    private val settings: SettingsRepository,
    private val vaultFiles: VaultFiles,
    private val clock: Clock
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = coroutineScope {
        // This runs whenever Nook is opened and every half hour, which is often enough for Trash.
        trash.purgeExpired(settings.settings.first().trashDays)
        // Copies handed to other apps don't stay long.
        vaultFiles.cleanupShareDir(clock.nowMillis())
        var foreground = false
        val updates = launch {
            processing.observeVideoStatus()
                .filterNotNull()
                .distinctUntilChangedBy { Triple(it.index, it.total, (it.fraction * 100).toInt()) }
                .collect { if (foreground) showForeground(it) }
        }
        processing.processPending {
            foreground = showForeground(null)
            foreground
        }
        updates.cancel()
        Result.success()
    }

    private suspend fun showForeground(status: VideoStatus?): Boolean = try {
        setForeground(foregroundInfo(status))
        true
    } catch (_: IllegalStateException) {
        // Nook isn't in front, so Android won't allow it.
        false
    }

    private fun foregroundInfo(status: VideoStatus?): ForegroundInfo {
        val percent = ((status?.fraction ?: 0f) * 100).toInt()
        val title = if (status != null && status.total > 1) {
            applicationContext.getString(R.string.notification_compressing_of, status.index, status.total)
        } else {
            applicationContext.getString(R.string.notification_compressing)
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val name = applicationContext.getString(R.string.notification_channel_compression)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW))
        // Nothing about the video itself: notifications can be read over a locked screen.
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(title)
            .setProgress(100, percent, percent == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                applicationContext.getString(R.string.action_cancel),
                WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
            )
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }
        return ForegroundInfo(NOTIFICATION_ID, notification, type)
    }

    companion object {
        private const val NAME = "photo-compression"
        private const val CHECK_NAME = "photo-compression-check"
        private const val CHECK_MINUTES = 30L
        private const val CHANNEL = "compression"
        private const val NOTIFICATION_ID = 1

        fun enqueue(context: Context) {
            val manager = WorkManager.getInstance(context)
            val queued = manager.getWorkInfosForUniqueWork(NAME)
            queued.addListener(
                {
                    // An interrupted run waits ever longer before retrying, and anything appended
                    // waits behind it. Start afresh then, so opening Nook really does resume.
                    val states = queued.get()
                    val stuck = states.none { it.state == WorkInfo.State.RUNNING } &&
                        states.any { it.state == WorkInfo.State.ENQUEUED && it.runAttemptCount > 0 }
                    manager.enqueueUniqueWork(
                        NAME,
                        // Appending means items queued while a run is finishing aren't missed.
                        if (stuck) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE,
                        OneTimeWorkRequestBuilder<ProcessingWorker>().build()
                    )
                },
                ContextCompat.getMainExecutor(context)
            )
        }

        /** Picks up items that were waiting for the battery while Nook was closed. */
        fun schedulePeriodicCheck(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                CHECK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ProcessingWorker>(CHECK_MINUTES, TimeUnit.MINUTES).build()
            )
        }
    }
}
