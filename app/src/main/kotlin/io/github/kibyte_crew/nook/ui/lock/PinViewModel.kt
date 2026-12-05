package io.github.kibyte_crew.nook.ui.lock

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.PinCheck
import io.github.kibyte_crew.nook.data.security.PinHasher
import io.github.kibyte_crew.nook.data.security.PinManager
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PinTask { SET, CHANGE, REMOVE, SET_SECOND }

enum class PinStage { CURRENT, NEW, CONFIRM }

enum class PinProblem { NONE, WRONG, MISMATCH, TAKEN, WAIT, UNAVAILABLE }

data class PinState(
    val task: PinTask,
    val stage: PinStage,
    val entered: String = "",
    val problem: PinProblem = PinProblem.NONE,
    val waitSeconds: Int = 0,
    val busy: Boolean = false,
    val done: Boolean = false
)

/** Setting, changing and removing the PIN. Digits live only in memory until hashed. */
@HiltViewModel
class PinViewModel @Inject constructor(
    private val pins: PinManager,
    private val appLock: AppLock,
    private val settings: SettingsRepository,
    private val space: VaultSpace,
    savedState: SavedStateHandle
) : ViewModel() {
    private val task = PinTask.valueOf(savedState.get<String>("task") ?: PinTask.SET.name)
    private val firstStage =
        if (task == PinTask.SET || task == PinTask.SET_SECOND) PinStage.NEW else PinStage.CURRENT
    private var chosen: String? = null

    private val _state = MutableStateFlow(PinState(task, firstStage))
    val state: StateFlow<PinState> = _state.asStateFlow()

    fun onDigit(d: Char) {
        val s = _state.value
        if (s.busy || s.done || s.entered.length >= PinHasher.PIN_LENGTH) return
        val entered = s.entered + d
        _state.value = s.copy(entered = entered, problem = PinProblem.NONE)
        if (entered.length < PinHasher.PIN_LENGTH) return
        when (s.stage) {
            PinStage.CURRENT -> checkCurrent(entered)
            PinStage.NEW -> {
                chosen = entered
                _state.value = PinState(task, PinStage.CONFIRM)
            }
            PinStage.CONFIRM -> if (entered == chosen) {
                save(entered)
            } else {
                _state.value = PinState(task, PinStage.NEW, problem = PinProblem.MISMATCH)
            }
        }
    }

    fun onBackspace() = _state.update { it.copy(entered = it.entered.dropLast(1), problem = PinProblem.NONE) }

    /** False at the first step, where going back leaves the screen. */
    fun stepBack(): Boolean {
        if (_state.value.stage != PinStage.CONFIRM) return false
        _state.value = PinState(task, PinStage.NEW)
        return true
    }

    private fun checkCurrent(entered: String) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            // In the decoy vault, "your PIN" is the one that opened it.
            val own = if (space.decoy.value) PinCheck.Decoy else PinCheck.Correct
            val problem = when (val result = pins.verify(entered)) {
                own -> null
                PinCheck.Correct, PinCheck.Decoy -> PinProblem.WRONG to 0L
                is PinCheck.Wrong -> PinProblem.WRONG to result.lockoutMs
                is PinCheck.LockedOut -> PinProblem.WAIT to result.remainingMs
                PinCheck.KeyUnavailable -> PinProblem.UNAVAILABLE to 0L
            }
            if (problem != null) {
                val seconds = ((problem.second + 999) / 1000).toInt()
                val shown = if (seconds > 0) PinProblem.WAIT else problem.first
                _state.value = PinState(task, PinStage.CURRENT, problem = shown, waitSeconds = seconds)
            } else if (task == PinTask.REMOVE) {
                pins.clearPin()
                _state.update { it.copy(done = true) }
            } else {
                _state.value = PinState(task, PinStage.NEW)
            }
        }
    }

    private fun save(pin: String) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            // Setting a lock must not throw the person out of what they are doing.
            appLock.unlock()
            val second = task == PinTask.SET_SECOND || space.decoy.value
            val saved = if (second) pins.setDecoyPin(pin) else pins.setPin(pin)
            if (!saved) {
                _state.value = PinState(task, PinStage.NEW, problem = PinProblem.TAKEN)
                return@launch
            }
            val s = settings.settings.first()
            // A first lock that never locks would protect nothing until Nook restarts.
            if (task == PinTask.SET && s.onboarded && s.autoLockDelay == AutoLockDelay.NEVER) {
                settings.setAutoLockDelay(AutoLockDelay.IMMEDIATELY)
            }
            _state.update { it.copy(done = true) }
        }
    }
}
