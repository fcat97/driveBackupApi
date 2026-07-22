package dev.yellowbytes.libDriveBackupKtx.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.api.services.drive.DriveScopes
import dev.yellowbytes.libDriveBackupKtx.model.NotAuthorizedException
import dev.yellowbytes.libDriveBackupKtx.model.UserInfo
import dev.yellowbytes.libDriveBackupKtx.model.UserPermissionDeniedException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await

internal data class AuthState(val accessToken: String, val userInfo: UserInfo)

/**
 * Handles sign-in (Credential Manager) and Drive-scope authorization
 * (AuthorizationClient). Interactive consent resolutions are launched through
 * [AuthResolutionActivity].
 */
internal class DriveAuthenticator(
    private val context: Context,
    private val webClientId: String,
) {
    private val credentialManager = CredentialManager.create(context)
    private val authorizationClient = Identity.getAuthorizationClient(context)
    private val driveScope = Scope(DriveScopes.DRIVE_APPDATA)

    @Volatile
    private var cachedUser: UserInfo? = null

    fun cachedUser(): UserInfo? = cachedUser

    /** Interactive: sign in, then authorize the Drive appdata scope. */
    suspend fun signIn(activity: Activity): AuthState {
        val user = requestGoogleId(activity)
        val token = authorize(activity, allowInteractive = true)
        cachedUser = user
        return AuthState(token, user)
    }

    /** Non-interactive token refresh. Throws [NotAuthorizedException] if consent is needed. */
    suspend fun refreshSilently(): AuthState {
        val user = cachedUser ?: throw NotAuthorizedException()
        val token = authorize(activity = null, allowInteractive = false)
        return AuthState(token, user)
    }

    fun signOut() {
        cachedUser = null
        // Credential state clears via CredentialManager on the next request; nothing else to revoke here.
    }

    private suspend fun requestGoogleId(activity: Activity): UserInfo {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        try {
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val gid = GoogleIdTokenCredential.createFrom(cred.data)
                return UserInfo(email = gid.id, name = gid.displayName)
            }
            throw UserPermissionDeniedException("Unexpected credential type")
        } catch (e: GetCredentialException) {
            throw UserPermissionDeniedException(e.message ?: "Sign-in cancelled")
        }
    }

    /**
     * Authorize the Drive appdata scope. When [allowInteractive] and the result
     * carries a resolution PendingIntent, launch it via [AuthResolutionActivity].
     */
    private suspend fun authorize(activity: Activity?, allowInteractive: Boolean): String {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

        val result: AuthorizationResult = authorizationClient.authorize(request).await()

        if (result.hasResolution()) {
            if (!allowInteractive || activity == null) throw NotAuthorizedException()
            val sender = result.pendingIntent!!.intentSender
            val data = launchResolution(activity, sender)
                ?: throw UserPermissionDeniedException("Consent cancelled")
            val resolved = authorizationClient.getAuthorizationResultFromIntent(data)
            return resolved.accessToken ?: throw UserPermissionDeniedException("No access token")
        }

        return result.accessToken ?: throw NotAuthorizedException()
    }

    private suspend fun launchResolution(
        activity: Activity,
        sender: IntentSender,
    ): Intent? = suspendCancellableCoroutine { cont ->
        AuthResolutionActivity.pending = cont
        cont.invokeOnCancellation { AuthResolutionActivity.pending = null }
        activity.startActivity(AuthResolutionActivity.intent(activity, sender))
    }
}
