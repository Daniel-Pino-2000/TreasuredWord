package com.application.bibleapp.utils

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.application.bibleapp.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** What asking Android for a Google sign-in gave back (#112). */
sealed interface GoogleSignInResult {
    /** [idToken] goes to our server, which checks it; [email] is shown until /users/me answers.
     *  [pictureUrl] is the account's profile picture, kept on the phone only (#335). */
    data class Success(val idToken: String, val email: String, val pictureUrl: String? = null) : GoogleSignInResult
    /** The person closed Google's sheet: not an error, so nothing is shown. */
    data object Cancelled : GoogleSignInResult
    data class Failed(val message: UiText) : GoogleSignInResult
}

/**
 * "Continue with Google" through Android's Credential Manager (#112), the way Google currently
 * recommends. It shows Google's own account picker and returns an ID token for our **web** client
 * ID (res/values/google_sign_in.xml), which is the audience our server checks.
 */
object GoogleSignIn {

    /** False until the web client ID is filled in: the buttons stay hidden rather than fail. */
    fun isConfigured(context: Context): Boolean =
        context.getString(R.string.google_web_client_id).isNotBlank()

    /** [activityContext] must be an Activity: Google's sheet is shown over it. */
    suspend fun requestIdToken(activityContext: Context): GoogleSignInResult {
        val option = GetSignInWithGoogleOption.Builder(
            activityContext.getString(R.string.google_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInResult.Success(google.idToken, google.id, google.profilePictureUri?.toString())
            } else {
                GoogleSignInResult.Failed(UiText.Res(R.string.auth_error_google_failed))
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            GoogleSignInResult.Failed(UiText.Res(R.string.auth_error_google_no_account))
        } catch (e: GetCredentialException) {
            // Also offline, or the app's signing key isn't registered with Google: the log says
            // which, the person just needs to know to use email instead.
            Log.w(TAG, "Google sign-in failed: ${e.type}", e)
            GoogleSignInResult.Failed(UiText.Res(R.string.auth_error_google_failed))
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Google sign-in returned an unreadable token", e)
            GoogleSignInResult.Failed(UiText.Res(R.string.auth_error_google_failed))
        }
    }

    /**
     * The profile picture of the Google account [email] that already signed in to the app, for
     * sessions saved before the picture was kept (#447): those only had it at sign-in (#335).
     * [GetGoogleIdOption] limited to authorized accounts with auto-select, so Google usually
     * hands it back with only a short "Signing in as…" notice and no tap. Only the picture is
     * kept: the token is dropped, never sent anywhere. Null on anything else (cancelled, offline,
     * no picture, another account), with no message: the letter simply stays.
     */
    suspend fun fetchProfilePicture(activityContext: Context, email: String): String? {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(activityContext.getString(R.string.google_web_client_id))
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                pictureForAccount(google.id, email, google.profilePictureUri?.toString())
            } else {
                null
            }
        } catch (e: GetCredentialException) {
            Log.i(TAG, "No Google picture for the signed-in account: ${e.type}")
            null
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Google returned an unreadable credential for the picture", e)
            null
        }
    }

    /**
     * After signing out or deleting the account (#141), Google recommends telling Credential
     * Manager, so the next sign-in starts fresh rather than from the account that just left.
     * Best effort: the person is already signed out of TreasuredWord either way.
     */
    suspend fun clearCredentialState(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Couldn't clear the Google sign-in state: ${e.type}", e)
        }
    }

    private const val TAG = "GoogleSignIn"
}

/**
 * [pictureUrl] only if Google answered for the account that's signed in ([signedInEmail]): a
 * phone with several Google accounts must never show another one's picture (#447).
 */
internal fun pictureForAccount(googleEmail: String, signedInEmail: String, pictureUrl: String?): String? =
    pictureUrl?.takeIf { googleEmail.trim().equals(signedInEmail.trim(), ignoreCase = true) }

/**
 * Whether the You tab should try [GoogleSignIn.fetchProfilePicture] (#447): a Google account
 * signed in without a saved picture, and not tried yet in this app version. One try per version,
 * whatever came of it, so a cancelled or failed one never asks again until the next update.
 */
internal fun shouldFetchMissingPicture(
    isLoggedIn: Boolean,
    hasGoogle: Boolean?,
    pictureUrl: String?,
    email: String?,
    triedInVersion: Int,
    appVersion: Int
): Boolean =
    isLoggedIn && hasGoogle == true && pictureUrl == null && !email.isNullOrBlank() &&
        triedInVersion != appVersion
