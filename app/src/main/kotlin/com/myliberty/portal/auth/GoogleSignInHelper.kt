package com.myliberty.portal.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.myliberty.portal.R

/**
 * Launches Android's native Google Sign-In popup (Credential Manager) and returns
 * the Google ID token to sign into Firebase Auth.
 */
object GoogleSignInHelper {

    suspend fun requestGoogleIdToken(context: Context): Result<String> = runCatching {
        val webClientId = context.getString(R.string.default_web_client_id)
        val credentialManager = CredentialManager.create(context)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val response = credentialManager.getCredential(
            request = request,
            context = context
        )
        val googleCredential = GoogleIdTokenCredential.createFrom(response.credential.data)
        googleCredential.idToken
    }.recoverCatching { throwable ->
        when (throwable) {
            is GetCredentialCancellationException ->
                throw IllegalStateException("Google Sign-In was cancelled.")
            is NoCredentialException ->
                throw IllegalStateException("No Google account is signed in on this device yet. Add a Google account in Android Settings or use Email/Password.")
            else -> throw throwable
        }
    }
}
