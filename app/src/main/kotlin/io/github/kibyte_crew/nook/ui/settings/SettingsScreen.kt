package io.github.kibyte_crew.nook.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.AppFont
import io.github.kibyte_crew.nook.data.datastore.AppTheme
import io.github.kibyte_crew.nook.data.datastore.AutoLockDelay
import io.github.kibyte_crew.nook.data.datastore.GallerySort
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.repository.Savings
import io.github.kibyte_crew.nook.data.security.LockSetup
import io.github.kibyte_crew.nook.data.sync.Freeable
import io.github.kibyte_crew.nook.data.sync.Freed
import io.github.kibyte_crew.nook.disguise.Disguise
import io.github.kibyte_crew.nook.ui.backup.LocalGoogleServices
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalAccentBrush
import io.github.kibyte_crew.nook.ui.designsystem.LocalAppTheme
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.family
import io.github.kibyte_crew.nook.ui.designsystem.glass
import io.github.kibyte_crew.nook.ui.designsystem.label
import io.github.kibyte_crew.nook.ui.designsystem.onSwatch
import io.github.kibyte_crew.nook.ui.designsystem.panel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.designsystem.swatch
import io.github.kibyte_crew.nook.ui.gallery.label
import io.github.kibyte_crew.nook.ui.lock.PinTask
import io.github.kibyte_crew.nook.ui.lock.deviceHasScreenLock
import io.github.kibyte_crew.nook.ui.lock.rememberDeviceAuth

/** Settings: the vault at a glance, then grouped rows. Features not built yet are marked, not faked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onPin: (PinTask) -> Unit,
    onBackup: () -> Unit,
    onExport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val photos by viewModel.photoCount.collectAsStateWithLifecycle()
    val videos by viewModel.videoCount.collectAsStateWithLifecycle()
    val bytes by viewModel.mediaBytes.collectAsStateWithLifecycle()
    val allowScreenshots by viewModel.allowScreenshots.collectAsStateWithLifecycle()
    val censorThumbnails by viewModel.censorThumbnails.collectAsStateWithLifecycle()
    val locks by viewModel.locks.collectAsStateWithLifecycle()
    val look by viewModel.look.collectAsStateWithLifecycle()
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
    val appIcon by viewModel.appIcon.collectAsStateWithLifecycle()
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
                .padding(horizontal = 14.dp)
        ) {
            LargeTitleBar(stringResource(R.string.nav_settings), painted = false)
            VaultCard(photos, videos, bytes, savings)
            Group(R.string.settings_look) {
                SettingRow(Icons.Outlined.DarkMode, stringResource(R.string.settings_theme_choice))
                ThemePicker(look.theme, viewModel::setTheme)
                AnimatedContent(look.theme, contentKey = { it == AppTheme.GLASS }, label = "accent") { theme ->
                    Column {
                        if (theme == AppTheme.GLASS) {
                            SettingRow(Icons.Outlined.Palette, stringResource(R.string.settings_theme))
                            AccentPicker(theme, look.accent, viewModel::setAccent)
                            SettingRow(Icons.Outlined.Opacity, stringResource(R.string.settings_glass))
                            GlassSlider(look.glassTint, viewModel::setGlassTint)
                        } else {
                            SettingRow(Icons.Outlined.Palette, stringResource(R.string.settings_theme))
                            AccentPicker(theme, look.accent, viewModel::setAccent)
                        }
                    }
                }
                SettingRow(Icons.Outlined.TextFields, stringResource(R.string.settings_font))
                FontPicker(look.font, viewModel::setFont)
                SettingRow(
                    Icons.Outlined.Smartphone,
                    stringResource(R.string.settings_app_icon),
                    stringResource(appIcon.label)
                ) { picking = Picking.ICON }
                SettingRow(
                    Icons.AutoMirrored.Outlined.Sort,
                    stringResource(R.string.settings_default_sort),
                    stringResource(defaultSort.label())
                ) { picking = Picking.SORT }
            }
            Group(R.string.settings_media) {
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
            }
            Group(R.string.settings_security) {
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
                        stringResource(if (locked) autoLockDelay.label() else R.string.settings_auto_lock_needs),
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
                    SettingRow(
                        Icons.Outlined.Apps,
                        stringResource(R.string.settings_disguise),
                        stringResource(disguise.label)
                    ) { picking = Picking.DISGUISE }
                }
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
            // Deleting and backing up are for the real vault; the decoy has neither.
            if (!decoy) {
                Group(R.string.settings_storage) {
                    SettingRow(
                        Icons.Outlined.AutoDelete,
                        stringResource(R.string.settings_trash),
                        trashLabel(trashDays)
                    ) { picking = Picking.TRASH }
                    val googleServices = LocalGoogleServices.current
                    if (googleServices) {
                        val working = freed == FreeUpState.Working
                        SettingRow(
                            Icons.Outlined.CleaningServices,
                            stringResource(R.string.free_up_row),
                            freeUpLabel(freeable, freed, connected = backupAccount != null),
                            trailing = if (working) {
                                { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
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
                        Icons.Outlined.CloudQueue,
                        stringResource(R.string.settings_backup_google),
                        if (googleServices) {
                            backupAccount ?: stringResource(R.string.backup_not_connected)
                        } else {
                            stringResource(R.string.backup_unavailable_short)
                        },
                        onClick = onBackup
                    )
                }
            }
            Group(R.string.settings_about) {
                SettingRow(Icons.Outlined.Info, stringResource(R.string.settings_version), viewModel.config.versionName)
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

        Picking.ICON -> AppIconSheet(
            selected = appIcon,
            onSelect = {
                viewModel.setAppIcon(it)
                Disguise.apply(context, disguise, it)
            },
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
                Disguise.apply(context, it, appIcon)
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

private enum class Picking { SORT, QUALITY, LEVEL, BATTERY, AUTO_LOCK, TRASH, DISGUISE, ICON }

/** How much is in the vault and what compression has saved. */
@Composable
private fun VaultCard(photos: Int, videos: Int, bytes: Long, savings: Savings) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .then(
                if (LocalAppTheme.current == AppTheme.GLASS) {
                    Modifier.glass(RoundedCornerShape(28.dp))
                } else {
                    Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.primary.copy(alpha = 0.22f), colors.surfaceContainer)
                            )
                        )
                        .background(colors.surfaceContainer.copy(alpha = 0.35f))
                }
            )
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                stringResource(R.string.settings_vault),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant
            )
            Text(
                Format.bytes(bytes),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CountTile(Icons.Outlined.Image, R.plurals.settings_photos, photos, Modifier.weight(1f))
            CountTile(Icons.Outlined.Videocam, R.plurals.settings_videos, videos, Modifier.weight(1f))
        }
        if (savings.count > 0) {
            val left = (savings.afterBytes.toFloat() / savings.beforeBytes.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(left).fillMaxHeight().clip(CircleShape).background(LocalAccentBrush.current))
            }
            Text(
                pluralStringResource(
                    R.plurals.settings_saved_summary,
                    savings.count,
                    Format.bytes(savings.savedBytes),
                    savings.percent,
                    savings.count
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun CountTile(icon: ImageVector, label: Int, count: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .panel(RoundedCornerShape(18.dp), colors.surfaceContainerHighest.copy(alpha = 0.7f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Column {
            Text(count.toString(), style = MaterialTheme.typography.titleLarge)
            Text(
                pluralStringResource(label, count),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 8.dp)
    )
    Column(
        Modifier
            .fillMaxWidth()
            .panel(RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 4.dp),
        content = content
    )
}

/** An icon in a tile, the name, and under it what is chosen now. */
@Composable
internal fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            // The sink comes before the rounding so the highlight keeps its shape while it shrinks.
            .then(if (onClick != null) Modifier.pressDown(interaction) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.surfaceContainerHighest),
            Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.outline
            )
        }
    }
}

/** Picking a value applies it and closes the sheet. */
@Composable
internal fun <T> ChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
    description: (@Composable (T) -> String)? = null
) {
    val colors = MaterialTheme.colorScheme
    BottomSheet(onDismiss, title) { close ->
        if (note != null) {
            Text(note, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        }
        Column(
            Modifier.padding(horizontal = 16.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val chosen = option == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (chosen) colors.surfaceContainerHighest else Color.Transparent)
                        .selectable(selected = chosen, role = Role.RadioButton) {
                            onSelect(option)
                            close(onDismiss)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(label(option))
                        if (description != null) {
                            Text(
                                description(option),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (chosen) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun batteryLabel(percent: Int) = if (percent == 0) {
    stringResource(R.string.settings_battery_any)
} else {
    stringResource(R.string.settings_battery_percent, percent)
}

@Composable
private fun trashLabel(days: Int) = if (days == 0) {
    stringResource(R.string.settings_never)
} else {
    pluralStringResource(R.plurals.settings_days, days, days)
}

internal fun MediaQuality.label() = when (this) {
    MediaQuality.ORIGINAL -> R.string.quality_original
    MediaQuality.COMPRESSED -> R.string.quality_compressed
}

private fun CompressionLevel.label() = when (this) {
    CompressionLevel.HIGH -> R.string.level_high
    CompressionLevel.MEDIUM -> R.string.level_medium
}

private fun AutoLockDelay.label() = when (this) {
    AutoLockDelay.IMMEDIATELY -> R.string.lock_delay_now
    AutoLockDelay.SECONDS_30 -> R.string.lock_delay_30s
    AutoLockDelay.MINUTE_1 -> R.string.lock_delay_1m
    AutoLockDelay.MINUTES_5 -> R.string.lock_delay_5m
    AutoLockDelay.NEVER -> R.string.settings_never
}

/** The looks, each shown as a small picture of itself. */
@Composable
internal fun ThemePicker(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppTheme.entries.forEach { theme ->
            val chosen = theme == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .selectable(selected = chosen, role = Role.RadioButton) { onSelect(theme) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.preview())
                        .border(
                            if (chosen) 2.dp else 1.dp,
                            if (chosen) colors.primary else colors.outlineVariant,
                            RoundedCornerShape(14.dp)
                        ),
                    Alignment.Center
                ) {
                    val dot = if (theme == AppTheme.GLASS) {
                        Modifier.size(width = 36.dp, height = 22.dp).glass(CircleShape)
                    } else {
                        Modifier.size(22.dp).clip(CircleShape).background(theme.accents.first().swatch(theme))
                    }
                    Box(dot)
                }
                Text(
                    stringResource(theme.label()),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosen) colors.onSurface else colors.onSurfaceVariant
                )
            }
        }
    }
}

private fun AppTheme.preview(): Brush = when (this) {
    AppTheme.DARK -> SolidColor(Color.Black)
    AppTheme.LIGHT -> SolidColor(Color.White)
    AppTheme.AURORA -> Brush.linearGradient(listOf(Color(0xFF4C2E9E), Color(0xFF0B0818), Color(0xFF7A2458)))
    AppTheme.GLASS -> Brush.linearGradient(listOf(Color(0xFF2F6BFF), Color(0xFF9B4DFF), Color(0xFFFF5C9D)))
}

private fun AppTheme.label() = when (this) {
    AppTheme.DARK -> R.string.theme_dark
    AppTheme.LIGHT -> R.string.theme_light
    AppTheme.AURORA -> R.string.theme_aurora
    AppTheme.GLASS -> R.string.theme_glass
}

/** From clear to tinted glass, applied as it moves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassSlider(tint: Float, onChange: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = remember { SliderState(value = tint) }
    // The saved value arrives after the first frame.
    LaunchedEffect(tint) { state.value = tint }
    val label = stringResource(R.string.settings_glass)
    Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
        Slider(
            state = state,
            onValueChange = { state.value = it },
            onValueChangeFinished = { onChange(state.value) },
            modifier = Modifier.semantics { contentDescription = label },
            thumb = { Box(Modifier.size(width = 52.dp, height = 34.dp).glass(CircleShape)) },
            track = {
                Box(Modifier.fillMaxWidth().height(14.dp).glass(CircleShape)) {
                    Box(Modifier.fillMaxWidth(state.value).fillMaxHeight().background(colors.primary, CircleShape))
                }
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(R.string.glass_clear, R.string.glass_tinted).forEach {
                Text(stringResource(it), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** Each name is written in its own font. */
@Composable
private fun FontPicker(selected: AppFont, onSelect: (AppFont) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppFont.entries.chunked(FONTS_PER_ROW).forEach { row ->
            // Each font has its own line height; the tiles in a row share the tallest.
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { font ->
                    val chosen = font == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                if (chosen) 2.dp else 1.dp,
                                if (chosen) colors.primary else colors.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .selectable(selected = chosen, role = Role.RadioButton) { onSelect(font) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(FONT_SAMPLE, style = MaterialTheme.typography.titleLarge.plain(font))
                        Text(
                            stringResource(font.label()),
                            style = MaterialTheme.typography.labelMedium.plain(font),
                            color = if (chosen) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/** The style in [font] rather than in whichever font is chosen now. */
private fun TextStyle.plain(font: AppFont) = copy(fontFamily = font.family)

private fun AppFont.label() = when (this) {
    AppFont.SYSTEM -> R.string.font_system
    AppFont.NUNITO -> R.string.font_nunito
    AppFont.FIGTREE -> R.string.font_figtree
    AppFont.DM_SANS -> R.string.font_dm_sans
    AppFont.MANROPE -> R.string.font_manrope
    AppFont.PLUS_JAKARTA -> R.string.font_plus_jakarta
}

private const val FONTS_PER_ROW = 3
private const val FONT_SAMPLE = "Aa"

/** The two optional locks. Turning either off asks for it first. */
@Composable
private fun LockRows(locks: LockSetup?, viewModel: SettingsViewModel, onPin: (PinTask) -> Unit) {
    val hasScreenLock = deviceHasScreenLock()
    val ask = rememberDeviceAuth(viewModel::onDeviceAuthAsking, viewModel::onDeviceAuthAnswered)
    val fingerprint = locks?.deviceAuth == true
    val toggle: () -> Unit = {
        if (!hasScreenLock) {
            // Nothing to ask for, so only switching it off makes sense.
            viewModel.setDeviceAuthLock(false)
        } else {
            ask { viewModel.setDeviceAuthLock(!fingerprint) }
        }
    }
    SettingRow(
        Icons.Outlined.Fingerprint,
        stringResource(R.string.settings_fingerprint),
        stringResource(if (hasScreenLock) R.string.settings_fingerprint_body else R.string.settings_fingerprint_none),
        trailing = { Switch(fingerprint, onCheckedChange = null) },
        onClick = if (hasScreenLock || fingerprint) toggle else null
    )
    if (locks?.pin == true) {
        SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_change_pin)) { onPin(PinTask.CHANGE) }
        SettingRow(Icons.Outlined.LockOpen, stringResource(R.string.settings_remove_pin)) { onPin(PinTask.REMOVE) }
    } else {
        SettingRow(Icons.Outlined.Password, stringResource(R.string.settings_set_pin)) { onPin(PinTask.SET) }
    }
}

@Composable
private fun AccentPicker(theme: AppTheme, selected: AccentColor, onSelect: (AccentColor) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 4.dp, end = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        theme.accents.forEach { accent ->
            val name = stringResource(accent.label(theme))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.swatch(theme))
                    .selectable(selected = accent == selected, role = Role.RadioButton) { onSelect(accent) }
                    .semantics { contentDescription = name },
                Alignment.Center
            ) {
                if (accent ==
                    selected
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accent.onSwatch(theme))
                }
            }
        }
    }
}

private fun AccentColor.label(theme: AppTheme) = if (theme == AppTheme.GLASS && this == AccentColor.WHITE) {
    R.string.theme_dark
} else if (theme == AppTheme.GLASS && this == AccentColor.GRAPHITE) {
    R.string.theme_light
} else {
    label()
}

private fun AccentColor.label() = when (this) {
    AccentColor.WHITE -> R.string.accent_white
    AccentColor.BLUE -> R.string.accent_blue
    AccentColor.ORANGE -> R.string.accent_orange
    AccentColor.GREEN -> R.string.accent_green
    AccentColor.PURPLE -> R.string.accent_purple
    AccentColor.PINK -> R.string.accent_pink
    AccentColor.GRAPHITE -> R.string.accent_graphite
    AccentColor.NEBULA -> R.string.accent_nebula
    AccentColor.OCEAN -> R.string.accent_ocean
    AccentColor.SUNSET -> R.string.accent_sunset
    AccentColor.MINT -> R.string.accent_mint
    AccentColor.EMBER -> R.string.accent_ember
    AccentColor.LIME -> R.string.accent_lime
}

@Composable
private fun freeUpLabel(freeable: Freeable, freed: FreeUpState, connected: Boolean): String = when {
    freed == FreeUpState.Working -> stringResource(R.string.free_up_working)
    freed is FreeUpState.Done -> stringResource(R.string.free_up_done, Format.bytes(freed.bytes))
    freed is FreeUpState.Failed -> stringResource(
        when (freed.why) {
            Freed.Why.NOT_CONNECTED -> R.string.free_up_not_connected
            Freed.Why.SIGN_IN -> R.string.free_up_sign_in
            Freed.Why.OFFLINE -> R.string.free_up_offline
            Freed.Why.OTHER -> R.string.free_up_failed
        }
    )
    !connected -> stringResource(R.string.free_up_not_connected)
    freeable.items == 0 -> stringResource(R.string.free_up_nothing)
    else -> stringResource(R.string.free_up_available, Format.bytes(freeable.bytes))
}
