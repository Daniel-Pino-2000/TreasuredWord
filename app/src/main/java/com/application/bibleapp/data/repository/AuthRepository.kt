package com.application.bibleapp.data.repository

import android.content.Context
import com.application.bibleapp.data.local.TokenStore
import com.application.bibleapp.data.remote.AuthResponseDto
import com.application.bibleapp.data.remote.BackendErrorResponseDto
import com.application.bibleapp.data.remote.DeleteAccountRequestDto
import com.application.bibleapp.data.remote.GoogleSignInRequestDto
import com.application.bibleapp.data.remote.HttpClientProvider
import com.application.bibleapp.data.remote.LoginRequestDto
import com.application.bibleapp.data.remote.LogoutRequestDto
import com.application.bibleapp.data.remote.PasswordResetRequestDto
import com.application.bibleapp.data.remote.PasswordResetSendRequestDto
import com.application.bibleapp.data.remote.RegisterRequestDto
import com.application.bibleapp.data.remote.UserResponseDto
import com.application.bibleapp.data.remote.VerifyEmailRequestDto
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import com.application.bibleapp.R
import com.application.bibleapp.utils.GoogleSignIn
import com.application.bibleapp.utils.ProfilePicture
import com.application.bibleapp.utils.UiText

/**
 * A specific, user-facing failure reason for an auth action, extracted from the backend's
 * ErrorResponse.code (server/docs/api_contract.md) rather than left as a raw HTTP status —
 * so the UI can show "Invalid email or password" instead of "request failed: 401".
 */
sealed class AuthError(val displayMessage: UiText) {
    data object InvalidCredentials : AuthError(UiText.Res(R.string.auth_error_invalid_credentials))
    data object EmailAlreadyRegistered : AuthError(UiText.Res(R.string.auth_error_email_registered))
    // The server's own field messages are English-only; the client validates the same rules
    // first (utils/AuthValidation.kt), so these are rarely seen.
    // Google sign-in (#112)
    data object GoogleTokenRejected : AuthError(UiText.Res(R.string.auth_error_google_failed))
    data object GoogleUnavailable : AuthError(UiText.Res(R.string.auth_error_google_unavailable))
    data object GoogleLinkedToOtherAccount : AuthError(UiText.Res(R.string.auth_error_google_other_account))
    // Emailed codes (#159, #160)
    data object InvalidCode : AuthError(UiText.Res(R.string.email_code_error_invalid))
    data object TooManyEmails : AuthError(UiText.Res(R.string.email_code_error_too_many_emails))
    data object EmailUnavailable : AuthError(UiText.Res(R.string.email_code_error_unavailable))
    data object EmailAlreadyVerified : AuthError(UiText.Res(R.string.verify_email_done))
    /** A rate limit (429 with no body) on an endpoint that doesn't send email. */
    data object TooManyAttempts : AuthError(UiText.Res(R.string.auth_error_too_many_attempts))
    data class Validation(val fieldErrors: Map<String, String>) :
        AuthError(fieldErrors.values.firstOrNull()?.let { UiText.Raw(it) } ?: UiText.Res(R.string.auth_error_invalid_input))
    data class Unknown(val text: UiText) : AuthError(text)
}

/** Wraps an [AuthError] as a throwable so it can travel through [Result.failure] and be
 *  pattern-matched back out in the UI layer via [AuthException.error]. */
class AuthException(val error: AuthError) : Exception(error.toString())

/**
 * Turns a failed response into an [AuthError]: the backend's ErrorResponse.code when there is
 * one, otherwise the status. A rate limit answers 429 with no body; on an endpoint that sends
 * email ([sendsEmail]) that's the hourly email limit, elsewhere a burst of tries (#159).
 */
internal fun authErrorFor(status: Int, error: BackendErrorResponseDto?, sendsEmail: Boolean = false): AuthError =
    when (error?.code) {
        "INVALID_CREDENTIALS" -> AuthError.InvalidCredentials
        "EMAIL_ALREADY_REGISTERED" -> AuthError.EmailAlreadyRegistered
        "VALIDATION_ERROR" -> AuthError.Validation(error.fieldErrors ?: emptyMap())
        "INVALID_GOOGLE_TOKEN" -> AuthError.GoogleTokenRejected
        "GOOGLE_SIGN_IN_UNAVAILABLE" -> AuthError.GoogleUnavailable
        "EMAIL_LINKED_TO_OTHER_GOOGLE_ACCOUNT" -> AuthError.GoogleLinkedToOtherAccount
        "INVALID_CODE" -> AuthError.InvalidCode
        "TOO_MANY_EMAILS" -> AuthError.TooManyEmails
        "EMAIL_UNAVAILABLE" -> AuthError.EmailUnavailable
        "EMAIL_ALREADY_VERIFIED" -> AuthError.EmailAlreadyVerified
        else -> when {
            status == 429 -> if (sendsEmail) AuthError.TooManyEmails else AuthError.TooManyAttempts
            // A server from before emailed codes doesn't have these endpoints yet.
            status == 404 && sendsEmail -> AuthError.EmailUnavailable
            else -> AuthError.Unknown(
                error?.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.auth_error_status, status)
            )
        }
    }

/**
 * Handles register/login/logout and the current account, talking to the backend's Auth and
 * Account endpoints. Successful register/login save the returned session into [TokenStore];
 * every other authenticated request in the app (HighlightRepository, etc.) then picks that
 * session up automatically via HttpClientProvider's Auth plugin — nothing else in the app
 * needs to touch tokens directly.
 */
class AuthRepository(context: Context) {

    private val appContext = context.applicationContext
    private val tokenStore = TokenStore(appContext)
    private val client get() = HttpClientProvider.client
    private val baseUrl get() = HttpClientProvider.BASE_URL

    val isLoggedIn: Boolean get() = tokenStore.isLoggedIn
    val currentUserId: String? get() = tokenStore.userId
    /** Shown straight away on launch; [getCurrentUser] corrects it if it changed (#109). */
    val savedEmail: String? get() = tokenStore.email
    /** The Google account's picture address, on the phone only (#335); null for email accounts. */
    val savedPictureUrl: String? get() = tokenStore.pictureUrl
    /** See [TokenStore.pictureFetchTriedVersion] (#447). */
    val pictureFetchTriedVersion: Int get() = tokenStore.pictureFetchTriedVersion
    fun markPictureFetchTried(version: Int) = tokenStore.markPictureFetchTried(version)
    fun savePictureUrl(pictureUrl: String) = tokenStore.updatePictureUrl(pictureUrl)

    suspend fun register(email: String, password: String): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequestDto(email, password))
        }
        saveSession(response, email)
    }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequestDto(email, password))
        }
        saveSession(response, email)
    }

    /** [idToken] from Credential Manager; [email] is the Google account's, shown until
     *  /users/me answers (#112). [pictureUrl] stays on the phone: only the token is sent (#335). */
    suspend fun signInWithGoogle(idToken: String, email: String, pictureUrl: String?): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/google") {
            contentType(ContentType.Application.Json)
            setBody(GoogleSignInRequestDto(idToken))
        }
        saveSession(response, email, pictureUrl)
    }

    /**
     * Signing out, step one: clears the local session right away and returns its refresh token
     * for [revokeOnServer]. Split in two so the device is signed out without waiting on the
     * network — a user asking to sign out on this device shouldn't be blocked by that.
     */
    fun endLocalSession(): String? {
        val refreshToken = tokenStore.refreshToken
        tokenStore.clear()
        HttpClientProvider.forgetCachedTokens()
        return refreshToken
    }

    /** Signing out, step two: best-effort revocation of [refreshToken] on the server. */
    suspend fun revokeOnServer(refreshToken: String?) {
        if (refreshToken == null) return
        runCatching {
            client.post("$baseUrl/auth/logout") {
                contentType(ContentType.Application.Json)
                setBody(LogoutRequestDto(refreshToken))
            }
        }
    }

    /** After signing out or deleting the account (#141): see [GoogleSignIn.clearCredentialState].
     *  The cached profile picture goes too (#335). */
    suspend fun forgetGoogleSignIn() {
        ProfilePicture.forget(appContext)
        GoogleSignIn.clearCredentialState(appContext)
    }

    /** Asks the server's health check for nothing but a reply, to wake it if it's asleep (#87). */
    suspend fun pingServer() {
        client.get(HttpClientProvider.HEALTH_URL)
    }

    suspend fun getCurrentUser(): Result<UserResponseDto> = runCatching {
        val response = client.get("$baseUrl/users/me")
        if (!response.status.isSuccess()) throw toAuthException(response)
        response.body<UserResponseDto>().also { user ->
            // Not if the person signed out while this was in flight: the email would outlive
            // the session it belongs to.
            if (tokenStore.isLoggedIn) tokenStore.updateEmail(user.email)
        }
    }

    /** Confirmed with the [password], or with a fresh [googleIdToken] (#112). Only the server
     *  side: the caller then ends the local session with [endLocalSession], together with
     *  removing the account's content from the device (#141). */
    suspend fun deleteAccount(password: String?, googleIdToken: String?): Result<Unit> = runCatching {
        val response = client.delete("$baseUrl/users/me") {
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequestDto(password, googleIdToken))
        }
        if (!response.status.isSuccess()) throw toAuthException(response)
    }

    /** Emails the signed-in account a new verification code (#159); the older one stops working. */
    suspend fun sendVerificationCode(): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/verify-email/send")
        if (!response.status.isSuccess()) throw toAuthException(response, sendsEmail = true)
    }

    /** Checks the [code] from the verification email; success means the email is verified. */
    suspend fun verifyEmail(code: String): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/verify-email") {
            contentType(ContentType.Application.Json)
            setBody(VerifyEmailRequestDto(code))
        }
        if (!response.status.isSuccess()) throw toAuthException(response)
    }

    /** Forgot password (#160): the server answers the same whether or not [email] has an
     *  account, and emails a code if it does. */
    suspend fun sendPasswordResetCode(email: String): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/password-reset/send") {
            contentType(ContentType.Application.Json)
            setBody(PasswordResetSendRequestDto(email))
        }
        if (!response.status.isSuccess()) throw toAuthException(response, sendsEmail = true)
    }

    /** Sets [newPassword] if [code] is right. The server signs out every device, so the caller
     *  then signs in with the new password. */
    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/auth/password-reset") {
            contentType(ContentType.Application.Json)
            setBody(PasswordResetRequestDto(email, code, newPassword))
        }
        if (!response.status.isSuccess()) throw toAuthException(response)
    }

    /** [email] is what the person just typed: the auth responses don't include it, and
     *  /users/me replaces it later if the server has it differently (#109). */
    private suspend fun saveSession(response: HttpResponse, email: String, pictureUrl: String? = null) {
        if (!response.status.isSuccess()) throw toAuthException(response)
        val auth = response.body<AuthResponseDto>()
        // A previous account's cached picture must not show for this one (#335).
        ProfilePicture.forget(appContext)
        tokenStore.saveSession(auth.userId, email, auth.accessToken, auth.refreshToken, pictureUrl)
        // The shared client would otherwise keep sending the previous account's token (#86).
        HttpClientProvider.forgetCachedTokens()
    }

    private suspend fun toAuthException(response: HttpResponse, sendsEmail: Boolean = false): AuthException {
        val error = runCatching { response.body<BackendErrorResponseDto>() }.getOrNull()
        return AuthException(authErrorFor(response.status.value, error, sendsEmail))
    }
}
