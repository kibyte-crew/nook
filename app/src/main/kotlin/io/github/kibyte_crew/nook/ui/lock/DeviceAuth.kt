package io.github.kibyte_crew.nook.ui.lock

import android.app.KeyguardManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import io.github.kibyte_crew.nook.R

/** Whether the phone has a screen lock for Nook to ask for. */
@Composable
fun deviceHasScreenLock(): Boolean =
    LocalContext.current.getSystemService(KeyguardManager::class.java).isDeviceSecure

/**
 * Returns a function that asks for the fingerprint or screen lock and calls [onResult]. Used to
 * prove it works before it is turned on, and to guard turning it off.
 */
@Composable
fun rememberDeviceAuth(onAsking: () -> Unit, onAnswered: () -> Unit): ((onResult: () -> Unit) -> Unit) {
    val activity = LocalContext.current.findFragmentActivity()
    val title = stringResource(R.string.unlock_prompt_title)
    val subtitle = stringResource(R.string.unlock_prompt_subtitle)
    return { onSuccess ->
        if (activity != null) {
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onAnswered()
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onAnswered()
                }
            )
            onAsking()
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                    .build()
            )
        }
    }
}
