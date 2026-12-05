package io.github.kibyte_crew.nook.data.auth

/**
 * Google sign-in (Credential Manager) and Drive authorization (AuthorizationClient, scope
 * `drive.appdata`). Not implemented yet; silent token refresh from WorkManager still needs to be confirmed.
 */
interface DriveAuthorizer {
    /** Returns a fresh access token without UI, or null if the user must re-consent. */
    suspend fun accessTokenOrNull(): String?
}

sealed interface AuthError {
    data object Cancelled : AuthError

    data object NetworkError : AuthError

    data class Unknown(val throwable: Throwable) : AuthError
}
