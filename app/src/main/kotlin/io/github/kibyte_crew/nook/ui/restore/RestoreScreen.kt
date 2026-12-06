package io.github.kibyte_crew.nook.ui.restore

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.SuccessGreen
import io.github.kibyte_crew.nook.ui.designsystem.backdrop
import io.github.kibyte_crew.nook.ui.lock.findFragmentActivity
import io.github.kibyte_crew.nook.ui.onboarding.InfoCard

/** First run on a new phone: connect, see what was found, bring it back. */
@Composable
fun RestoreScreen(onBack: () -> Unit, viewModel: RestoreViewModel = hiltViewModel()) {
    val step by viewModel.step.collectAsStateWithLifecycle()
    val pending by viewModel.consent.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val consent = rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.onConsent(it.data) }
    LaunchedEffect(pending) {
        pending?.let {
            viewModel.consentShown()
            consent.launch(IntentSenderRequest.Builder(it.intentSender).build())
        }
    }
    val working = step is RestoreStep.Restoring
    // Leaving would stop it partway.
    BackHandler(enabled = working) {}
    val view = LocalView.current
    DisposableEffect(view, working) {
        view.keepScreenOn = working
        onDispose { view.keepScreenOn = false }
    }

    Column(
        Modifier.fillMaxSize().backdrop().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        val colors = MaterialTheme.colorScheme
        val done = step is RestoreStep.Done
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(colors.surfaceContainerHighest),
            Alignment.Center
        ) {
            if (step is RestoreStep.Looking) {
                CircularProgressIndicator(Modifier.size(40.dp))
            } else {
                Icon(
                    if (done) Icons.Rounded.Check else Icons.Outlined.CloudDownload,
                    null,
                    Modifier.size(44.dp),
                    if (done) SuccessGreen else colors.primary
                )
            }
        }
        Text(
            stringResource(if (done) R.string.restore_done_title else R.string.restore_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        val wide = Modifier.widthIn(max = 480.dp).fillMaxWidth().height(52.dp)
        when (val now = step) {
            is RestoreStep.Start -> {
                Message(stringResource(R.string.restore_intro))
                now.error?.let { Text(stringResource(it), color = colors.error, textAlign = TextAlign.Center) }
                Button(onClick = { activity?.let(viewModel::connect) }, modifier = wide) {
                    Text(stringResource(R.string.backup_connect))
                }
                TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
            }
            RestoreStep.Looking -> Message(stringResource(R.string.restore_looking))
            is RestoreStep.Found -> {
                val at = now.backup.copiedAt
                InfoCard(
                    Icons.Outlined.PhoneAndroid,
                    now.backup.phone ?: stringResource(R.string.restore_unknown_phone),
                    stringResource(R.string.restore_found_at, Format.date(at), Format.time(at))
                )
                InfoCard(Icons.Outlined.SwapHoriz, R.string.restore_found_title, R.string.restore_warning)
                Button(onClick = { viewModel.restoreNow(now.email) }, modifier = wide) {
                    Text(stringResource(R.string.restore_confirm))
                }
                TextButton(onClick = onBack) { Text(stringResource(R.string.action_cancel)) }
            }
            is RestoreStep.Restoring -> {
                Message(stringResource(R.string.restore_working))
                LinearProgressIndicator(
                    progress = { now.progress },
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().height(8.dp).clip(CircleShape),
                    strokeCap = StrokeCap.Round
                )
            }
            is RestoreStep.Done -> {
                val count = now.report.restored
                InfoCard(
                    Icons.Outlined.CloudDone,
                    pluralStringResource(R.plurals.restore_done, count, count),
                    stringResource(R.string.restore_done_welcome)
                ) { Icon(Icons.Rounded.Check, null, tint = SuccessGreen) }
                if (now.report.missing > 0) {
                    val missing = now.report.missing
                    InfoCard(
                        Icons.Outlined.ErrorOutline,
                        pluralStringResource(R.plurals.restore_missing, missing, missing),
                        stringResource(R.string.restore_missing_body)
                    )
                }
                Button(onClick = onBack, modifier = wide) { Text(stringResource(R.string.restore_continue)) }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 480.dp)
    )
}
