package io.github.kibyte_crew.nook.ui.restore

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.backup.DriveCheckWorker
import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.auth.DriveGrant
import io.github.kibyte_crew.nook.data.drive.DriveAccess
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.sync.FoundBackup
import io.github.kibyte_crew.nook.data.sync.RestoreFailure
import io.github.kibyte_crew.nook.data.sync.RestoreReport
import io.github.kibyte_crew.nook.data.sync.RestoreRepository
import io.github.kibyte_crew.nook.ui.backup.AccountChoice
import io.github.kibyte_crew.nook.ui.backup.GoogleAccountChooser
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface RestoreStep {
    /** Not connected yet, or the last try ended with [error]. */
    data class Start(val error: Int? = null) : RestoreStep

    data object Looking : RestoreStep

    data class Found(val backup: FoundBackup, val email: String) : RestoreStep

    data class Restoring(val progress: Float) : RestoreStep

    data class Done(val report: RestoreReport) : RestoreStep
}

@HiltViewModel
class RestoreViewModel @Inject constructor(
    private val chooser: GoogleAccountChooser,
    private val auth: DriveAuth,
    private val restore: RestoreRepository,
    private val access: DriveAccess,
    @ApplicationContext private val context: Context,
    private val appLock: AppLock,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val _step = MutableStateFlow<RestoreStep>(RestoreStep.Start())
    val step = _step.asStateFlow()

    /** Google's own consent screen, waiting to be shown. */
    private val _consent = MutableStateFlow<PendingIntent?>(null)
    val consent = _consent.asStateFlow()

    fun connect(activity: Activity) {
        if (_step.value == RestoreStep.Looking) return
        _step.value = RestoreStep.Looking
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

    fun consentShown() = _consent.update { null }

    fun onConsent(data: Intent?) {
        val email = saved.get<String>(PENDING)
        if (email == null) {
            stop(null)
        } else {
            viewModelScope.launch { proceed(email, auth.resultOfConsent(data), asked = true) }
        }
    }

    private suspend fun proceed(email: String, grant: DriveGrant, asked: Boolean = false) {
        when (grant) {
            is DriveGrant.NeedsConsent -> if (asked) stop(R.string.backup_failed) else _consent.value = grant.consent
            is DriveGrant.Failed -> stop(if (grant.offline) R.string.backup_offline else R.string.backup_failed)
            is DriveGrant.Granted -> {
                appLock.endExternalFlow()
                _step.value = RestoreStep.Looking
                _step.value = try {
                    RestoreStep.Found(restore.look(email), email)
                } catch (e: RestoreFailure) {
                    RestoreStep.Start(message(e.why))
                }
            }
        }
    }

    fun restoreNow(email: String) {
        if (_step.value is RestoreStep.Restoring) return
        _step.value = RestoreStep.Restoring(0f)
        viewModelScope.launch {
            _step.value = try {
                restore.restore(email) { _step.value = RestoreStep.Restoring(it) }.also {
                    access.check()
                    DriveCheckWorker.schedule(context)
                }.let { RestoreStep.Done(it) }
            } catch (e: RestoreFailure) {
                RestoreStep.Start(message(e.why))
            }
        }
    }

    private fun stop(error: Int?) {
        appLock.endExternalFlow()
        saved.remove<String>(PENDING)
        _step.value = RestoreStep.Start(error)
    }

    private fun message(why: RestoreFailure.Why) = when (why) {
        RestoreFailure.Why.OFFLINE -> R.string.restore_offline
        RestoreFailure.Why.SIGN_IN -> R.string.backup_failed
        RestoreFailure.Why.NOTHING_FOUND -> R.string.restore_nothing
        RestoreFailure.Why.NEWER_APP -> R.string.restore_newer
        RestoreFailure.Why.DAMAGED -> R.string.restore_damaged
        RestoreFailure.Why.NOT_EMPTY -> R.string.restore_not_empty
        RestoreFailure.Why.OTHER -> R.string.restore_failed
    }

    private companion object {
        const val PENDING = "pendingAccount"
    }
}
