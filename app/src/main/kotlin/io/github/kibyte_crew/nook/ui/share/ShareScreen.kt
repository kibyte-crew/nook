package io.github.kibyte_crew.nook.ui.share

import android.app.KeyguardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.video.VideoFrameDecoder
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.ImportSummary
import io.github.kibyte_crew.nook.data.repository.StagedBatch
import io.github.kibyte_crew.nook.data.repository.StagedEntry
import io.github.kibyte_crew.nook.ui.designsystem.AskNotificationPermission
import io.github.kibyte_crew.nook.ui.designsystem.CompressionStatus
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.QualityPicker
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import io.github.kibyte_crew.nook.ui.importer.importSummaryText
import kotlinx.coroutines.delay

private const val CLOSE_AFTER_SUCCESS_MS = 1_400L
private const val CLOSE_AFTER_RESULT_MS = 2_500L

/**
 * A sheet over the app that is sharing. Add asks for the fingerprint and then adds; Cancel closes.
 * While photos are compressed it stays until done or closed.
 */
@Composable
fun ShareScreen(viewModel: ShareViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val importing = state is ShareState.Importing
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()

    AskNotificationPermission(
        needed = (state as? ShareState.Compressing)?.summary?.queuedVideos == true,
        onAsking = viewModel::onPermissionAsking,
        onAnswered = viewModel::onPermissionAnswered
    )

    // Leaving mid-import would stop it halfway.
    BackHandler(enabled = importing) {}

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = null, indication = null, enabled = !importing, onClick = onClose),
        Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            // Touches on the sheet must not reach the scrim behind it.
            modifier = Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null) {}
        ) {
            Column(
                Modifier.animateContentSize().navigationBarsPadding().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(Modifier.width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
                when (val s = state) {
                    ShareState.Starting -> Progress(null, 0f)
                    ShareState.NotSetUp -> Message(stringResource(R.string.share_not_set_up), onClose)
                    is ShareState.NothingToAdd -> Message(
                        if (s.failed > 0) {
                            pluralStringResource(R.plurals.share_unreadable, s.failed, s.failed)
                        } else {
                            stringResource(R.string.share_nothing)
                        },
                        onClose
                    )
                    is ShareState.Copying ->
                        Progress(stringResource(R.string.share_copying, s.done, s.total), fraction(s.done, s.total))
                    is ShareState.Ready -> ReadyContent(s.batch, defaultQuality, viewModel::add, onClose)
                    is ShareState.Importing -> Progress(
                        stringResource(R.string.import_progress, (s.done + 1).coerceAtMost(s.total), s.total),
                        fraction(s.done, s.total)
                    )
                    is ShareState.Finished -> FinishedContent(s.summary, onClose)
                    is ShareState.Compressing -> CompressingContent(s, onClose)
                }
            }
        }
    }
}

private fun fraction(done: Int, total: Int) = if (total == 0) 0f else done.toFloat() / total

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Progress(label: String?, fraction: Float) {
    Title(stringResource(R.string.share_title))
    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp))
    Text(label.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Message(text: String, onClose: () -> Unit) {
    Title(stringResource(R.string.share_title))
    Text(text, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
    SheetActions(stringResource(R.string.action_ok), onClose)
}

@Composable
private fun ReadyContent(
    batch: StagedBatch,
    defaultQuality: MediaQuality,
    onAuthorised: (MediaQuality) -> Unit,
    onClose: () -> Unit
) {
    var chosen by remember { mutableStateOf<MediaQuality?>(null) }
    val quality = chosen ?: defaultQuality
    val context = LocalContext.current
    val activity = LocalActivity.current as? FragmentActivity
    // Without any screen lock there is nothing to ask for; the button alone confirms.
    val secure = remember { context.getSystemService(KeyguardManager::class.java).isDeviceSecure }
    val count = batch.entries.size
    val countText = pluralStringResource(R.plurals.item_count, count, count)
    val promptTitle = stringResource(R.string.share_title)

    fun confirm() {
        if (!secure) {
            onAuthorised(quality)
            return
        }
        val host = activity ?: return
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                    onAuthorised(quality)
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(promptTitle)
                .setSubtitle(countText)
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build()
        )
    }

    Title(promptTitle)
    Text(
        "$countText · ${Format.bytes(batch.entries.sumOf { it.copy.sizeBytes })}",
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LazyRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp)
    ) {
        items(batch.entries, key = { it.itemId.value }) { Preview(it) }
    }
    if (batch.failed > 0) {
        Text(
            pluralStringResource(R.plurals.share_unreadable, batch.failed, batch.failed),
            color = MaterialTheme.colorScheme.error
        )
    }
    QualityPicker(quality, { chosen = it }, Modifier.padding(horizontal = 24.dp))
    SheetActions(
        confirmLabel = stringResource(R.string.share_add),
        onConfirm = ::confirm,
        onCancel = onClose,
        confirmIcon = Icons.Outlined.Fingerprint.takeIf { secure }
    )
}

@Composable
private fun CompressingContent(state: ShareState.Compressing, onClose: () -> Unit) {
    val summary = state.summary
    val clean = summary.failed == 0 &&
        summary.unsupported == 0 &&
        !summary.stoppedForSpace &&
        summary.alreadyInVault == 0 &&
        summary.inTrash == 0
    CompressionStatus(state.progress)
    if (!clean) Text(importSummaryText(summary), textAlign = TextAlign.Center)
    // Stays open if something wasn't compressed, so the reasons can be read.
    if (state.progress.finished && clean && state.progress.skipped.isEmpty()) {
        LaunchedEffect(Unit) {
            delay(CLOSE_AFTER_RESULT_MS)
            onClose()
        }
    }
    SheetActions(stringResource(R.string.action_close), onClose)
}

@Composable
private fun Preview(entry: StagedEntry) {
    val context = LocalContext.current
    val video = entry.kind == ItemKind.VIDEO
    val request = remember(entry.itemId) {
        ImageRequest.Builder(context)
            .data(entry.copy.file)
            .apply { if (video) decoderFactory(VideoFrameDecoder.Factory()) }
            .build()
    }
    Box(
        Modifier
            .size(112.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = entry.sourceName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (video) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_video),
                tint = Color.White,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(6.dp)
            )
        }
    }
}

@Composable
private fun FinishedContent(summary: ImportSummary, onClose: () -> Unit) {
    val clean = summary.failed == 0 && summary.unsupported == 0 && !summary.stoppedForSpace
    // Nothing needs reading when everything worked, so the sheet gets out of the way by itself.
    if (clean) {
        LaunchedEffect(Unit) {
            delay(CLOSE_AFTER_SUCCESS_MS)
            onClose()
        }
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
    }
    Text(importSummaryText(summary), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    if (!clean) SheetActions(stringResource(R.string.action_ok), onClose)
}
