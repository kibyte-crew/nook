package io.github.kibyte_crew.nook

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.core.content.ContextCompat
import dagger.hilt.android.HiltAndroidApp
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class NookApplication : Application() {
    @Inject lateinit var appLock: AppLock

    @Inject lateinit var vaultFiles: VaultFiles

    @Inject lateinit var clock: Clock

    @Inject lateinit var dispatchers: AppDispatchers

    private val appScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }

    override fun onCreate() {
        super.onCreate()
        registerAutoLock()
        // Startup cleanup: stale staging,
        // leftover share-inbox batches and expired share copies.
        val startedAt = clock.nowMillis()
        appScope.launch {
            vaultFiles.cleanupStaging(startedAt)
            vaultFiles.cleanupShareDir(startedAt)
        }
    }

    /**
     * Lock as soon as no activity is visible, or the screen turns off. ProcessLifecycleOwner is not
     * used: it reports the background late, so a quick return from the launcher skipped the lock.
     * Activities also lock in onUserLeaveHint, for a return before they have even stopped.
     */
    private fun registerAutoLock() {
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                private var started = 0

                override fun onActivityStarted(activity: Activity) {
                    if (started++ == 0) appLock.onAppForegrounded()
                }

                override fun onActivityStopped(activity: Activity) {
                    // A rotation stops and restarts the activity without the user leaving.
                    if (--started == 0 && !activity.isChangingConfigurations) appLock.onAppBackgrounded()
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            }
        )
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_OFF) appLock.onScreenOff()
                }
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}
