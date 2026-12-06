package io.github.kibyte_crew.nook.data.auth

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.drive.DriveLayout
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Whether Nook may use its folder in the user's Drive. Tokens stay in memory and are never logged. */
sealed interface DriveGrant {
    data class Granted(val token: String) : DriveGrant

    /** Google wants the user to agree first, which needs a screen. */
    data class NeedsConsent(val consent: PendingIntent) : DriveGrant

    /** [code] is Google's status code, when it gave one. */
    data class Failed(val offline: Boolean, val code: Int? = null) : DriveGrant
}

/** Authorization for the `drive.appdata` scope. Google Play services keeps and renews the grant. */
@Singleton
class DriveAuth @Inject constructor(@ApplicationContext context: Context, private val logger: Logger) {
    private val client = Identity.getAuthorizationClient(context)

    private val scopes = listOf(Scope(DriveLayout.SCOPE))

    suspend fun authorize(email: String): DriveGrant {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
            .setAccount(account(email))
            .build()
        return try {
            grant(client.authorize(request).await())
        } catch (e: ApiException) {
            failed(e)
        }
    }

    /** Reads what came back from the consent screen. */
    fun resultOfConsent(data: Intent?): DriveGrant = try {
        grant(client.getAuthorizationResultFromIntent(data ?: Intent()))
    } catch (e: ApiException) {
        failed(e)
    }

    /** Forgets a token Drive refused, so the next [authorize] gets a new one. */
    suspend fun discard(token: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (e: ApiException) {
            failed(e)
        }
    }

    suspend fun revoke(email: String) {
        val request = RevokeAccessRequest.builder().setAccount(account(email)).setScopes(scopes).build()
        try {
            client.revokeAccess(request).await()
        } catch (e: ApiException) {
            failed(e)
        }
    }

    private fun account(email: String) = Account(email, "com.google")

    private fun grant(result: AuthorizationResult): DriveGrant {
        val consent = result.pendingIntent
        val token = result.accessToken
        return when {
            result.hasResolution() && consent != null -> DriveGrant.NeedsConsent(consent)
            token != null -> DriveGrant.Granted(token)
            else -> DriveGrant.Failed(offline = false)
        }
    }

    private fun failed(e: ApiException): DriveGrant.Failed {
        logger.w(TAG, "Authorization failed, code ${e.statusCode}")
        return DriveGrant.Failed(offline = e.statusCode == CommonStatusCodes.NETWORK_ERROR, code = e.statusCode)
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
        addOnSuccessListener { waiting.resume(it) }
        addOnFailureListener { waiting.resumeWithException(it) }
        addOnCanceledListener { waiting.cancel() }
    }

    private companion object {
        const val TAG = "NookDrive"
    }
}
