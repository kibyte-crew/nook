package io.github.kibyte_crew.nook.ui.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.export.ExportRunner
import io.github.kibyte_crew.nook.data.export.ExportState
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Keeps Nook running while an export is written, with a notification that shows counts only. */
@AndroidEntryPoint
class ExportService : Service() {
    @Inject lateinit var runner: ExportRunner

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                getString(R.string.notification_channel_export),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        startForeground(NOTIFICATION_ID, notification(0, 0, true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (watching == null) {
            watching = scope.launch {
                runner.state.collect { state ->
                    when (state) {
                        is ExportState.Running ->
                            manager.notify(NOTIFICATION_ID, notification(state.done, state.total, state.total == 0))
                        else -> {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            if (state is ExportState.Done) manager.notify(DONE_ID, finished())
                            stopSelf()
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(done: Int, total: Int, indeterminate: Boolean): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(getString(R.string.export_notification, done, total))
            .setProgress(total, done, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    private fun finished(): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setVisibility(NotificationCompat.VISIBILITY_SECRET)
        .setContentTitle(getString(R.string.export_finished))
        .setAutoCancel(true)
        .build()

    private companion object {
        const val CHANNEL = "export"
        const val NOTIFICATION_ID = 4101
        const val DONE_ID = 4102
    }
}
