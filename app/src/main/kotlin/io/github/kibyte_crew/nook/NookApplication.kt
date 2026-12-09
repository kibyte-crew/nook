package io.github.kibyte_crew.nook

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.kibyte_crew.nook.backup.BackupWorker
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.BackupFrequency
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.ProcessingRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.BackupRepository
import io.github.kibyte_crew.nook.disguise.Disguise
import io.github.kibyte_crew.nook.disguise.shouldSwapIcon
import io.github.kibyte_crew.nook.processing.ProcessingWorker
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltAndroidApp
class NookApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var processing: ProcessingRepository

    @Inject lateinit var backup: BackupRepository

    @Inject lateinit var appLock: AppLock

    @Inject lateinit var vaultSpace: VaultSpace

    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var lockSetup: LockSetupRepository

    @Inject lateinit var vaultFiles: VaultFiles

    @Inject lateinit var clock: Clock

    @Inject lateinit var dispatchers: AppDispatchers

    private val appScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        registerAutoLock()
        Disguise.syncShareTarget(this)
        appScope.launch { Disguise.repairLauncher(this@NookApplication, settings.settings.first().accent) }
        appScope.launch { settings.settings.collect { appLock.lockDelayMs = it.autoLockDelay.millis } }
        appScope.launch { lockSetup.setup.collect { appLock.setRequired(it.required) } }
        // Startup cleanup: stale staging,
        // leftover share-inbox batches and expired share copies.
        val startedAt = clock.nowMillis()
        appScope.launch {
            vaultFiles.cleanupStaging(startedAt)
            vaultFiles.cleanupShareDir(startedAt)
        }
        // Covers every way photos get queued, and the battery rising far enough to compress them.
        ProcessingWorker.schedulePeriodicCheck(this)
        appScope.launch {
            combine(processing.observeUnprocessedCount(), processing.observeBatteryAllows()) { count, allowed ->
                count > 0 && allowed
            }
                .distinctUntilChanged()
                .filter { it }
                .collect { ProcessingWorker.enqueue(this@NookApplication) }
        }
        // Brings Drive up to date shortly after anything it holds changes, or keeps the schedule.
        appScope.launch {
            val setup = settings.settings.distinctUntilChangedBy {
                listOf(it.backupAccount, it.backupEnabled, it.backupOverMobileData, it.backupFrequency)
            }
            combine(setup, backup.observeChanges()) { now, _ -> now }
                .debounce(SETTLE_MS)
                .collect { keepBackedUp(it) }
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
                    if (started++ == 0) {
                        appLock.onAppForegrounded()
                        // Videos can only start compressing while Nook is in front.
                        ProcessingWorker.enqueue(this@NookApplication)
                    }
                }

                override fun onActivityStopped(activity: Activity) {
                    // A rotation stops and restarts the activity without the user leaving.
                    if (--started == 0 && !activity.isChangingConfigurations) {
                        // A locked album is asked for again, unless Nook opened what is now in front.
                        if (!appLock.inExternalFlow) vaultSpace.closeAlbums()
                        appLock.onAppBackgrounded()
                        // The icon follows the accent, but changing it restarts the app, so it waits for this.
                        if (shouldSwapIcon(started, appLock.inExternalFlow)) {
                            appScope.launch {
                                val accent = settings.settings.first().accent
                                // Back in front, or off to another app, by the time the setting was read.
                                if (shouldSwapIcon(started, appLock.inExternalFlow)) {
                                    Disguise.showAccentIcon(this@NookApplication, accent)
                                }
                            }
                        }
                    }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                // Covers a return before the activity stopped, which has no onStart.
                override fun onActivityResumed(activity: Activity) = appLock.onAppForegrounded()

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            }
        )
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_OFF) {
                        vaultSpace.closeAlbums()
                        appLock.onScreenOff()
                    }
                }
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private suspend fun keepBackedUp(now: NookSettings) {
        when {
            now.backupAccount == null -> Unit
            now.backupEnabled && now.backupFrequency != BackupFrequency.AUTOMATIC ->
                BackupWorker.schedule(this, now)
            // With backup off there is no schedule, and deleting from Drive shouldn't wait.
            now.backupEnabled || backup.hasRemovals() -> BackupWorker.enqueue(this, now)
        }
    }
}

/** Long enough for a burst of changes to finish. */
private const val SETTLE_MS = 5_000L
