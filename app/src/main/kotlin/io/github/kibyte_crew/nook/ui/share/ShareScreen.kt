package io.github.kibyte_crew.nook.ui.share

import android.app.KeyguardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LocalAccentBrush
import io.github.kibyte_crew.nook.ui.designsystem.LocalAppLogo
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.QualityPicker
import io.github.kibyte_crew.nook.ui.designsystem.censor
import io.github.kibyte_crew.nook.ui.designsystem.gliding
import io.github.kibyte_crew.nook.ui.importer.importSummaryText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val CLOSE_AFTER_SUCCESS_MS = 1_400L

/** Preparing quicker than this shows nothing, so there is no flash of a spinner. */
private const val SPINNER_AFTER_MS = 400L

private enum class Step { PREPARING, READY, ADDING, DONE, MESSAGE }

private fun ShareState.step() = when (this) {
    ShareState.Starting, is ShareState.Copying -> Step.PREPARING
    is ShareState.Ready -> Step.READY
    is ShareState.Importing -> Step.ADDING
    is ShareState.Finished, is ShareState.Compressing -> Step.DONE
    ShareState.NotSetUp, is ShareState.NothingToAdd -> Step.MESSAGE
}

/**
 * A sheet over the app that is sharing: preview, Add (with the fingerprint where the phone has a
 * lock), one short progress bar, then it leaves by itself. Compression carries on in the background.
 */
@Composable
fun ShareScreen(viewModel: ShareViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val importing = state is ShareState.Importing
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()

    // Slides away before the activity goes, rather than vanishing.
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { shown.targetState = false }
    val finish by rememberUpdatedState(onClose)
    LaunchedEffect(shown.isIdle, shown.currentState) {
        if (shown.isIdle && !shown.currentState && !shown.targetState) finish()
    }

    AskNotificationPermission(
        needed = (state as? ShareState.Compressing)?.summary?.queuedVideos == true,
        onAsking = viewModel::onPermissionAsking,
        onAnswered = viewModel::onPermissionAnswered
    )

    // Leaving mid-import would stop it halfway.
    BackHandler { if (!importing) close() }

    Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        AnimatedVisibility(shown, enter = fadeIn(tween(MOTION_MS)), exit = fadeOut(tween(MOTION_MS))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(interactionSource = null, indication = null, enabled = !importing, onClick = close)
            )
        }
        AnimatedVisibility(
            shown,
            enter = slideInVertically(tween(MOTION_MS)) { it },
            exit = slideOutVertically(tween(MOTION_MS)) { it }
        ) {
            Sheet {
                AnimatedContent(
                    state,
                    contentKey = { it.step() },
                    transitionSpec = { fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)) },
                    label = "step"
                ) { s ->
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (s) {
                            ShareState.Starting, is ShareState.Copying -> Preparing(close)
                            is ShareState.Ready -> ReadyContent(s.batch, defaultQuality, viewModel::add, close)
                            is ShareState.Importing -> Adding(s.done, s.total)
                            is ShareState.Finished -> Done(s.summary, note = null, closes = true, close)
                            is ShareState.Compressing -> Compressing(s, close)
                            ShareState.NotSetUp -> Message(stringResource(R.string.share_not_set_up), close)
                            is ShareState.NothingToAdd -> Message(
                                if (s.failed > 0) {
                                    pluralStringResource(R.plurals.share_unreadable, s.failed, s.failed)
                                } else {
                                    stringResource(R.string.share_nothing)
                                },
                                close
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sheet(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        contentColor = colors.onSurface,
        // Touches on the sheet must not reach the scrim behind it.
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
            .clickable(interactionSource = null, indication = null) {}
    ) {
        Column(
            // Solid underneath: this sits over another app, which must not show through.
            Modifier
                .background(colors.surface)
                .background(colors.surfaceContainer)
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(Modifier.width(36.dp).height(4.dp).background(colors.outlineVariant, CircleShape))
            content()
        }
    }
}

@Composable
private fun Header(subtitle: String?, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(LocalAppLogo.current), contentDescription = null, modifier = Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.share_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun Preparing(onClose: () -> Unit) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_AFTER_MS)
        slow = true
    }
    Header(if (slow) stringResource(R.string.share_preparing) else null, onClose)
    Box(Modifier.height(96.dp), Alignment.Center) {
        if (slow) CircularProgressIndicator()
    }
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

    Header("$countText · ${Format.bytes(batch.entries.sumOf { it.copy.sizeBytes })}", onClose)
    val single = batch.entries.singleOrNull()
    if (single != null) {
        Preview(single, Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(240.dp))
    } else {
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 24.dp)
        ) {
            items(batch.entries, key = { it.itemId.value }) { Preview(it, Modifier.size(128.dp, 164.dp)) }
        }
    }
    if (batch.failed > 0) {
        Text(
            pluralStringResource(R.plurals.share_unreadable, batch.failed, batch.failed),
            color = MaterialTheme.colorScheme.error
        )
    }
    QualityPicker(quality, { chosen = it }, Modifier.padding(horizontal = 24.dp))
    Button(onClick = ::confirm, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).heightIn(min = 56.dp)) {
        if (secure) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            pluralStringResource(R.plurals.share_add_count, count, count),
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun Preview(entry: StagedEntry, modifier: Modifier) {
    val context = LocalContext.current
    val video = entry.kind == ItemKind.VIDEO
    val censored = LocalCensored.current
    val request = remember(entry.itemId, censored) {
        ImageRequest.Builder(context)
            .data(entry.copy.file)
            .censor(censored)
            .apply { if (video) decoderFactory(VideoFrameDecoder.Factory()) }
            .build()
    }
    Box(
        modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = entry.sourceName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().censor(censored)
        )
        if (video) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_video),
                tint = Color.White,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(8.dp)
            )
        }
    }
}

@Composable
private fun Adding(done: Int, total: Int) {
    Text(
        pluralStringResource(R.plurals.share_adding, total, total),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 20.dp)
    )
    val fraction = gliding(if (total == 0) 0f else done.toFloat() / total)
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp).height(8.dp)
    )
}

/**
 * Photos compress on without this sheet. A video can only start while Nook is on screen, so the
 * sheet waits until one has, unless battery or heat is holding it back.
 */
@Composable
private fun Compressing(state: ShareState.Compressing, onClose: () -> Unit) {
    val progress = state.progress
    val videosWaiting = state.summary.queuedVideos && !state.videoStarted && !progress.finished
    val held = progress.waitingForBattery != null || progress.pausedForHeat
    val note = when {
        videosWaiting && held -> R.string.share_video_later
        videosWaiting -> R.string.share_video_starting
        progress.finished -> null
        else -> R.string.share_background
    }
    Done(state.summary, note, closes = !videosWaiting, onClose)
}

/** Closes itself when [closes] and there is nothing that needs reading. */
@Composable
private fun Done(summary: ImportSummary, note: Int?, closes: Boolean, onClose: () -> Unit) {
    val clean = !summary.hasNotes ||
        summary.failed == 0 &&
        summary.unsupported == 0 &&
        !summary.stoppedForSpace &&
        summary.alreadyInVault == 0 &&
        summary.inTrash == 0
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (clean && closes) {
        LaunchedEffect(Unit) {
            // Not while a permission question is on top.
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            delay(CLOSE_AFTER_SUCCESS_MS)
            onClose()
        }
    }
    if (clean) SuccessMark()
    Text(
        importSummaryText(summary),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 24.dp)
    )
    if (note != null) {
        Text(
            stringResource(note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
    if (!clean || !closes) TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
}

@Composable
private fun SuccessMark() {
    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.size(80.dp), Alignment.Center) {
        AnimatedVisibility(
            appear,
            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), 0.4f)
        ) {
            Box(Modifier.size(80.dp).clip(CircleShape).background(LocalAccentBrush.current), Alignment.Center) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

@Composable
private fun Message(text: String, onClose: () -> Unit) {
    Header(null, onClose)
    Text(text, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
    TextButton(onClick = onClose) { Text(stringResource(R.string.action_ok)) }
}
