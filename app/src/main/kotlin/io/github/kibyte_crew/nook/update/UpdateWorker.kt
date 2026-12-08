package io.github.kibyte_crew.nook.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.update.UpdateChecker
import io.github.kibyte_crew.nook.data.update.UpdateResult
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Once a day, while the user has asked for it, looks for a newer release and says so in a
 * notification. It never downloads or installs anything: the notification opens the release page.
 */
@HiltWorker
class UpdateWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val checker: UpdateChecker,
    private val settings: SettingsRepository
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val current = settings.settings.first()
        if (!current.updateCheckEnabled) return Result.success()
        val found = checker.check() as? UpdateResult.Available ?: return Result.success()
        // Each version is announced once, however many days it stays the newest.
        if (found.version != current.notifiedUpdate && announce(found)) {
            settings.setNotifiedUpdate(found.version)
        }
        return Result.success()
    }

    private fun announce(update: UpdateResult.Available): Boolean {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed || !update.page.startsWith("https://")) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.notification_channel_updates),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(Intent.ACTION_VIEW, Uri.parse(update.page)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // Nothing that says what the app is: notifications can be read over a locked screen.
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(context.getString(R.string.update_notification, update.version))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    companion object {
        private const val PERIODIC = "update-check"
        private const val CHANNEL = "updates"
        private const val NOTIFICATION_ID = 4201

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        }
    }
}
