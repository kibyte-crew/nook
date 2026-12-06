package io.github.kibyte_crew.nook.ui.backup

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.common.Logger
import javax.inject.Inject

sealed interface AccountChoice {
    data class Chosen(val email: String) : AccountChoice

    /** [message] is null when the person simply backed out. */
    data class None(val message: Int?) : AccountChoice
}

/** Google's own account chooser. */
class GoogleAccountChooser @Inject constructor(private val config: AppConfig, private val logger: Logger) {
    /** [activity] is only used while the chooser is up. */
    suspend fun choose(activity: Activity): AccountChoice {
        if (config.googleWebClientId.isEmpty()) return AccountChoice.None(R.string.backup_not_set_up)
        return try {
            val option = GetSignInWithGoogleOption.Builder(config.googleWebClientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                AccountChoice.Chosen(GoogleIdTokenCredential.createFrom(credential.data).id)
            } else {
                AccountChoice.None(R.string.backup_failed)
            }
        } catch (_: GetCredentialCancellationException) {
            AccountChoice.None(null)
        } catch (_: NoCredentialException) {
            AccountChoice.None(R.string.backup_no_account)
        } catch (e: GetCredentialException) {
            logger.w(TAG, "Sign-in failed: ${e.type}")
            AccountChoice.None(R.string.backup_failed)
        } catch (e: GoogleIdTokenParsingException) {
            logger.w(TAG, "Sign-in answer not understood", e)
            AccountChoice.None(R.string.backup_failed)
        }
    }

    private companion object {
        const val TAG = "NookDrive"
    }
}
