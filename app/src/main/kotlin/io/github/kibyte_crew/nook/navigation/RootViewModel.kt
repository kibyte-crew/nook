package io.github.kibyte_crew.nook.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.PinManager
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

sealed interface RootState {
    data object Loading : RootState

    data object Onboarding : RootState

    data class Vault(val locked: Boolean) : RootState
}

@HiltViewModel
class RootViewModel @Inject constructor(pinManager: PinManager, appLock: AppLock) : ViewModel() {
    val state: StateFlow<RootState> = combine(pinManager.isPinSet, appLock.isLocked) { pinSet, locked ->
        if (!pinSet) RootState.Onboarding else RootState.Vault(locked)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)
}
