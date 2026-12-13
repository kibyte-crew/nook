package io.github.kibyte_crew.nook.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.disguise.Disguise
import io.github.kibyte_crew.nook.ui.backup.LocalGoogleServices
import io.github.kibyte_crew.nook.ui.designsystem.AccentSwatches
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.DrainingBars
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.countUp
import io.github.kibyte_crew.nook.ui.gallery.label
import io.github.kibyte_crew.nook.ui.lock.PinTask

/** Settings: the vault at a glance, then grouped rows. Features not built yet are marked, not faked. */
@OptIn(ExperimentalMaterial3Api::class)
private val PAGE_PADDING = 16.dp

@Composable
fun SettingsScreen(
    onPin: (PinTask) -> Unit,
    onBackup: () -> Unit,
    onExport: () -> Unit,
    onStats: () -> Unit,
    onFaces: () -> Unit,
    onNamePeople: () -> Unit,
    onCheckFaces: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val photos by viewModel.photoCount.collectAsStateWithLifecycle()
    val videos by viewModel.videoCount.collectAsStateWithLifecycle()
    val bytes by viewModel.mediaBytes.collectAsStateWithLifecycle()
    val allowScreenshots by viewModel.allowScreenshots.collectAsStateWithLifecycle()
    val censorThumbnails by viewModel.censorThumbnails.collectAsStateWithLifecycle()
    val locks by viewModel.locks.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    val minBattery by viewModel.minBattery.collectAsStateWithLifecycle()
    val savings by viewModel.savings.collectAsStateWithLifecycle()
    val defaultSort by viewModel.defaultSort.collectAsStateWithLifecycle()
    val autoLockDelay by viewModel.autoLockDelay.collectAsStateWithLifecycle()
    val compressionLevel by viewModel.compressionLevel.collectAsStateWithLifecycle()
    val trashDays by viewModel.trashDays.collectAsStateWithLifecycle()
    val shorterTrash by viewModel.shorterTrash.collectAsStateWithLifecycle()
    val decoy by viewModel.decoy.collectAsStateWithLifecycle()
    val secondPin by viewModel.secondPin.collectAsStateWithLifecycle()
    val backupAccount by viewModel.backupAccount.collectAsStateWithLifecycle()
    val freeable by viewModel.freeable.collectAsStateWithLifecycle()
    val freed by viewModel.freed.collectAsStateWithLifecycle()
    var freeingUp by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val notifyUpdates by viewModel.notifyUpdates.collectAsStateWithLifecycle(false)
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onPermissionAnswered()
    }
    var disguise by remember { mutableStateOf(Disguise.current(context)) }
    var secondPinSheet by rememberSaveable { mutableStateOf(false) }
    var fontLicences by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val repoUrl = "https://github.com/${viewModel.config.githubRepo}"
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }

    shorterTrash?.let {
        ConfirmSheet(
            title = pluralStringResource(R.plurals.trash_purge_title, it.count, it.count),
            text = pluralStringResource(R.plurals.trash_purge_body, it.days, it.days),
            confirmLabel = stringResource(R.string.trash_delete_now),
            onConfirm = viewModel::confirmShorterTrash,
            onDismiss = viewModel::dismissShorterTrash,
            destructive = true
        )
    }

    if (freeingUp) {
        ConfirmSheet(
            title = stringResource(R.string.free_up_title),
            text = pluralStringResource(
                R.plurals.free_up_body,
                freeable.items,
                freeable.items,
                Format.bytes(freeable.bytes)
            ),
            confirmLabel = stringResource(R.string.free_up_confirm),
            onConfirm = {
                freeingUp = false
                viewModel.freeUpSpace()
            },
            onDismiss = { freeingUp = false }
        )
    }

    Scaffold(
        topBar = { StatusStrip() }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PAGE_PADDING)
        ) {
            // The bar insets its own title, so it steps back out to sit on the same edge as the cards.
            Box(Modifier.offset(x = -PAGE_PADDING)) {
                LargeTitleBar(stringResource(R.string.nav_settings), painted = false)
            }
            // The decoy keeps the card, so its Settings look like any other, but has no Stats page behind it.
            VaultCard(photos, videos, bytes, savings, onStats.takeUnless { decoy })
            // The home screen icon follows once Nook is left; changing it now would restart the app.
            AccentSwatches(accent, viewModel::setAccent, Modifier.padding(horizontal = 6.dp, vertical = 18.dp))
            val tabs = settingsTabs(decoy)
            var saved by remember { mutableStateOf(rememberedTab()) }
            val tab = chosenTab(saved, tabs)
            SettingsTabBar(tabs, tab, {
                saved = it
                rememberTab(it)
            }, Modifier.fillMaxWidth())
            when (tab) {
                SettingsTab.LOCK -> {
                    Group(R.string.settings_lock) {
                        if (decoy) {
                            SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_change_pin)) {
                                onPin(PinTask.CHANGE)
                            }
                        } else {
                            LockRows(locks, viewModel, onPin)
                            // Without a lock there is nothing for a delay to do.
                            val locked = locks?.required == true
                            SettingRow(
                                Icons.Outlined.Timer,
                                stringResource(R.string.settings_auto_lock),
                                stringResource(
                                    if (locked) autoLockDelay.label() else R.string.settings_auto_lock_needs
                                ),
                                onClick = if (locked) {
                                    { picking = Picking.AUTO_LOCK }
                                } else {
                                    null
                                }
                            )
                            val hasPin = locks?.pin == true
                            SettingRow(
                                Icons.Outlined.Key,
                                stringResource(R.string.settings_second_pin),
                                stringResource(
                                    when {
                                        !hasPin -> R.string.settings_second_pin_needs
                                        secondPin -> R.string.settings_second_pin_on
                                        else -> R.string.settings_second_pin_off
                                    }
                                ),
                                onClick = if (hasPin) {
                                    { if (secondPin) secondPinSheet = true else onPin(PinTask.SET_SECOND) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    Group(R.string.settings_privacy) {
                        SettingRow(
                            Icons.Outlined.VisibilityOff,
                            stringResource(R.string.settings_censor),
                            stringResource(R.string.settings_censor_body),
                            trailing = { Switch(censorThumbnails, onCheckedChange = null) }
                        ) { viewModel.setCensorThumbnails(!censorThumbnails) }
                        if (!decoy) {
                            SettingRow(
                                Icons.Outlined.Screenshot,
                                stringResource(R.string.settings_allow_screenshots),
                                stringResource(R.string.settings_allow_screenshots_body),
                                trailing = { Switch(allowScreenshots, onCheckedChange = null) }
                            ) { viewModel.setAllowScreenshots(!allowScreenshots) }
                        }
                    }
                }
                SettingsTab.STORAGE -> Group(R.string.settings_storage) {
                    val googleServices = LocalGoogleServices.current
                    SettingRow(
                        Icons.Outlined.CloudQueue,
                        stringResource(R.string.settings_backup_google),
                        if (googleServices) {
                            backupAccount ?: stringResource(R.string.backup_not_connected)
                        } else {
                            stringResource(R.string.backup_unavailable_short)
                        },
                        onClick = onBackup
                    )
                    if (googleServices) {
                        val working = freed == FreeUpState.Working
                        val shown = when (val now = freed) {
                            is FreeUpState.Done -> FreeUpState.Done(
                                countUp(now.bytes, viewModel.freedCounted) { viewModel.freedCounted = true }
                            )
                            else -> now
                        }
                        SettingRow(
                            Icons.Outlined.CleaningServices,
                            stringResource(R.string.free_up_row),
                            freeUpLabel(freeable, shown, connected = backupAccount != null),
                            trailing = if (working) {
                                { DrainingBars() }
                            } else {
                                null
                            },
                            onClick = if (!working && backupAccount != null && freeable.items > 0) {
                                { freeingUp = true }
                            } else {
                                null
                            }
                        )
                    }
                    SettingRow(
                        Icons.Outlined.Archive,
                        stringResource(R.string.export_title),
                        stringResource(R.string.export_row_body),
                        onClick = onExport
                    )
                    SettingRow(
                        Icons.Outlined.AutoDelete,
                        stringResource(R.string.settings_trash),
                        trashLabel(trashDays)
                    ) { picking = Picking.TRASH }
                }
                SettingsTab.MEDIA -> {
                    Group(R.string.settings_photos_video) {
                        SettingRow(
                            Icons.Outlined.HighQuality,
                            stringResource(R.string.settings_default_quality),
                            stringResource(defaultQuality.label())
                        ) { picking = Picking.QUALITY }
                        SettingRow(
                            Icons.Outlined.Compress,
                            stringResource(R.string.settings_level),
                            stringResource(compressionLevel.label())
                        ) { picking = Picking.LEVEL }
                        SettingRow(
                            Icons.Outlined.BatteryChargingFull,
                            stringResource(R.string.settings_min_battery),
                            batteryLabel(minBattery)
                        ) { picking = Picking.BATTERY }
                        SettingRow(
                            Icons.AutoMirrored.Outlined.Sort,
                            stringResource(R.string.settings_default_sort),
                            stringResource(defaultSort.label())
                        ) { picking = Picking.SORT }
                    }
                    Group(R.string.settings_look) {
                        if (!decoy) {
                            SettingRow(
                                Icons.Outlined.Apps,
                                stringResource(R.string.settings_disguise),
                                stringResource(disguise.label)
                            ) { picking = Picking.DISGUISE }
                        }
                    }
                }
                SettingsTab.AI -> AiSection(onFaces, onNamePeople, onCheckFaces)
                SettingsTab.ABOUT -> Group(R.string.settings_about) {
                    SettingRow(
                        Icons.Outlined.Info,
                        stringResource(R.string.settings_version),
                        viewModel.config.versionName
                    )
                    val update by viewModel.update.collectAsStateWithLifecycle()
                    SettingRow(
                        Icons.Outlined.SystemUpdate,
                        stringResource(R.string.update_row),
                        when (val u = update) {
                            UpdateState.Idle -> stringResource(R.string.update_idle)
                            UpdateState.Checking -> stringResource(R.string.update_checking)
                            UpdateState.UpToDate -> stringResource(R.string.update_current)
                            UpdateState.Failed -> stringResource(R.string.update_failed)
                            is UpdateState.Available -> stringResource(R.string.update_available, u.version)
                        },
                        trailing = if (update == UpdateState.Checking) {
                            { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                        } else {
                            null
                        }
                    ) {
                        when (val u = update) {
                            is UpdateState.Available -> uriHandler.openUri(u.page)
                            else -> viewModel.checkForUpdate()
                        }
                    }
                    if (!decoy) {
                        SettingRow(
                            Icons.Outlined.Notifications,
                            stringResource(R.string.update_notify),
                            stringResource(R.string.update_notify_body),
                            trailing = { Switch(notifyUpdates, onCheckedChange = null) }
                        ) {
                            val turnOn = !notifyUpdates
                            viewModel.setNotifyUpdates(turnOn)
                            if (turnOn &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                viewModel.onPermissionAsking()
                                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    SettingRow(
                        Icons.Outlined.Groups,
                        stringResource(R.string.settings_publisher),
                        stringResource(R.string.publisher_name)
                    )
                    SettingRow(
                        Icons.Outlined.Code,
                        stringResource(R.string.settings_github),
                        repoUrl,
                        trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) }
                    ) { uriHandler.openUri(repoUrl) }
                    SettingRow(
                        Icons.Outlined.Gavel,
                        stringResource(R.string.settings_licence),
                        stringResource(R.string.settings_licence_name)
                    )
                    SettingRow(
                        Icons.Outlined.TextFields,
                        stringResource(R.string.settings_font_licences),
                        stringResource(R.string.settings_font_licences_name)
                    ) { fontLicences = true }
                }
            }
            Spacer(Modifier.height(24.dp + LocalTabBarInset.current))
        }
    }

    val dismiss = { picking = null }
    when (picking) {
        null -> Unit

        Picking.SORT -> ChoiceSheet(
            title = stringResource(R.string.settings_default_sort),
            note = stringResource(R.string.settings_default_sort_body),
            options = GallerySort.entries,
            selected = defaultSort,
            label = { stringResource(it.label()) },
            onSelect = viewModel::setDefaultSort,
            onDismiss = dismiss
        )

        Picking.QUALITY -> ChoiceSheet(
            title = stringResource(R.string.settings_default_quality),
            note = stringResource(R.string.settings_default_quality_body),
            options = MediaQuality.entries,
            selected = defaultQuality,
            label = { stringResource(it.label()) },
            description = {
                stringResource(
                    if (it == MediaQuality.ORIGINAL) {
                        R.string.quality_original_body
                    } else {
                        R.string.quality_compressed_body
                    }
                )
            },
            onSelect = viewModel::setDefaultQuality,
            onDismiss = dismiss
        )

        Picking.LEVEL -> ChoiceSheet(
            title = stringResource(R.string.settings_level),
            note = stringResource(R.string.settings_level_note),
            options = CompressionLevel.entries,
            selected = compressionLevel,
            label = { stringResource(it.label()) },
            description = {
                stringResource(
                    if (it == CompressionLevel.HIGH) {
                        R.string.settings_level_high_body
                    } else {
                        R.string.settings_level_medium_body
                    }
                )
            },
            onSelect = viewModel::setCompressionLevel,
            onDismiss = dismiss
        )

        Picking.BATTERY -> ChoiceSheet(
            title = stringResource(R.string.settings_min_battery),
            note = stringResource(R.string.settings_min_battery_body),
            options = NookSettings.COMPRESS_MIN_BATTERY_CHOICES,
            selected = minBattery,
            label = { batteryLabel(it) },
            onSelect = viewModel::setMinBattery,
            onDismiss = dismiss
        )

        Picking.AUTO_LOCK -> ChoiceSheet(
            title = stringResource(R.string.settings_auto_lock),
            note = stringResource(R.string.settings_auto_lock_body),
            options = AutoLockDelay.entries,
            selected = autoLockDelay,
            label = { stringResource(it.label()) },
            onSelect = viewModel::setAutoLockDelay,
            onDismiss = dismiss
        )

        Picking.TRASH -> ChoiceSheet(
            title = stringResource(R.string.settings_trash),
            note = stringResource(R.string.settings_trash_body),
            options = NookSettings.TRASH_DAY_CHOICES,
            selected = trashDays,
            label = { trashLabel(it) },
            onSelect = viewModel::setTrashDays,
            onDismiss = dismiss
        )

        Picking.DISGUISE -> ChoiceSheet(
            title = stringResource(R.string.settings_disguise),
            note = stringResource(R.string.disguise_note),
            options = Disguise.entries,
            selected = disguise,
            label = { stringResource(it.label) },
            onSelect = {
                disguise = it
                Disguise.apply(context, it, accent)
            },
            onDismiss = dismiss
        )
    }

    if (fontLicences) FontLicencesSheet { fontLicences = false }

    if (secondPinSheet) {
        BottomSheet({ secondPinSheet = false }, stringResource(R.string.second_pin_sheet_title)) { close ->
            Text(
                stringResource(R.string.second_pin_sheet_body),
                Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SheetRow(Icons.Outlined.Password, stringResource(R.string.second_pin_change)) {
                close {
                    secondPinSheet = false
                    onPin(PinTask.SET_SECOND)
                }
            }
            SheetRow(Icons.Outlined.LockOpen, stringResource(R.string.second_pin_remove)) {
                close {
                    secondPinSheet = false
                    viewModel.removeSecondPin()
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private enum class Picking { SORT, QUALITY, LEVEL, BATTERY, AUTO_LOCK, TRASH, DISGUISE }
