package io.github.kibyte_crew.nook.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AppFont
import io.github.kibyte_crew.nook.data.datastore.AppIcon
import io.github.kibyte_crew.nook.data.datastore.AppTheme
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.repository.GalleryViewRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.Savings
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.security.LockSetupRepository
import io.github.kibyte_crew.nook.data.security.PinManager
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.sync.FreeUpSpace
import io.github.kibyte_crew.nook.data.sync.Freeable
import io.github.kibyte_crew.nook.data.sync.Freed
import io.github.kibyte_crew.nook.data.update.UpdateChecker
import io.github.kibyte_crew.nook.data.update.UpdateResult
import io.github.kibyte_crew.nook.ui.designsystem.look
import io.github.kibyte_crew.nook.update.UpdateWorker
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShorterTrash(val days: Int, val count: Int)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val config: AppConfig,
    private val settings: SettingsRepository,
    private val galleryView: GalleryViewRepository,
    private val trashRepository: TrashRepository,
    private val appLock: AppLock,
    space: VaultSpace,
    private val pins: PinManager,
    lockSetup: LockSetupRepository,
    itemRepository: ItemRepository,
    private val freeUp: FreeUpSpace,
    private val updates: UpdateChecker
) : ViewModel() {
    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    val notifyUpdates = settings.settings.map { it.updateCheckEnabled }

    /** Turning it on starts the daily look for a new version; off stops it. Off until chosen. */
    fun setNotifyUpdates(value: Boolean) {
        if (value) UpdateWorker.schedule(context) else UpdateWorker.cancel(context)
        viewModelScope.launch { settings.setUpdateCheckEnabled(value) }
    }

    fun onPermissionAsking() = appLock.beginExternalFlow(ExternalFlow.PERMISSION_REQUEST)

    fun onPermissionAnswered() = appLock.endExternalFlow()

    /** The button in About: a check made only when the user taps. */
    fun checkForUpdate() {
        if (_update.value == UpdateState.Checking) return
        _update.value = UpdateState.Checking
        viewModelScope.launch {
            _update.value = when (val result = updates.check()) {
                UpdateResult.UpToDate -> UpdateState.UpToDate
                UpdateResult.Failed -> UpdateState.Failed
                is UpdateResult.Available -> UpdateState.Available(result.version, result.page)
            }
        }
    }

    val photoCount = itemRepository.observeActiveCount(GalleryFilter.PHOTOS)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val videoCount = itemRepository.observeActiveCount(GalleryFilter.VIDEOS)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val mediaBytes = itemRepository.observeLocalMediaBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val allowScreenshots = settings.settings.map { it.allowScreenshots }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val censorThumbnails = settings.settings.map { it.censorThumbnails }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** The decoy vault's Settings leave out everything that belongs to the real one. */
    val decoy = space.decoy

    val secondPin = pins.isDecoySet.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun removeSecondPin() {
        viewModelScope.launch { pins.clearDecoyPin() }
    }

    val freeable = freeUp.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Freeable(0, 0))

    private val _freed = MutableStateFlow<FreeUpState>(FreeUpState.Idle)
    val freed = _freed.asStateFlow()

    fun freeUpSpace() {
        if (_freed.value == FreeUpState.Working) return
        _freed.value = FreeUpState.Working
        viewModelScope.launch {
            _freed.value = when (val result = freeUp.run()) {
                is Freed.Done -> FreeUpState.Done(result.bytes)
                is Freed.Failed -> FreeUpState.Failed(result.why)
            }
        }
    }

    val appIcon = settings.settings.map { it.appIcon }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppIcon.PLUM)

    fun setAppIcon(value: AppIcon) {
        viewModelScope.launch { settings.setAppIcon(value) }
    }

    val backupAccount = settings.settings.map { it.backupAccount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Which locks are on; null until known. */
    val locks = lockSetup.setup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDeviceAuthLock(value: Boolean) {
        viewModelScope.launch {
            // Turning a lock on must not throw the person out of Settings.
            appLock.unlock()
            val s = settings.settings.first()
            val firstLock = value && locks.value?.required == false
            settings.setDeviceAuthLock(value)
            if (firstLock && s.autoLockDelay == AutoLockDelay.NEVER) {
                settings.setAutoLockDelay(AutoLockDelay.IMMEDIATELY)
            }
        }
    }

    fun onDeviceAuthAsking() = appLock.beginExternalFlow(ExternalFlow.DEVICE_AUTH)

    fun onDeviceAuthAnswered() = appLock.endExternalFlow()

    val look = settings.settings.map { it.look }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NookSettings().look)

    fun setTheme(value: AppTheme) {
        viewModelScope.launch { settings.setTheme(value) }
    }

    fun setFont(value: AppFont) {
        viewModelScope.launch { settings.setFont(value) }
    }

    fun setGlassTint(value: Float) {
        viewModelScope.launch { settings.setGlassTint(value) }
    }

    val defaultQuality = settings.settings.map { it.defaultQuality }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaQuality.COMPRESSED)

    val minBattery = settings.settings.map { it.compressMinBattery }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NookSettings.DEFAULT_COMPRESS_MIN_BATTERY)

    val savings = itemRepository.observeSavings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Savings())

    fun setDefaultQuality(value: MediaQuality) {
        viewModelScope.launch { settings.setDefaultQuality(value) }
    }

    fun setMinBattery(percent: Int) {
        viewModelScope.launch { settings.setCompressMinBattery(percent) }
    }

    val defaultSort = settings.settings.map { it.defaultSort }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GallerySort.TAKEN)

    val autoLockDelay = settings.settings.map { it.autoLockDelay }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AutoLockDelay.IMMEDIATELY)

    val compressionLevel = settings.settings.map { it.compressionLevel }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompressionLevel.HIGH)

    val trashDays = settings.settings.map { it.trashDays }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NookSettings.DEFAULT_TRASH_DAYS)

    private val _shorterTrash = MutableStateFlow<ShorterTrash?>(null)

    /** Set while a shorter period would delete items right away, until the user decides. */
    val shorterTrash = _shorterTrash.asStateFlow()

    fun setTrashDays(days: Int) {
        viewModelScope.launch {
            val count = trashRepository.countExpired(days)
            if (count > 0) _shorterTrash.value = ShorterTrash(days, count) else settings.setTrashDays(days)
        }
    }

    fun confirmShorterTrash() {
        val choice = _shorterTrash.value ?: return
        _shorterTrash.value = null
        viewModelScope.launch {
            settings.setTrashDays(choice.days)
            trashRepository.purgeExpired(choice.days)
        }
    }

    fun dismissShorterTrash() {
        _shorterTrash.value = null
    }

    fun setCompressionLevel(value: CompressionLevel) {
        viewModelScope.launch { settings.setCompressionLevel(value) }
    }

    fun setDefaultSort(value: GallerySort) {
        viewModelScope.launch {
            settings.setDefaultSort(value)
            // So the new default shows now, not after a restart.
            galleryView.reset()
        }
    }

    fun setAutoLockDelay(value: AutoLockDelay) {
        viewModelScope.launch { settings.setAutoLockDelay(value) }
    }

    fun setAccent(value: AccentColor) {
        viewModelScope.launch { settings.setAccent(value) }
    }

    fun setCensorThumbnails(value: Boolean) {
        viewModelScope.launch { settings.setCensorThumbnails(value) }
    }

    fun setAllowScreenshots(value: Boolean) {
        viewModelScope.launch { settings.setAllowScreenshots(value) }
    }
}
