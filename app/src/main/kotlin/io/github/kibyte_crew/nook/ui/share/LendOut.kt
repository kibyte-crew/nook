package io.github.kibyte_crew.nook.ui.share

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.repository.LendRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Putting temporary copies in the phone's gallery, and taking them back. */
@HiltViewModel
class LendViewModel @Inject constructor(
    private val items: ItemRepository,
    private val lending: LendRepository,
    private val clock: Clock,
    private val vaultSpace: VaultSpace,
    private val appLock: AppLock
) : ViewModel() {
    val lent = lending.state

    private val _progress = MutableStateFlow<SendProgress?>(null)
    val progress = _progress.asStateFlow()

    /** How many of how many were lent, until it has been reported. */
    private val _result = MutableStateFlow<Pair<Int, Int>?>(null)
    val result = _result.asStateFlow()

    private var job: Job? = null

    fun now(): Long = clock.nowMillis()

    fun lend(ids: List<ItemId>) {
        if (job?.isActive == true) return
        _progress.value = SendProgress(0, ids.size)
        // Nothing more leaves this vault once the other one has been opened.
        val from = vaultSpace.decoy.value
        val sameVault = { vaultSpace.decoy.value == from }
        job = viewModelScope.launch {
            var count = 0
            // One at a time, so there is progress to show and a cancel keeps what is already out.
            items.getItems(ids).forEachIndexed { index, item ->
                count += lending.lend(listOf(item), sameVault)
                _progress.value = SendProgress(index + 1, ids.size)
            }
            _progress.value = null
            if (sameVault()) _result.value = count to ids.size
        }
    }

    fun cancel() {
        job?.cancel()
        _progress.value = null
    }

    fun handled() {
        _result.value = null
    }

    fun removeAll() {
        viewModelScope.launch { lending.removeAll() }
    }

    fun onPermissionAsking() = appLock.beginExternalFlow(ExternalFlow.PERMISSION_REQUEST)

    fun onPermissionAnswered() = appLock.endExternalFlow()
}

/** Confirms, asks for notifications if need be, lends and reports. Returns what a Lend button calls. */
@Composable
fun rememberLendOut(onStarted: () -> Unit = {}, viewModel: LendViewModel = hiltViewModel()): (Set<ItemId>) -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf<List<ItemId>?>(null) }
    var waiting by remember { mutableStateOf<List<ItemId>?>(null) }
    // Lending goes ahead either way: without notifications, Nook's own banner takes the copies back.
    val permission = rememberLauncherForActivityResult(RequestPermission()) {
        viewModel.onPermissionAnswered()
        waiting?.let(viewModel::lend)
        waiting = null
    }

    LaunchedEffect(result) {
        val (count, total) = result ?: return@LaunchedEffect
        val message = resources.getString(if (count == total) R.string.lend_done else R.string.lend_partly)
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        viewModel.handled()
    }

    asking?.let { ids ->
        ConfirmSheet(
            title = pluralStringResource(R.plurals.lend_title, ids.size, ids.size),
            text = stringResource(R.string.lend_body),
            confirmLabel = stringResource(R.string.lend_confirm),
            onConfirm = {
                asking = null
                onStarted()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    waiting = ids
                    viewModel.onPermissionAsking()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.lend(ids)
                }
            },
            onDismiss = { asking = null }
        )
    }
    progress?.let { SendingDialog(it, viewModel::cancel) }

    return { asking = it.toList() }
}
