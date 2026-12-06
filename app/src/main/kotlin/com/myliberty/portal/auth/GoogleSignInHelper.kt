package com.myliberty.portal.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.myliberty.portal.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Launches Android's native Sign-In with Google dialog (Jetpack Credential Manager)
 * using GetSignInWithGoogleOption so users can either pick an existing Google account
 * or add one directly on the spot, then returns the Google ID token for Firebase Auth.
 */
object GoogleSignInHelper {

    private const val TAG = "MyLibertyAuth"

    sealed interface GoogleSignInResult {
        data class Success(val idToken: String) : GoogleSignInResult
        data object Cancelled : GoogleSignInResult
        data class Failure(val message: String) : GoogleSignInResult
    }

    suspend fun requestGoogleIdToken(context: Context): GoogleSignInResult {
        val webClientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Missing default_web_client_id resource", e)
            return GoogleSignInResult.Failure(
                "Google Sign-In is not configured yet. Please check your Firebase configuration."
            )
        }

        val activityContext = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(activityContext)

        // Use one option per request (GetSignInWithGoogleOption) so the Android 16 (API 36)
        // Credential Manager sheet stays responsive and allows adding a Google account on the spot.
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInResult.Success(googleCredential.idToken)
            } else {
                Log.w(TAG, "Unexpected credential type returned: ${credential.type}")
                GoogleSignInResult.Failure("Unexpected Google credential type. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available: ${e.message}", e)
            GoogleSignInResult.Failure(
                "No Google account is available on this device yet. Add a Google account or sign in with Email/Password."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInResult.Failure(
                e.localizedMessage ?: "Google Sign-In failed. Please try again or use Email/Password."
            )
        }
    }

    suspend fun clearCredentialState(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear Credential Manager state on sign-out: ${e.message}")
            }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
