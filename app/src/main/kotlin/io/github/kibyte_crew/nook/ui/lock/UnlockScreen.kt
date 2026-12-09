package io.github.kibyte_crew.nook.ui.lock

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.navigation.enterScreen
import io.github.kibyte_crew.nook.navigation.exitScreen
import io.github.kibyte_crew.nook.ui.designsystem.LockHeading
import io.github.kibyte_crew.nook.ui.designsystem.LockPage
import io.github.kibyte_crew.nook.ui.designsystem.PinBars
import io.github.kibyte_crew.nook.ui.designsystem.PinPad
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.WarningAmber
import io.github.kibyte_crew.nook.ui.designsystem.headlineSize
import io.github.kibyte_crew.nook.ui.designsystem.tightLines
import io.github.kibyte_crew.nook.ui.settings.label

/** Full-screen, opaque unlock. */
@Composable
fun UnlockScreen(viewModel: UnlockViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val promptTitle = stringResource(R.string.unlock_prompt_title)
    val promptSubtitle = stringResource(R.string.unlock_prompt_subtitle)

    fun showPrompt() {
        val act = activity ?: return
        val prompt = BiometricPrompt(
            act,
            ContextCompat.getMainExecutor(act),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                    viewModel.onDeviceAuthSucceeded()

                override fun onAuthenticationFailed() = viewModel.onDeviceAuthRejected()

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                    viewModel.onDeviceAuthFailed()
            }
        )
        // Weak biometrics are fine (nothing is encrypted with them); falls back to screen lock.
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(promptTitle)
            .setSubtitle(promptSubtitle)
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Locking happens while the app is leaving, so the prompt waits until it is back on screen.
    LaunchedEffect(state.step) {
        if (state.step == UnlockStep.DEVICE_AUTH && !state.deviceAuthFailed) lifecycle.withResumed { showPrompt() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.restart()
    }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.background(Volt.Background).safeDrawingPadding()) {
            AnimatedContent(
                state.step,
                transitionSpec = { enterScreen(slide = true) togetherWith exitScreen(slide = false) },
                label = "step"
            ) { step ->
                when (step) {
                    UnlockStep.LOADING -> Box(Modifier.fillMaxSize())
                    UnlockStep.DEVICE_AUTH -> DeviceAuthStep(
                        state,
                        onUnlock = ::showPrompt
                    )
                    UnlockStep.PIN -> PinStep(state, viewModel)
                }
            }
        }
    }
}

/** The small "locked" mark at the top of both lock screens. */
@Composable
private fun LockedLabel() {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        VoltLabel(stringResource(R.string.unlock_locked), color = MaterialTheme.colorScheme.primary, bold = true)
    }
}

/** The word of the headline that takes the accent. */
private const val ACCENT_LINE = 2
private const val UNLOCK_HEADLINE_SP = 92f

@Composable
private fun DeviceAuthStep(state: UnlockState, onUnlock: () -> Unit) {
    LockPage(
        content = {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                VoltLabel(
                    stringResource(R.string.unlock_locked),
                    color = MaterialTheme.colorScheme.primary,
                    bold = true
                )
            }
            Spacer(Modifier.height(56.dp))
            // Read as one heading, drawn a word to a line.
            val headline = stringArrayResource(R.array.unlock_headline).toList()
            val headlineSize = headlineSize(headline, UNLOCK_HEADLINE_SP)
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
                headline.forEachIndexed { index, line ->
                    VoltHeading(
                        line,
                        Modifier.tightLines(),
                        size = headlineSize,
                        color = if (index == ACCENT_LINE) MaterialTheme.colorScheme.primary else Volt.Text
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            // A failed attempt is said under the heading.
            val failed = state.deviceAuthFailed
            Text(
                stringResource(if (failed) R.string.unlock_not_verified else R.string.unlock_locked_body),
                color = if (failed) Volt.Destructive else Volt.TextDim,
                modifier = Modifier.fillMaxWidth()
            )
        },
        bottom = {
            VoltButton(
                stringResource(R.string.unlock_action),
                onUnlock,
                Modifier.fillMaxWidth(),
                icon = Icons.Outlined.Fingerprint,
                big = true
            )
            Spacer(Modifier.height(14.dp))
            VoltLabel(
                stringResource(R.string.unlock_auto_lock, stringResource(state.autoLockDelay.label())),
                Modifier.fillMaxWidth(),
                align = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    )
}

@Composable
private fun PinStep(state: UnlockState, viewModel: UnlockViewModel) {
    val locked = state.lockoutRemainingMs > 0
    val message = when {
        state.keyUnavailable -> stringResource(R.string.unlock_key_unavailable)
        locked -> stringResource(R.string.unlock_lockout, formatCountdown(state.lockoutRemainingMs))
        state.wrongAttempts > 0 && state.attemptsBeforeDelay != null ->
            pluralStringResource(
                R.plurals.unlock_wrong_pin_attempts,
                state.attemptsBeforeDelay,
                state.attemptsBeforeDelay
            )
        state.wrongAttempts > 0 -> stringResource(R.string.unlock_wrong_pin)
        else -> ""
    }
    LockPage(
        content = {
            LockedLabel()
            Spacer(Modifier.height(40.dp))
            LockHeading(
                stringResource(R.string.unlock_enter_pin),
                stringResource(R.string.unlock_pin_body),
                problem = message
            )
            if (!state.deviceSecure) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.unlock_no_screen_lock),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(20.dp))
            PinBars(
                length = state.entered.length,
                isError = state.wrongAttempts > 0 && state.entered.isEmpty(),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(Modifier.height(16.dp))
        },
        bottom = {
            PinPad(
                onDigit = viewModel::onDigit,
                onBackspace = viewModel::onBackspace,
                enabled = !locked && !state.verifying && !state.keyUnavailable
            )
        }
    )
}

@Composable
private fun formatCountdown(ms: Long): String {
    val seconds = ((ms + 999) / 1000).toInt()
    return if (seconds < 60) {
        pluralStringResource(R.plurals.duration_seconds, seconds, seconds)
    } else {
        val minutes = (seconds + 59) / 60
        pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
    }
}

internal tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
