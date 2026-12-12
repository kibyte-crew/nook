package io.github.kibyte_crew.nook.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.backup.BackupWorker
import io.github.kibyte_crew.nook.data.datastore.BackupFrequency
import io.github.kibyte_crew.nook.data.datastore.DriveCheck
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.sync.BackupCounts
import io.github.kibyte_crew.nook.ui.designsystem.BigNumberHeader
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.OrbitRing
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.VaultThumbnail
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.lock.findFragmentActivity
import io.github.kibyte_crew.nook.ui.settings.ChoiceSheet
import io.github.kibyte_crew.nook.ui.settings.Group
import io.github.kibyte_crew.nook.ui.settings.SettingRow
import java.io.File

/** Connecting Google Drive, or saying why that isn't possible on this phone. */
@Composable
fun BackupScreen(onBack: () -> Unit, onExport: () -> Unit, onRestore: () -> Unit) {
    if (LocalGoogleServices.current) DriveBackupScreen(onBack, onRestore) else NoGoogleServices(onBack, onExport)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveBackupScreen(
    onBack: () -> Unit,
    onRestore: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val setup by viewModel.setup.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var disconnecting by rememberSaveable { mutableStateOf(false) }
    var startingOver by rememberSaveable { mutableStateOf(false) }
    var turningOn by rememberSaveable { mutableStateOf(false) }
    var choosingCache by rememberSaveable { mutableStateOf(false) }
    var choosingFrequency by rememberSaveable { mutableStateOf(false) }
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    val newest by viewModel.newest.collectAsStateWithLifecycle()
    val run by viewModel.run.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val consent = rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.onConsent(it.data) }
    LaunchedEffect(state.consent) {
        state.consent?.let {
            viewModel.consentShown()
            consent.launch(IntentSenderRequest.Builder(it.intentSender).build())
        }
    }

    Scaffold(topBar = { StatusStrip() }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            LargeTitleBar(
                stringResource(R.string.backup_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                painted = false
            )
            val current = setup ?: return@Column
            Text(
                stringResource(R.string.backup_scope),
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val account = current.backupAccount
            if (account != null &&
                (current.backupProblem == DriveCheck.OTHER_PHONE || current.driveCheck == DriveCheck.OTHER_PHONE)
            ) {
                OtherInstallCard(
                    canRestore = counts.total == 0,
                    working = state.task == BackupTask.START_OVER,
                    onRestore = onRestore,
                    onStartOver = { startingOver = true }
                )
            }
            if (account != null) {
                BackupHero(counts, current.driveCheckAt, newest, viewModel::thumbnailFile)
                if (current.backupEnabled && run?.state == WorkInfo.State.RUNNING) {
                    OrbitRing(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(96.dp))
                }
                Group(R.string.backup_uploads) {
                    val on = current.backupEnabled
                    SettingRow(
                        Icons.Outlined.CloudUpload,
                        stringResource(R.string.backup_enable),
                        trailing = { Switch(on, onCheckedChange = null) }
                    ) { if (on) viewModel.setEnabled(false) else turningOn = true }
                    SettingRow(
                        Icons.Outlined.Schedule,
                        stringResource(R.string.backup_frequency),
                        stringResource(current.backupFrequency.label())
                    ) { choosingFrequency = true }
                    SettingRow(
                        Icons.Outlined.SignalCellularAlt,
                        stringResource(R.string.backup_mobile),
                        trailing = { Switch(current.backupOverMobileData, onCheckedChange = null) }
                    ) { viewModel.setOverMobileData(!current.backupOverMobileData) }
                    SettingRow(
                        Icons.Outlined.PhotoLibrary,
                        stringResource(R.string.backup_progress, counts.backedUp, counts.total),
                        uploadStatus(current, counts, run)
                    )
                    if (on) {
                        SettingRow(
                            Icons.Outlined.Inventory2,
                            stringResource(R.string.backup_library),
                            current.libraryCopyAt.takeIf { it > 0 }
                                ?.let { stringResource(R.string.backup_library_at, Format.date(it), Format.time(it)) }
                                ?: stringResource(R.string.backup_library_none)
                        )
                        SettingRow(Icons.Outlined.Sync, stringResource(R.string.backup_now)) { viewModel.backUpNow() }
                    }
                }
                Group(R.string.backup_connection) {
                    SettingRow(Icons.Outlined.AccountCircle, stringResource(R.string.backup_account), account)
                    SettingRow(
                        Icons.Outlined.Inventory2,
                        stringResource(R.string.backup_cache),
                        cacheLabel(current.remoteCacheMaxBytes)
                    ) { choosingCache = true }
                    SettingRow(
                        Icons.Outlined.CloudDone,
                        stringResource(R.string.backup_access),
                        checked(current.driveCheck, current.driveCheckAt, R.string.backup_never)
                    )
                    SettingRow(
                        Icons.Outlined.Bedtime,
                        stringResource(R.string.backup_closed),
                        checked(current.closedDriveCheck, current.closedDriveCheckAt, R.string.backup_closed_waiting)
                    )
                    SettingRow(
                        Icons.Outlined.Refresh,
                        stringResource(R.string.backup_check_now),
                        trailing = spinnerWhile(state.task == BackupTask.CHECK)
                    ) { viewModel.check() }
                    SettingRow(
                        Icons.Outlined.LinkOff,
                        stringResource(R.string.backup_disconnect),
                        trailing = spinnerWhile(state.task == BackupTask.DISCONNECT)
                    ) { disconnecting = true }
                }
            }
            WebDownloadGroup()
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.error?.let { error ->
                    val code = state.errorCode?.let { stringResource(R.string.backup_error_code, it) }.orEmpty()
                    Text(
                        stringResource(error) + code,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
                if (state.task == BackupTask.CONNECT) {
                    CircularProgressIndicator()
                } else if (account == null || current.driveCheck == DriveCheck.NEEDS_SIGN_IN) {
                    VoltButton(stringResource(R.string.backup_connect), { activity?.let(viewModel::connect) })
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    val frequency = setup?.backupFrequency
    if (choosingFrequency && frequency != null) {
        ChoiceSheet(
            title = stringResource(R.string.backup_frequency),
            options = BackupFrequency.entries,
            selected = frequency,
            label = { stringResource(it.label()) },
            description = { stringResource(it.description()) },
            onSelect = viewModel::setFrequency,
            onDismiss = { choosingFrequency = false }
        )
    }

    val cacheBytes = setup?.remoteCacheMaxBytes
    if (choosingCache && cacheBytes != null) {
        ChoiceSheet(
            title = stringResource(R.string.backup_cache),
            options = CACHE_CHOICES,
            selected = CACHE_CHOICES.minBy { kotlin.math.abs(it - cacheBytes) },
            label = { cacheLabel(it) },
            note = stringResource(R.string.backup_cache_body),
            onSelect = viewModel::setCacheLimit,
            onDismiss = { choosingCache = false }
        )
    }

    if (turningOn) {
        ConfirmSheet(
            title = stringResource(R.string.backup_enable_title),
            text = stringResource(R.string.backup_enable_body),
            confirmLabel = stringResource(R.string.backup_enable_confirm),
            onConfirm = {
                turningOn = false
                viewModel.setEnabled(true)
            },
            onDismiss = { turningOn = false }
        )
    }

    if (startingOver) {
        ConfirmSheet(
            title = stringResource(R.string.backup_start_over_title),
            text = stringResource(R.string.backup_start_over_body),
            confirmLabel = stringResource(R.string.backup_start_over_confirm),
            onConfirm = {
                startingOver = false
                viewModel.startOver()
            },
            onDismiss = { startingOver = false }
        )
    }

    if (disconnecting) {
        ConfirmSheet(
            title = stringResource(R.string.backup_disconnect_title),
            text = if (counts.onlyInDrive > 0) {
                pluralStringResource(R.plurals.backup_disconnect_remote, counts.onlyInDrive, counts.onlyInDrive)
            } else {
                stringResource(R.string.backup_disconnect_body)
            },
            confirmLabel = stringResource(R.string.backup_disconnect),
            onConfirm = {
                disconnecting = false
                viewModel.disconnect()
            },
            onDismiss = { disconnecting = false }
        )
    }
}

/** The backup can also be fetched from any browser, with no Nook installed. */
@Composable
private fun WebDownloadGroup() {
    val uriHandler = LocalUriHandler.current
    val address = stringResource(R.string.backup_web_address)
    Group(R.string.backup_web_group) {
        SettingRow(
            Icons.Outlined.Language,
            stringResource(R.string.backup_web),
            stringResource(R.string.backup_web_body, address)
        ) { uriHandler.openUri("https://$address") }
    }
}

/** A small spinner at the end of a row that is being worked on. */
private fun spinnerWhile(busy: Boolean): (@Composable () -> Unit)? = if (busy) {
    { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
} else {
    null
}

/** How a check went and when, or [never] if there hasn't been one. */
@Composable
private fun checked(result: DriveCheck?, at: Long, never: Int): String {
    val label = when (result) {
        null -> return stringResource(never)
        DriveCheck.OK -> R.string.backup_check_ok
        DriveCheck.NEEDS_SIGN_IN -> R.string.backup_check_sign_in
        DriveCheck.DRIVE_OFF -> R.string.backup_check_drive_off
        DriveCheck.OFFLINE -> R.string.backup_offline
        DriveCheck.FAILED -> R.string.backup_check_failed
        DriveCheck.DRIVE_FULL -> R.string.backup_drive_full
        DriveCheck.OTHER_PHONE -> R.string.backup_other_phone
    }
    return stringResource(R.string.backup_check_at, stringResource(label), Format.date(at), Format.time(at))
}

/** One line on what uploading is doing, or why it isn't. */
@Composable
private fun uploadStatus(settings: NookSettings, counts: BackupCounts, run: WorkInfo?): String {
    val problem = when (settings.backupProblem) {
        DriveCheck.DRIVE_FULL -> R.string.backup_drive_full
        DriveCheck.NEEDS_SIGN_IN -> R.string.backup_check_sign_in
        DriveCheck.DRIVE_OFF -> R.string.backup_check_drive_off
        DriveCheck.OTHER_PHONE -> R.string.backup_other_phone
        else -> null
    }
    val waiting = when {
        !settings.backupEnabled -> R.string.backup_off
        problem != null -> problem
        run?.state == WorkInfo.State.RUNNING -> null
        counts.waiting == 0 && counts.backedUp == counts.total -> R.string.backup_all_done
        // The rest are still being compressed.
        counts.waiting == 0 -> R.string.backup_waiting_compression
        settings.backupFrequency == BackupFrequency.HOURLY -> R.string.backup_next_hourly
        settings.backupFrequency == BackupFrequency.DAILY -> R.string.backup_next_daily
        settings.backupOverMobileData -> R.string.backup_waiting_network
        else -> R.string.backup_waiting_wifi
    }
    return if (waiting != null) {
        stringResource(waiting)
    } else {
        val left = run?.progress?.getInt(BackupWorker.LEFT, counts.waiting) ?: counts.waiting
        stringResource(R.string.backup_in_progress, left)
    }
}

private fun BackupFrequency.label() = when (this) {
    BackupFrequency.AUTOMATIC -> R.string.backup_automatic
    BackupFrequency.HOURLY -> R.string.backup_hourly
    BackupFrequency.DAILY -> R.string.backup_daily
}

private fun BackupFrequency.description() = when (this) {
    BackupFrequency.AUTOMATIC -> R.string.backup_automatic_body
    BackupFrequency.HOURLY -> R.string.backup_hourly_body
    BackupFrequency.DAILY -> R.string.backup_daily_body
}

private val CACHE_CHOICES = listOf(1_000_000_000L, 2_000_000_000L, 5_000_000_000L, 10_000_000_000L)

@Composable
private fun cacheLabel(bytes: Long) = stringResource(R.string.backup_cache_gb, (bytes / 1_000_000_000L).toInt())

/** For phones without Google Play services: Drive can't be reached, so Export is the way to keep a copy. */
@Composable
private fun NoGoogleServices(onBack: () -> Unit, onExport: () -> Unit) {
    Scaffold(topBar = { StatusStrip() }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            LargeTitleBar(
                stringResource(R.string.backup_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                painted = false
            )
            Text(
                stringResource(R.string.backup_unavailable_body),
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Group(R.string.backup_unavailable_group) {
                SettingRow(
                    Icons.Outlined.Archive,
                    stringResource(R.string.export_title),
                    stringResource(R.string.export_row_body),
                    onClick = onExport
                )
            }
        }
    }
}

/** Drive holds a backup that an earlier install made: say why, and what can be done about it. */
@Composable
private fun OtherInstallCard(canRestore: Boolean, working: Boolean, onRestore: () -> Unit, onStartOver: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .background(Volt.Surface, RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.backup_other_phone), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.backup_other_why),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (canRestore) {
            VoltButton(stringResource(R.string.backup_restore_that), onRestore, Modifier.fillMaxWidth())
        } else {
            Text(
                stringResource(R.string.backup_restore_needs_new),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (working) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        } else {
            VoltButton(
                stringResource(R.string.backup_start_over),
                onStartOver,
                Modifier.fillMaxWidth(),
                destructive = true
            )
        }
    }
}

/** How many items are safe in Drive, in big numbers; "of" the total while some are still going up. */
@Composable
private fun BackupHero(counts: BackupCounts, checkedAt: Long, newest: List<ItemId>, thumbnailFor: (ItemId) -> File) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BigNumberHeader(
            counts.backedUp.toString(),
            stringResource(R.string.backup_hero_title),
            if (counts.backedUp < counts.total) {
                stringResource(R.string.backup_hero_of, counts.total)
            } else {
                stringResource(R.string.backup_hero_all)
            }
        )
        if (checkedAt > 0) {
            VoltLabel(stringResource(R.string.backup_hero_checked, Format.date(checkedAt), Format.time(checkedAt)))
        }
        if (newest.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                newest.forEach { VaultThumbnail(it, thumbnailFor(it), Modifier.weight(1f).aspectRatio(1f)) }
                repeat(HERO_PREVIEWS - newest.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val HERO_PREVIEWS = 3
