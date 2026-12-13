package io.github.kibyte_crew.nook.lend

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.repository.LentState
import io.github.kibyte_crew.nook.disguise.Disguise
import io.github.kibyte_crew.nook.ui.designsystem.color

/** The countdown while copies are lent. */
internal object LendNotification {
    private const val CHANNEL = "lent"
    private const val ID = 4201

    /** With [redrawOnly], a countdown that has been swiped away is left alone. */
    fun show(context: Context, state: LentState?, accent: AccentColor, now: Long, redrawOnly: Boolean = false) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Android heads a notification with the app's real name, which a disguise must not show.
        if (state == null || Disguise.current(context) != Disguise.NOOK || !allowed(context)) {
            manager.cancel(ID)
            return
        }
        if (redrawOnly && manager.activeNotifications.none { it.id == ID }) return
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.notification_channel_lent),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { setSound(null, null) }
        manager.createNotificationChannel(channel)
        val title = context.resources.getQuantityString(R.plurals.lent_count, state.count, state.count)
        val left = (state.expiresAtMillis - now).coerceAtLeast(0)
        // No thumbnail or name: notifications are read over shoulders.
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views(context, R.layout.notification_lent_small, title, left, accent))
            .setCustomBigContentView(views(context, R.layout.notification_lent, title, left, accent))
            .setShowWhen(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .addAction(0, context.getString(R.string.lent_remove), action(context, LendActionReceiver.REMOVE))
            .addAction(0, context.getString(R.string.lent_extend), action(context, LendActionReceiver.EXTEND))
            .build()
        manager.notify(ID, notification)
    }

    private fun views(context: Context, layout: Int, title: String, left: Long, accent: AccentColor) =
        RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.lent_title, title)
            setChronometerCountDown(R.id.lent_timer, true)
            setChronometer(R.id.lent_timer, SystemClock.elapsedRealtime() + left, null, true)
            setProgressBar(R.id.lent_bar, BAR_MAX, barLevel(left), false)
            val color = accent.color.toArgb()
            // Bright accents can't be read on a light shade, so only a dark one gets coloured digits.
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            if (night == Configuration.UI_MODE_NIGHT_YES) setTextColor(R.id.lent_timer, color)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setColorStateList(R.id.lent_bar, "setProgressTintList", ColorStateList.valueOf(color))
            }
        }

    private fun allowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun action(context: Context, name: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, LendActionReceiver::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
