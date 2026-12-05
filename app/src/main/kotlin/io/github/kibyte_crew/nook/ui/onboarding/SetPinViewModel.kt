package io.github.kibyte_crew.nook.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.PinHasher
import io.github.kibyte_crew.nook.data.security.PinManager
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetPinState(
    val entered: String = "",
    val first: String? = null,
    val mismatch: Boolean = false,
    val saving: Boolean = false
) {
    val confirming: Boolean get() = first != null
}

/** SetPin + ConfirmPin. The PIN lives only in memory until hashed. */
@HiltViewModel
class SetPinViewModel @Inject constructor(
    private val pinManager: PinManager,
    private val appLock: AppLock
) : ViewModel() {
    private val _state = MutableStateFlow(SetPinState())
    val state: StateFlow<SetPinState> = _state.asStateFlow()

    fun onDigit(d: Char) {
        val s = _state.value
        if (s.saving || s.entered.length >= PinHasher.PIN_LENGTH) return
        val entered = s.entered + d
        _state.value = s.copy(entered = entered, mismatch = false)
        if (entered.length == PinHasher.PIN_LENGTH) complete(entered)
    }

    fun onBackspace() = _state.update { it.copy(entered = it.entered.dropLast(1), mismatch = false) }

    fun restart() {
        _state.value = SetPinState()
    }

    private fun complete(entered: String) {
        val first = _state.value.first
        when {
            first == null -> _state.value = SetPinState(first = entered)
            first != entered -> _state.value = SetPinState(mismatch = true)
            else -> {
                _state.update { it.copy(saving = true) }
                viewModelScope.launch {
                    pinManager.setPin(entered)
                    appLock.unlock()
                }
            }
        }
    }
}
