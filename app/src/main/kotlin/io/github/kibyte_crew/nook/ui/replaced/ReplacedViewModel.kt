package io.github.kibyte_crew.nook.ui.replaced

import android.app.ActivityManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.auth.DriveAuth
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class ReplacedViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val auth: DriveAuth
) : ViewModel() {
    private val _resetting = MutableStateFlow(false)
    val resetting: StateFlow<Boolean> = _resetting.asStateFlow()

    /**
     * Erases everything Nook keeps on this phone, as Clear data would. Drive is left alone: the
     * backup there now belongs to the other phone.
     */
    fun reset() {
        if (_resetting.value) return
        _resetting.value = true
        viewModelScope.launch {
            WorkManager.getInstance(context).cancelAllWork()
            settings.settings.first().backupAccount?.let { auth.revoke(it) }
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData()
        }
    }
}
