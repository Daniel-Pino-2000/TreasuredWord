package com.application.bibleapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.application.bibleapp.data.remote.ServerWakeUp
import com.application.bibleapp.data.remote.isServerResponseTimeout
import com.application.bibleapp.data.repository.AuthError
import com.application.bibleapp.data.repository.AuthException
import com.application.bibleapp.data.repository.AuthRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.application.bibleapp.R
import com.application.bibleapp.BuildConfig
import com.application.bibleapp.utils.GoogleSignInResult
import com.application.bibleapp.utils.shouldFetchMissingPicture
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.worker.AccountContentSync

/** Where a sign-out is (#81) — see [AuthViewModel.signOut]. */
sealed interface SignOutState {
    data object Idle : SignOutState
    /** Uploading unsynced highlights and notes before they're removed from the device. */
    data object Uploading : SignOutState
    /** Some couldn't be uploaded (e.g. offline): signing out now would lose them, so ask first. */
    data object UnsyncedChanges : SignOutState
}

/** How the signed-in account can sign in, from /users/me (#112). Null fields: not known yet. */
data class SignInMethods(val hasPassword: Boolean?, val hasGoogle: Boolean?)

/** Seconds before "Send a new code" works again, so an impatient tap doesn't use up the
 *  server's limit of 5 codes an hour (#159). */
const val RESEND_CODE_WAIT_SECONDS = 60

/** The "Check your email" sheet (#159). [resendAt] is when "Send a new code" works again, in
 *  [System.currentTimeMillis] time. */
data class VerifyEmailState(
    val isOpen: Boolean = false,
    val isSending: Boolean = false,
    val isVerifying: Boolean = false,
    val error: UiText? = null,
    val resendAt: Long = 0L
)

/** The "Forgot password?" sheet (#160): first the email, then the code and new password. */
data class PasswordResetState(
    val isOpen: Boolean = false,
    val codeSent: Boolean = false,
    val email: String = "",
    val isBusy: Boolean = false,
    val error: UiText? = null,
    val resendAt: Long = 0L
)

/**
 * Backs the login/register screens and the account section in Settings. [isLoggedIn] is
 * mirrored here (not read fresh from AuthRepository each time) so Compose can actually
 * recompose when it changes — AuthRepository's own property is a plain synchronous read of
 * TokenStore, which by itself doesn't notify anyone that the value changed.
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val accountContent: AccountContentSync
) : ViewModel() {

    private val _isLoggedIn = MutableStateFlow(authRepository.isLoggedIn)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** The [isLoading] action is Google sign-in, so its button shows the spinner (#112). */
    private val _isGoogleLoading = MutableStateFlow(false)
    val isGoogleLoading: StateFlow<Boolean> = _isGoogleLoading.asStateFlow()

    private val _signInMethods = MutableStateFlow(SignInMethods(hasPassword = null, hasGoogle = null))
    val signInMethods: StateFlow<SignInMethods> = _signInMethods.asStateFlow()

    /** Whether the account's email is verified, from /users/me (#159). Null: not known yet, or
     *  a server from before verification. */
    private val _emailVerified = MutableStateFlow<Boolean?>(null)
    val emailVerified: StateFlow<Boolean?> = _emailVerified.asStateFlow()

    private val _verifyEmail = MutableStateFlow(VerifyEmailState())
    val verifyEmail: StateFlow<VerifyEmailState> = _verifyEmail.asStateFlow()

    private val _passwordReset = MutableStateFlow(PasswordResetState())
    val passwordReset: StateFlow<PasswordResetState> = _passwordReset.asStateFlow()

    private val _passwordResetDone = Channel<String>(Channel.BUFFERED)
    /** The email whose password was just reset, so the sign-in screen can fill it in (#160). */
    val passwordResetDone: Flow<String> = _passwordResetDone.receiveAsFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    /** Snackbar messages for the app's main snackbar, e.g. "Email verified" (#159). */
    val messages: Flow<UiText> = _messages.receiveAsFlow()

    private val _errorMessage = MutableStateFlow<UiText?>(null)
    val errorMessage: StateFlow<UiText?> = _errorMessage.asStateFlow()

    /** The signed-in account's email, starting from the copy saved on the device so it shows
     *  on launch even with the server asleep or the phone offline (#109). Null when signed
     *  out, or for an older session that /users/me hasn't answered for yet. */
    private val _email = MutableStateFlow(authRepository.savedEmail)
    val email: StateFlow<String?> = _email.asStateFlow()

    /** The Google account's picture address, saved on the phone with the session (#335). Null
     *  when signed out, for email accounts, and for sessions from before it was kept. */
    private val _pictureUrl = MutableStateFlow(authRepository.savedPictureUrl)
    val pictureUrl: StateFlow<String?> = _pictureUrl.asStateFlow()

    private val _signedIn = Channel<String?>(Channel.BUFFERED)
    /** One event per successful sign-in or new account, with the account's email. The
     *  after-sign-in work and leaving the sign-in screen key off this and [isLoggedIn], not a
     *  callback from the screen: a waking server can take ~50 s, and by then the person may be
     *  on another screen, or the screen recreated by a rotation (#134). Buffered, so an event
     *  sent while nothing is collecting (mid-rotation) is still delivered. */
    val signedIn: Flow<String?> = _signedIn.receiveAsFlow()

    private val serverWakeUp = ServerWakeUp(ping = authRepository::pingServer)

    init {
        if (_isLoggedIn.value) refreshCurrentUser()
    }

    /** The sign-in and create-account screens and the Ask tab (#128) call this when they open, so a
     *  sleeping server starts up while the form or question is typed (#87). */
    fun wakeServer() {
        viewModelScope.launch { serverWakeUp.wakeUp() }
    }

    fun register(email: String, password: String) {
        // The server doesn't email a code by itself; the app asks right after (decision 22).
        // The sheet opens only once the email is on its way, so a server that can't send email
        // yet doesn't greet every new account with an error. Settings keeps offering it.
        runAuthAction(onSuccess = { sendVerificationCode(openWhenSent = true) }) {
            authRepository.register(email, password)
        }
    }

    /** Settings' "Verify your email" row (#159): opens the sheet and sends a code, unless one
     *  went out less than a minute ago. */
    fun openVerifyEmail() {
        _verifyEmail.value = _verifyEmail.value.copy(isOpen = true, error = null)
        if (System.currentTimeMillis() >= _verifyEmail.value.resendAt) sendVerificationCode()
    }

    fun dismissVerifyEmail() {
        _verifyEmail.value = _verifyEmail.value.copy(isOpen = false, error = null)
    }

    fun clearVerifyEmailError() {
        _verifyEmail.value = _verifyEmail.value.copy(error = null)
    }

    /** "Send a new code" in the sheet, and the first code after Create account. */
    fun sendVerificationCode(openWhenSent: Boolean = false) {
        if (_verifyEmail.value.isSending) return
        _verifyEmail.value = _verifyEmail.value.copy(isSending = true, error = null)
        viewModelScope.launch {
            authRepository.sendVerificationCode().fold(
                onSuccess = {
                    _verifyEmail.value = _verifyEmail.value.copy(
                        isOpen = _verifyEmail.value.isOpen || openWhenSent,
                        isSending = false,
                        resendAt = System.currentTimeMillis() + RESEND_CODE_WAIT_SECONDS * 1000L
                    )
                },
                onFailure = {
                    // Verified meanwhile (another device): nothing left to do.
                    if ((it as? AuthException)?.error == AuthError.EmailAlreadyVerified) {
                        onEmailVerified()
                    } else {
                        _verifyEmail.value = _verifyEmail.value.copy(isSending = false, error = errorText(it))
                    }
                }
            )
        }
    }

    fun verifyEmailCode(code: String) {
        if (_verifyEmail.value.isVerifying) return
        _verifyEmail.value = _verifyEmail.value.copy(isVerifying = true, error = null)
        viewModelScope.launch {
            authRepository.verifyEmail(code).fold(
                onSuccess = { onEmailVerified() },
                onFailure = { _verifyEmail.value = _verifyEmail.value.copy(isVerifying = false, error = errorText(it)) }
            )
        }
    }

    private suspend fun onEmailVerified() {
        _emailVerified.value = true
        _verifyEmail.value = VerifyEmailState()
        _messages.send(UiText.Res(R.string.verify_email_done))
    }

    /** "Forgot password?" on the sign-in screen (#160), starting from the email typed there. */
    fun openPasswordReset(email: String) {
        _passwordReset.value = PasswordResetState(isOpen = true, email = email.trim())
    }

    fun dismissPasswordReset() {
        _passwordReset.value = _passwordReset.value.copy(isOpen = false, error = null)
    }

    fun clearPasswordResetError() {
        _passwordReset.value = _passwordReset.value.copy(error = null)
    }

    /** Back from the code step to change the email. */
    fun changePasswordResetEmail() {
        _passwordReset.value = _passwordReset.value.copy(codeSent = false, error = null)
    }

    fun sendPasswordResetCode(email: String) {
        if (_passwordReset.value.isBusy) return
        val trimmed = email.trim()
        _passwordReset.value = _passwordReset.value.copy(email = trimmed, isBusy = true, error = null)
        viewModelScope.launch {
            authRepository.sendPasswordResetCode(trimmed).fold(
                // The server says the same for every email, so this does too: it moves on to
                // the code step whether or not an account exists.
                onSuccess = {
                    _passwordReset.value = _passwordReset.value.copy(
                        codeSent = true,
                        isBusy = false,
                        resendAt = System.currentTimeMillis() + RESEND_CODE_WAIT_SECONDS * 1000L
                    )
                },
                onFailure = { _passwordReset.value = _passwordReset.value.copy(isBusy = false, error = errorText(it)) }
            )
        }
    }

    fun resetPassword(code: String, newPassword: String) {
        if (_passwordReset.value.isBusy) return
        val email = _passwordReset.value.email
        _passwordReset.value = _passwordReset.value.copy(isBusy = true, error = null)
        viewModelScope.launch {
            authRepository.resetPassword(email, code, newPassword).fold(
                onSuccess = {
                    _passwordReset.value = PasswordResetState()
                    _passwordResetDone.send(email)
                    _messages.send(UiText.Res(R.string.password_reset_done))
                },
                onFailure = { _passwordReset.value = _passwordReset.value.copy(isBusy = false, error = errorText(it)) }
            )
        }
    }

    fun login(email: String, password: String) {
        runAuthAction { authRepository.login(email, password) }
    }

    /** What the sign-in screens' "Continue with Google" got from Credential Manager (#112). */
    fun onGoogleResult(result: GoogleSignInResult) {
        when (result) {
            is GoogleSignInResult.Success -> runAuthAction(google = true) {
                authRepository.signInWithGoogle(result.idToken, result.email, result.pictureUrl)
            }
            GoogleSignInResult.Cancelled -> Unit
            is GoogleSignInResult.Failed -> _errorMessage.value = result.message
        }
    }

    private val _signOutState = MutableStateFlow<SignOutState>(SignOutState.Idle)
    val signOutState: StateFlow<SignOutState> = _signOutState.asStateFlow()

    /**
     * Signs out and removes the account's highlights and notes from this device (#81) — they're
     * safe on the server and come back on the next sign-in. Anything not uploaded yet is sent
     * first; if some still can't be, this stops at [SignOutState.UnsyncedChanges] unless
     * [discardUnsynced] (the person chose "Sign out anyway"). [onSignedOut] lets the reader and
     * Library drop what they were showing.
     */
    fun signOut(discardUnsynced: Boolean = false, onSignedOut: () -> Unit) {
        if (_signOutState.value == SignOutState.Uploading) return
        viewModelScope.launch {
            if (!discardUnsynced) {
                _signOutState.value = SignOutState.Uploading
                if (accountContent.uploadPendingChanges() > 0) {
                    _signOutState.value = SignOutState.UnsyncedChanges
                    return@launch
                }
            }
            val refreshToken = accountContent.signOut { authRepository.endLocalSession() }
            _isLoggedIn.value = false
            _email.value = null
            _pictureUrl.value = null
            _signInMethods.value = SignInMethods(hasPassword = null, hasGoogle = null)
            forgetVerification()
            _signOutState.value = SignOutState.Idle
            onSignedOut()
            authRepository.forgetGoogleSignIn()
            authRepository.revokeOnServer(refreshToken)
        }
    }

    /** "Cancel" on the unsynced-changes warning: stay signed in. */
    fun cancelSignOut() {
        _signOutState.value = SignOutState.Idle
    }

    /** [onResult] receives null on success, or a message to show on failure (e.g. the
     *  password was wrong) — the caller (Settings' delete-account dialog) decides how to
     *  present that rather than this ViewModel owning dialog-specific error state. Confirmed
     *  with the [password] or, for a Google account, a fresh [googleIdToken] (#112).
     *
     *  The account's highlights and notes leave the device too, exactly as on sign-out (#141):
     *  kept here, the next sign-in would upload them into the new account, and deleting the
     *  account would look like it did nothing. */
    fun deleteAccount(
        password: String? = null,
        googleIdToken: String? = null,
        onResult: (errorMessage: UiText?) -> Unit
    ) {
        viewModelScope.launch {
            authRepository.deleteAccount(password, googleIdToken).fold(
                onSuccess = {
                    // The server already deleted its refresh tokens, so there's nothing to revoke.
                    accountContent.signOut { authRepository.endLocalSession() }
                    authRepository.forgetGoogleSignIn()
                    _isLoggedIn.value = false
                    _email.value = null
                    _pictureUrl.value = null
                    _signInMethods.value = SignInMethods(hasPassword = null, hasGoogle = null)
                    forgetVerification()
                    onResult(null)
                },
                onFailure = {
                    val wrongGoogleAccount = googleIdToken != null &&
                        (it as? AuthException)?.error == AuthError.InvalidCredentials
                    onResult(
                        if (wrongGoogleAccount) UiText.Res(R.string.account_delete_google_wrong_account)
                        else errorText(it)
                    )
                }
            )
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    /** The next account starts from scratch, its own resend wait included. */
    private fun forgetVerification() {
        _emailVerified.value = null
        _verifyEmail.value = VerifyEmailState()
    }

    fun refreshCurrentUser() {
        viewModelScope.launch {
            authRepository.getCurrentUser().fold(
                // Read back from the store rather than the reply, which only saved it if the
                // person is still signed in (a sign-out may have happened meanwhile).
                onSuccess = { user ->
                    _email.value = authRepository.savedEmail
                    _pictureUrl.value = authRepository.savedPictureUrl
                    _signInMethods.value = SignInMethods(user.hasPassword, user.hasGoogle)
                    _emailVerified.value = user.emailVerified
                },
                onFailure = {
                    // A failed fetch here often means the access token expired and the
                    // automatic refresh attempt also failed (HttpClientProvider's Auth plugin
                    // already cleared TokenStore in that case — see its refreshTokens doc).
                    // Re-reading isLoggedIn reflects that in the UI instead of leaving it
                    // showing "Signed in" for a session that's actually already gone.
                    _isLoggedIn.value = authRepository.isLoggedIn
                    _email.value = authRepository.savedEmail
                    _pictureUrl.value = authRepository.savedPictureUrl
                }
            )
        }
    }

    /**
     * A Google account signed in before 1.9 has no saved picture, and nothing else fills it in
     * (#447). The You tab calls this when it opens; [fetch] asks Google for the signed-in
     * account's picture without a sheet ([com.application.bibleapp.utils.GoogleSignIn.fetchProfilePicture]).
     * Tried at most once per app version: marked before asking, so a cancel, a failure or the app
     * closing mid-way never leads to asking again until the next update.
     */
    fun fetchMissingGooglePicture(fetch: suspend (email: String) -> String?) {
        val email = authRepository.savedEmail
        if (!shouldFetchMissingPicture(
                isLoggedIn = _isLoggedIn.value,
                hasGoogle = _signInMethods.value.hasGoogle,
                pictureUrl = authRepository.savedPictureUrl,
                email = email,
                triedInVersion = authRepository.pictureFetchTriedVersion,
                appVersion = BuildConfig.VERSION_CODE
            ) || email == null
        ) return
        authRepository.markPictureFetchTried(BuildConfig.VERSION_CODE)
        viewModelScope.launch {
            val url = fetch(email) ?: return@launch
            // Still the same account: a sign-out or another sign-in may have happened meanwhile.
            if (authRepository.savedEmail != email || authRepository.savedPictureUrl != null) return@launch
            authRepository.savePictureUrl(url)
            _pictureUrl.value = authRepository.savedPictureUrl
        }
    }

    private fun runAuthAction(
        google: Boolean = false,
        onSuccess: () -> Unit = {},
        action: suspend () -> Result<Unit>
    ) {
        _errorMessage.value = null
        _isLoading.value = true
        _isGoogleLoading.value = google
        viewModelScope.launch {
            val result = action()
            // Before the session's first sync (a [signedIn] collector triggers it), so a different account's
            // content left on the device is cleared first instead of mixed in (#81).
            if (result.isSuccess) accountContent.onSignedIn(authRepository.currentUserId)
            _isLoading.value = false
            _isGoogleLoading.value = false
            result.fold(
                onSuccess = {
                    _isLoggedIn.value = true
                    _email.value = authRepository.savedEmail
                    _pictureUrl.value = authRepository.savedPictureUrl
                    forgetVerification()
                    refreshCurrentUser()
                    onSuccess()
                    _signedIn.send(authRepository.savedEmail)
                },
                onFailure = { _errorMessage.value = errorText(it) }
            )
        }
    }

    private fun errorText(throwable: Throwable): UiText = when {
        throwable is AuthException -> throwable.error.displayMessage
        // The server got the request but didn't answer in time (usually still waking up), so
        // "check your connection" would send people to fix the wrong thing (#87).
        isServerResponseTimeout(throwable) -> UiText.Res(R.string.auth_error_server_slow)
        // Covers Ktor's ConnectTimeoutException/SocketTimeoutException and plain
        // UnknownHostException — anything where the request never actually reached the
        // server, as opposed to the server responding with an error.
        throwable is java.io.IOException -> UiText.Res(R.string.auth_error_unreachable)
        else -> throwable.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.error_generic)
    }
}
