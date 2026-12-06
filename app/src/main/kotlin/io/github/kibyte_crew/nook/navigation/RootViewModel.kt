package io.github.kibyte_crew.nook.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.AppIcon
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface RootState {
    data object Loading : RootState

    data object Onboarding : RootState

    data class Vault(val locked: Boolean, val decoy: Boolean, val replaced: Boolean = false) : RootState
}

@HiltViewModel
class RootViewModel @Inject constructor(
    lockSetup: LockSetupRepository,
    appLock: AppLock,
    space: VaultSpace,
    settings: SettingsRepository
) : ViewModel() {
    val appIcon: StateFlow<AppIcon> = settings.settings.map { it.appIcon }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppIcon.PLUM)

    val state: StateFlow<RootState> = combine(
        lockSetup.setup,
        appLock.isLocked,
        space.decoy,
        settings.settings.map { it.phoneReplaced }.distinctUntilChanged()
    ) { setup, locked, decoy, replaced ->
        if (!setup.onboarded) {
            RootState.Onboarding
        } else {
            RootState.Vault(locked && setup.required, decoy, replaced && !decoy)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)
}
