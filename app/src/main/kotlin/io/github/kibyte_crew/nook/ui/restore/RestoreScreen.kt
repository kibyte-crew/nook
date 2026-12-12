package io.github.kibyte_crew.nook.ui.restore

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.countUp
import io.github.kibyte_crew.nook.ui.lock.findFragmentActivity
import io.github.kibyte_crew.nook.ui.onboarding.DotField
import io.github.kibyte_crew.nook.ui.onboarding.FirstRunButton
import io.github.kibyte_crew.nook.ui.onboarding.FirstRunLink
import io.github.kibyte_crew.nook.ui.onboarding.FirstRunRow
import io.github.kibyte_crew.nook.ui.onboarding.MarqueeBand
import io.github.kibyte_crew.nook.ui.onboarding.Note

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

    RestoreLayout(step, onBack, { activity?.let(viewModel::connect) }, viewModel::restoreNow)
}

/** The first run's look: moving words over the top of the screen, the step below, its buttons at the foot. */
@Composable
private fun RestoreLayout(step: RestoreStep, onBack: () -> Unit, onConnect: () -> Unit, onRestore: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Volt.Background)) {
        val band = maxHeight * BAND_SHARE - WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        DotField(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            MarqueeBand(stringArrayResource(step.words()), Modifier.fillMaxWidth().height(band))
            // As on the first run: the step rests just above its buttons, and large text scrolls.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        PAGE_WIDTH.padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) { Step(step) }
                }
            }
            Footer(step, onBack, onConnect, onRestore)
        }
    }
}

private fun RestoreStep.words() = when (this) {
    is RestoreStep.Start -> R.array.restore_marquee_start
    RestoreStep.Looking -> R.array.restore_marquee_looking
    is RestoreStep.Found -> R.array.restore_marquee_found
    is RestoreStep.Restoring -> R.array.restore_marquee_working
    is RestoreStep.Done -> R.array.restore_marquee_done
}

@Composable
private fun Step(step: RestoreStep) {
    val title = when (step) {
        is RestoreStep.Done -> R.string.restore_done_title
        RestoreStep.Looking -> R.string.restore_looking
        is RestoreStep.Found -> R.string.restore_found_title
        else -> R.string.restore_title
    }
    VoltHeading(stringResource(title), size = 44.sp)
    when (step) {
        is RestoreStep.Start -> {
            Note(stringResource(R.string.restore_intro))
            step.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
        RestoreStep.Looking -> LinearProgressIndicator(BAR, strokeCap = StrokeCap.Round)
        is RestoreStep.Found -> {
            val at = step.backup.copiedAt
            Column {
                FirstRunRow(
                    step.backup.phone ?: stringResource(R.string.restore_unknown_phone),
                    stringResource(R.string.restore_found_at, Format.date(at), Format.time(at))
                )
                FirstRunRow(stringResource(R.string.restore_takeover_title), stringResource(R.string.restore_warning))
            }
        }
        is RestoreStep.Restoring -> {
            Note(stringResource(R.string.restore_working))
            BigNumber(stringResource(R.string.restore_percent, (step.progress * PERCENT).toInt()))
            LinearProgressIndicator(progress = { step.progress }, modifier = BAR, strokeCap = StrokeCap.Round)
        }
        is RestoreStep.Done -> Restored(step.report.restored, step.report.missing)
    }
}

@Composable
private fun Restored(count: Int, missing: Int) {
    var counted by rememberSaveable { mutableStateOf(false) }
    val shown = countUp(count.toLong(), counted) { counted = true }
    // Read out as the number it ends on.
    BigNumber(shown.toString(), Modifier.clearAndSetSemantics { text = AnnotatedString(count.toString()) })
    Note(pluralStringResource(R.plurals.restore_done_label, count))
    if (missing > 0) {
        Column {
            FirstRunRow(
                pluralStringResource(R.plurals.restore_missing, missing, missing),
                stringResource(R.string.restore_missing_body)
            )
        }
    }
}

@Composable
private fun Footer(step: RestoreStep, onBack: () -> Unit, onConnect: () -> Unit, onRestore: (String) -> Unit) {
    Column(
        PAGE_WIDTH.padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (step) {
            is RestoreStep.Start -> {
                FirstRunButton(stringResource(R.string.backup_connect), onConnect)
                FirstRunLink(stringResource(R.string.action_back), onBack)
            }
            is RestoreStep.Found -> {
                FirstRunButton(stringResource(R.string.restore_confirm), { onRestore(step.email) })
                FirstRunLink(stringResource(R.string.action_cancel), onBack)
            }
            is RestoreStep.Done -> FirstRunButton(stringResource(R.string.restore_continue), onBack)
            RestoreStep.Looking, is RestoreStep.Restoring -> Unit
        }
    }
}

@Composable
private fun BigNumber(text: String, modifier: Modifier = Modifier) {
    VoltHeading(text, modifier, size = 112.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
}

private val PAGE_WIDTH = Modifier.widthIn(max = 480.dp).fillMaxWidth()
private val BAR = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
private const val BAND_SHARE = 0.4f
private const val PERCENT = 100
