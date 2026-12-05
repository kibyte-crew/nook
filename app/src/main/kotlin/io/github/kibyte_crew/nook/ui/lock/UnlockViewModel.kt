package io.github.kibyte_crew.nook.ui.lock

import android.app.KeyguardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockSetup
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.security.LockoutPolicy
import io.github.kibyte_crew.nook.data.security.PinCheck
import io.github.kibyte_crew.nook.data.security.PinHasher
import io.github.kibyte_crew.nook.data.security.PinManager
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** LOADING until it is known which locks are on. */
enum class UnlockStep { LOADING, DEVICE_AUTH, PIN }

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

/** Unlock flow: the fingerprint or screen lock and then the PIN, whichever of them are on. */
@HiltViewModel
class UnlockViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val pinManager: PinManager,
    private val appLock: AppLock,
    private val itemRepository: ItemRepository,
    private val lockSetup: LockSetupRepository,
    private val settings: SettingsRepository,
    private val space: VaultSpace,
    private val clock: Clock
) : ViewModel() {
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    private val _state = MutableStateFlow(
        UnlockState(step = UnlockStep.LOADING, deviceSecure = keyguard.isDeviceSecure)
    )
    val state: StateFlow<UnlockState> = _state.asStateFlow()

    private var setup: LockSetup? = null

    private var countdown: Job? = null

    init {
        viewModelScope.launch { refreshLockout() }
        viewModelScope.launch {
            settings.settings.collect { s ->
                _state.update { it.copy(autoLockDelay = s.autoLockDelay, allowScreenshots = s.allowScreenshots) }
            }
        }
        viewModelScope.launch {
            lockSetup.setup.collect {
                setup = it
                restart()
            }
        }
        // This ViewModel outlives an unlock, so every new lock starts again from the first step.
        viewModelScope.launch { appLock.isLocked.collect { locked -> if (locked) restart() } }
    }

    /** Back to the first step: a passed fingerprint check never carries over to a later visit. */
    fun restart() {
        val current = setup ?: return
        val secure = keyguard.isDeviceSecure
        // Without a screen lock there is nothing to ask for; only the PIN can protect.
        val step = when {
            current.deviceAuth && secure -> UnlockStep.DEVICE_AUTH
            current.pin -> UnlockStep.PIN
            else -> null
        }
        if (step == null) {
            if (current.onboarded) open(decoy = false)
            return
        }
        _state.update { it.copy(step = step, deviceSecure = secure, entered = "", deviceAuthFailed = false) }
    }

    fun onDeviceAuthSucceeded() {
        if (setup?.pin == true) {
            _state.update { it.copy(step = UnlockStep.PIN, deviceAuthFailed = false) }
        } else {
            open(decoy = false)
        }
    }

    /** A finger or face that wasn't recognised; cancelling is not an attempt. */
    fun onDeviceAuthRejected() {
        viewModelScope.launch { settings.recordFailedUnlock(clock.nowMillis()) }
    }

    private fun open(decoy: Boolean) {
        space.enter(decoy)
        appLock.unlock()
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
                PinCheck.Correct, PinCheck.Decoy -> {
                    _state.update { it.copy(entered = "", verifying = false, wrongAttempts = 0) }
                    open(decoy = result == PinCheck.Decoy)
                }
                is PinCheck.Wrong -> {
                    settings.recordFailedUnlock(clock.nowMillis())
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
