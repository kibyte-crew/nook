package io.github.kibyte_crew.nook.ui.lock

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.LockArt
import io.github.kibyte_crew.nook.ui.designsystem.LockHeading
import io.github.kibyte_crew.nook.ui.designsystem.LockPage
import io.github.kibyte_crew.nook.ui.designsystem.LockPoint
import io.github.kibyte_crew.nook.ui.designsystem.LockTiles
import io.github.kibyte_crew.nook.ui.designsystem.PinCard
import io.github.kibyte_crew.nook.ui.designsystem.PinPad
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import io.github.kibyte_crew.nook.ui.designsystem.WarningAmber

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
        Box(Modifier.safeDrawingPadding()) {
            when (state.step) {
                UnlockStep.DEVICE_AUTH -> DeviceAuthStep(
                    state.deviceAuthFailed,
                    state.autoLock,
                    onUnlock = ::showPrompt
                )
                UnlockStep.PIN -> PinStep(state, viewModel)
            }
        }
    }

    if (state.showForgotPin) ForgotPinSheet(state.notBackedUpCount) { viewModel.showForgotPin(false) }
}

@Composable
private fun DeviceAuthStep(failed: Boolean, autoLock: Boolean, onUnlock: () -> Unit) {
    LockPage(
        content = {
            Spacer(Modifier.height(8.dp))
            LockArt()
            LockHeading(
                stringResource(R.string.unlock_locked),
                stringResource(if (failed) R.string.unlock_not_verified else R.string.unlock_locked_body)
            )
            Spacer(Modifier.height(28.dp))
            LockTiles(
                listOf(
                    LockPoint(
                        Icons.Outlined.Shield,
                        stringResource(R.string.lock_private_title),
                        stringResource(R.string.lock_private_body)
                    ),
                    LockPoint(
                        Icons.Outlined.Timer,
                        stringResource(R.string.lock_auto_title),
                        stringResource(if (autoLock) R.string.lock_auto_body else R.string.lock_auto_off)
                    ),
                    LockPoint(
                        Icons.Outlined.NoPhotography,
                        stringResource(R.string.lock_screenshots_title),
                        stringResource(R.string.lock_screenshots_body)
                    ),
                    LockPoint(
                        Icons.Outlined.Compress,
                        stringResource(R.string.lock_space_title),
                        stringResource(R.string.lock_space_body)
                    )
                )
            )
            Spacer(Modifier.height(24.dp))
        },
        bottom = {
            Button(onClick = onUnlock, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().height(54.dp)) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.unlock_action))
            }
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
            Spacer(Modifier.height(16.dp))
            Image(painterResource(R.drawable.app_art), contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(16.dp))
            LockHeading(stringResource(R.string.unlock_enter_pin), stringResource(R.string.unlock_pin_body))
            if (!state.deviceSecure) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.unlock_no_screen_lock),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(20.dp))
            PinCard(
                length = state.entered.length,
                isError = state.wrongAttempts > 0 && state.entered.isEmpty(),
                message = message
            )
            Spacer(Modifier.height(16.dp))
        },
        bottom = {
            PinPad(
                onDigit = viewModel::onDigit,
                onBackspace = viewModel::onBackspace,
                enabled = !locked && !state.verifying && !state.keyUnavailable
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { viewModel.showForgotPin(true) }) {
                Text(stringResource(R.string.unlock_forgot_pin))
            }
        }
    )
}

/** Explains the consequences. The reset itself is not built yet. */
@Composable
private fun ForgotPinSheet(notBackedUp: Int?, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.forgot_pin_title)) { close ->
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.forgot_pin_body))
            if (notBackedUp != null && notBackedUp > 0) {
                Text(
                    pluralStringResource(R.plurals.forgot_pin_not_backed_up, notBackedUp, notBackedUp),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(stringResource(R.string.forgot_pin_unavailable), style = MaterialTheme.typography.bodySmall)
        }
        SheetActions(stringResource(R.string.action_ok), { close(onDismiss) })
    }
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
