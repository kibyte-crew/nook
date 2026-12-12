package io.github.kibyte_crew.nook.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The first-run choices. Each is saved as it is made; [finish] ends onboarding. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val lockSetup: LockSetupRepository,
    private val appLock: AppLock
) : ViewModel() {
    val preferences = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, NookSettings())

    val locks = lockSetup.setup.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAccent(value: AccentColor) {
        viewModelScope.launch { settings.setAccent(value) }
    }

    fun setQuality(value: MediaQuality) {
        viewModelScope.launch { settings.setDefaultQuality(value) }
    }

    fun setDeviceAuthLock(value: Boolean) {
        viewModelScope.launch { settings.setDeviceAuthLock(value) }
    }

    fun onDeviceAuthAsking() = appLock.beginExternalFlow(ExternalFlow.DEVICE_AUTH)

    fun onDeviceAuthAnswered() = appLock.endExternalFlow()

    fun finish() {
        viewModelScope.launch {
            appLock.unlock()
            val locked = lockSetup.setup.first().required
            settings.completeOnboarding(if (locked) AutoLockDelay.IMMEDIATELY else AutoLockDelay.NEVER)
        }
    }
}
