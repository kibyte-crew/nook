package io.github.kibyte_crew.nook.ui.lock

import android.app.KeyguardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockoutPolicy
import io.github.kibyte_crew.nook.data.security.PinCheck
import io.github.kibyte_crew.nook.data.security.PinHasher
import io.github.kibyte_crew.nook.data.security.PinManager
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class UnlockStep { DEVICE_AUTH, PIN }

data class UnlockState(
    val step: UnlockStep,
    val deviceSecure: Boolean,
    val entered: String = "",
    val verifying: Boolean = false,
    val wrongAttempts: Int = 0,
    val attemptsBeforeDelay: Int? = null,
    val lockoutRemainingMs: Long = 0,
    val deviceAuthFailed: Boolean = false,
    val keyUnavailable: Boolean = false,
    val showForgotPin: Boolean = false,
    val notBackedUpCount: Int? = null,
    val autoLockDelay: AutoLockDelay = AutoLockDelay.IMMEDIATELY,
    val allowScreenshots: Boolean = false
)

/** Unlock flow: device auth (biometric or screen lock), then always the Nook PIN. */
@HiltViewModel
class UnlockViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val pinManager: PinManager,
    private val appLock: AppLock,
    private val itemRepository: ItemRepository,
    private val config: AppConfig,
    private val settings: SettingsRepository
) : ViewModel() {
    private val deviceSecure = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    // No screen lock: skip step 1 and warn that the phone itself is unprotected.
    private val _state = MutableStateFlow(
        UnlockState(step = if (deviceSecure) UnlockStep.DEVICE_AUTH else UnlockStep.PIN, deviceSecure = deviceSecure)
    )
    val state: StateFlow<UnlockState> = _state.asStateFlow()

    private var countdown: Job? = null

    init {
        viewModelScope.launch { refreshLockout() }
        viewModelScope.launch {
            settings.settings.collect { s ->
                _state.update { it.copy(autoLockDelay = s.autoLockDelay, allowScreenshots = s.allowScreenshots) }
            }
        }
        // This ViewModel outlives an unlock, so every new lock starts again from the first step.
        viewModelScope.launch { appLock.isLocked.collect { locked -> if (locked) restart() } }
    }

    /** Back to the first step: a passed fingerprint check never carries over to a later visit. */
    fun restart() = _state.update {
        if (it.step == UnlockStep.PIN && it.deviceSecure) {
            it.copy(step = UnlockStep.DEVICE_AUTH, entered = "", deviceAuthFailed = false)
        } else {
            it.copy(entered = "")
        }
    }

    fun onDeviceAuthSucceeded() {
        viewModelScope.launch {
            // A testing shortcut. Release builds never read the setting.
            if (config.isDebug && settings.settings.first().debugSkipPin) {
                appLock.unlock()
            } else {
                _state.update { it.copy(step = UnlockStep.PIN, deviceAuthFailed = false) }
            }
        }
    }

    fun onDeviceAuthFailed() = _state.update { it.copy(deviceAuthFailed = true) }

    fun onDigit(d: Char) {
        val s = _state.value
        if (s.step != UnlockStep.PIN || s.verifying || s.lockoutRemainingMs > 0) return
        if (s.entered.length >= PinHasher.PIN_LENGTH) return
        val entered = s.entered + d
        _state.value = s.copy(entered = entered)
        if (entered.length == PinHasher.PIN_LENGTH) verify(entered)
    }

    fun onBackspace() = _state.update { it.copy(entered = it.entered.dropLast(1)) }

    fun showForgotPin(show: Boolean) {
        _state.update { it.copy(showForgotPin = show) }
        if (show) {
            viewModelScope.launch {
                _state.update { it.copy(notBackedUpCount = itemRepository.countNotBackedUp()) }
            }
        }
    }

    private fun verify(pin: String) {
        _state.update { it.copy(verifying = true) }
        viewModelScope.launch {
            when (val result = pinManager.verify(pin)) {
                PinCheck.Correct -> {
                    _state.update { it.copy(entered = "", verifying = false, wrongAttempts = 0) }
                    appLock.unlock()
                }
                is PinCheck.Wrong -> {
                    _state.update {
                        it.copy(
                            entered = "",
                            verifying = false,
                            wrongAttempts = result.failedAttempts,
                            attemptsBeforeDelay = (LockoutPolicy.FREE_ATTEMPTS - result.failedAttempts + 1)
                                .takeIf { left -> left > 0 }
                        )
                    }
                    if (result.lockoutMs > 0) refreshLockout()
                }
                is PinCheck.LockedOut -> {
                    _state.update { it.copy(entered = "", verifying = false) }
                    refreshLockout()
                }
                PinCheck.KeyUnavailable -> _state.update {
                    it.copy(entered = "", verifying = false, keyUnavailable = true)
                }
            }
        }
    }

    /** Live countdown, keypad disabled until it reaches zero. */
    private suspend fun refreshLockout() {
        val remaining = pinManager.lockoutRemainingMs()
        val attempts = pinManager.failedAttempts()
        _state.update { it.copy(lockoutRemainingMs = remaining, wrongAttempts = attempts) }
        if (remaining <= 0) return
        countdown?.cancel()
        countdown = viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                val left = pinManager.lockoutRemainingMs()
                _state.update { it.copy(lockoutRemainingMs = left) }
                if (left <= 0) break
            }
        }
    }

    private companion object {
        const val TICK_MS = 1_000L
    }
}
