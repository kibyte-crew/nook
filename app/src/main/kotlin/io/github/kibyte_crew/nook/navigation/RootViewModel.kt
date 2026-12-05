package io.github.kibyte_crew.nook.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

sealed interface RootState {
    data object Loading : RootState

    data object Onboarding : RootState

    data class Vault(val locked: Boolean, val decoy: Boolean) : RootState
}

@HiltViewModel
class RootViewModel @Inject constructor(lockSetup: LockSetupRepository, appLock: AppLock, space: VaultSpace) :
    ViewModel() {
    val state: StateFlow<RootState> = combine(lockSetup.setup, appLock.isLocked, space.decoy) { setup, locked, decoy ->
        if (!setup.onboarded) RootState.Onboarding else RootState.Vault(locked && setup.required, decoy)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)
}
