package io.github.kibyte_crew.nook.ui.backup

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.backup.BackupWorker
import io.github.kibyte_crew.nook.backup.DriveCheckWorker
import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.datastore.BackupFrequency
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveAccess
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.sync.BackupCounts
import io.github.kibyte_crew.nook.data.sync.BackupRepository
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is being waited for, so that the button that was pressed can show it. */
enum class BackupTask { CONNECT, CHECK, DISCONNECT, START_OVER }

/** [consent] is Google's own screen, waiting to be shown. */
data class BackupState(
    val task: BackupTask? = null,
    val consent: PendingIntent? = null,
    val error: Int? = null,
    val errorCode: Int? = null
)

/** Connecting and disconnecting the Google account that backups will go to. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val chooser: GoogleAccountChooser,
    private val auth: DriveAuth,
    private val access: DriveAccess,
    private val backup: BackupRepository,
    private val items: ItemRepository,
    private val settings: SettingsRepository,
    private val appLock: AppLock,
    private val logger: Logger,
    private val saved: SavedStateHandle
) : ViewModel() {
    val setup = settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val counts = backup.observeCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupCounts())

    /** The three newest items safe in Drive, for the preview. */
    val newest = backup.observeNewestBackedUp()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun thumbnailFile(id: ItemId): File = items.thumbnailFile(id)

    /** The upload run going on, whether asked for or scheduled. */
    val run = combine(
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(BackupWorker.NAME),
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(BackupWorker.PERIODIC)
    ) { once, periodic -> (once + periodic).firstOrNull { it.state == WorkInfo.State.RUNNING } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setCacheLimit(bytes: Long) {
        viewModelScope.launch { settings.setRemoteCacheMaxBytes(bytes) }
    }

    fun setFrequency(value: BackupFrequency) {
        viewModelScope.launch {
            settings.setBackupFrequency(value)
            if (value != BackupFrequency.AUTOMATIC) BackupWorker.cancelPending(context)
        }
    }

    fun setEnabled(value: Boolean) {
        viewModelScope.launch {
            settings.setBackupProblem(null)
            settings.setBackupEnabled(value)
            if (value) start() else BackupWorker.cancel(context)
        }
    }

    fun setOverMobileData(value: Boolean) {
        viewModelScope.launch {
            settings.setBackupOverMobileData(value)
            if (settings.settings.first().backupEnabled) start()
        }
    }

    fun backUpNow() {
        viewModelScope.launch {
            settings.setBackupProblem(null)
            backup.retryFailed()
            start()
        }
    }

    private suspend fun start() {
        BackupWorker.enqueue(context, settings.settings.first(), replace = true)
    }

    private val _state = MutableStateFlow(BackupState())
    val state = _state.asStateFlow()

    /** [activity] is only used while Google's account chooser is up. */
    fun connect(activity: Activity) {
        if (_state.value.task != null) return
        _state.value = BackupState(task = BackupTask.CONNECT)
        // Google's screens must not lock Nook.
        appLock.beginExternalFlow(ExternalFlow.GOOGLE_SIGN_IN)
        viewModelScope.launch {
            when (val choice = chooser.choose(activity)) {
                is AccountChoice.None -> stop(choice.message)
                is AccountChoice.Chosen -> {
                    saved[PENDING] = choice.email
                    proceed(choice.email, auth.authorize(choice.email))
                }
            }
        }
    }

    fun consentShown() = _state.update { it.copy(consent = null) }

    fun onConsent(data: Intent?) {
        // Kept across a restart of the process while Google's screen was up.
        val email = saved.get<String>(PENDING)
        if (email == null) {
            stop(null)
        } else {
            viewModelScope.launch { proceed(email, auth.resultOfConsent(data), asked = true) }
        }
    }

    private suspend fun proceed(email: String, grant: DriveGrant, asked: Boolean = false) {
        when (grant) {
            is DriveGrant.NeedsConsent ->
                if (asked) stop(R.string.backup_failed) else _state.update { it.copy(consent = grant.consent) }
            is DriveGrant.Failed -> stop(
                if (grant.offline) R.string.backup_offline else R.string.backup_failed,
                grant.code
            )
            is DriveGrant.Granted -> {
                backup.adoptAccount(email)
                settings.setBackupAccount(email)
                access.check()
                DriveCheckWorker.schedule(context)
                stop(null)
            }
        }
    }

    private fun stop(error: Int?, code: Int? = null) {
        appLock.endExternalFlow()
        saved.remove<String>(PENDING)
        _state.value = BackupState(error = error, errorCode = code)
    }

    /** Deletes the other install's backup in Drive and begins a new one from this vault. */
    fun startOver() {
        if (_state.value.task != null) return
        _state.value = BackupState(task = BackupTask.START_OVER)
        viewModelScope.launch {
            val result = backup.startOver()
            if (result == BackupRepository.StartOver.DONE) {
                access.check()
                setEnabled(true)
            }
            _state.value = BackupState(
                error = when (result) {
                    BackupRepository.StartOver.DONE -> null
                    BackupRepository.StartOver.NEEDS_SIGN_IN -> R.string.backup_check_sign_in
                    BackupRepository.StartOver.OFFLINE -> R.string.backup_offline
                    BackupRepository.StartOver.FAILED -> R.string.backup_failed
                }
            )
        }
    }

    fun check() {
        if (_state.value.task != null) return
        _state.value = BackupState(task = BackupTask.CHECK)
        viewModelScope.launch {
            access.check()
            _state.value = BackupState()
        }
    }

    fun disconnect() {
        _state.value = BackupState(task = BackupTask.DISCONNECT)
        DriveCheckWorker.cancel(context)
        BackupWorker.cancel(context)
        viewModelScope.launch {
            settings.settings.first().backupAccount?.let { auth.revoke(it) }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: ClearCredentialException) {
                logger.w(TAG, "Couldn't clear the sign-in state", e)
            }
            settings.setBackupAccount(null)
            _state.value = BackupState()
        }
    }

    private companion object {
        const val TAG = "NookDrive"
        const val PENDING = "pendingAccount"
    }
}
