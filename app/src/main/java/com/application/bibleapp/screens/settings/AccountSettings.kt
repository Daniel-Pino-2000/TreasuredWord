package com.application.bibleapp.screens.settings

import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.screens.ProfileRow
import com.application.bibleapp.components.GroupedPanel
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.Surface
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.application.bibleapp.components.GroupedDivider
import com.application.bibleapp.components.GroupedRow
import com.application.bibleapp.components.GoogleSignInButton
import com.application.bibleapp.components.OrDivider
import com.application.bibleapp.components.ServerWakeHint
import com.application.bibleapp.components.rememberWaitingLong
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.viewmodel.AuthViewModel
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.viewmodel.SignOutState
import com.application.bibleapp.R
import com.application.bibleapp.BuildConfig
import androidx.compose.ui.res.stringResource
import com.application.bibleapp.utils.GoogleSignIn
import com.application.bibleapp.utils.GoogleSignInResult
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.utils.asString
import com.application.bibleapp.viewmodel.SignInMethods
import kotlinx.coroutines.launch

/**
 * The account card at the top of Settings (#598): who is signed in and how sync is doing, or the
 * way to sign in. The rest of the account is on its own page ([AccountView]); its rows come up
 * here only when searched for.
 */
@Composable
internal fun accountRows(
    authViewModel: AuthViewModel,
    bibleViewModel: BibleViewModel,
    onSignInClick: () -> Unit,
    onAccountClick: () -> Unit
): List<SettingsRow> {
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()
    val email by authViewModel.email.collectAsState()
    val pictureUrl by authViewModel.pictureUrl.collectAsState()
    val signInMethods by authViewModel.signInMethods.collectAsState()
    val emailVerified by authViewModel.emailVerified.collectAsState()
    val accountLabel = stringResource(R.string.settings_section_account)

    if (!isLoggedIn) {
        val title = stringResource(R.string.action_sign_in)
        val subtitle = stringResource(R.string.account_sign_in_subtitle)
        return listOf(
            SettingsRow("sign_in", listOf(accountLabel, title, subtitle)) {
                ProfileRow(email = null, pictureUrl = null, title = title, status = subtitle, onClick = onSignInClick)
            }
        )
    }

    val sync = rememberSyncSummary(bibleViewModel)
    val title = email ?: stringResource(R.string.account_your_account)
    return buildList {
        add(SettingsRow("account", listOf(accountLabel, title, sync.text)) {
            ProfileRow(
                email = email,
                pictureUrl = pictureUrl,
                title = title,
                status = sync.text,
                statusColor = if (sync.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onAccountClick
            )
        })
        if (needsEmailVerification(signInMethods, emailVerified)) {
            add(settingsRow(
                key = "verify_email",
                title = stringResource(R.string.verify_email_row_title),
                subtitle = stringResource(R.string.verify_email_row_subtitle),
                icon = Icons.Outlined.MarkEmailUnread,
                onClick = authViewModel::openVerifyEmail
            ))
        }
        add(settingsRow(
            key = "sync",
            title = stringResource(R.string.settings_section_sync),
            icon = Icons.Outlined.CloudDone,
            searchOnly = true,
            onClick = onAccountClick
        ))
        add(settingsRow(
            key = "sync_auto",
            title = stringResource(R.string.sync_auto),
            subtitle = stringResource(R.string.sync_auto_subtitle),
            icon = Icons.Outlined.Sync,
            searchOnly = true,
            onClick = onAccountClick
        ))
        add(settingsRow(
            key = "sync_wifi_only",
            title = stringResource(R.string.sync_wifi_only),
            subtitle = stringResource(R.string.sync_wifi_only_subtitle),
            icon = Icons.Outlined.Wifi,
            searchOnly = true,
            onClick = onAccountClick
        ))
        add(settingsRow(
            key = "sign_out",
            title = stringResource(R.string.account_sign_out),
            subtitle = stringResource(signOutSubtitleRes()),
            icon = Icons.AutoMirrored.Outlined.Logout,
            searchOnly = true,
            onClick = onAccountClick
        ))
        add(settingsRow(
            key = "delete_account",
            title = stringResource(R.string.account_delete),
            icon = Icons.Outlined.DeleteForever,
            searchOnly = true,
            onClick = onAccountClick
        ))
    }
}

/**
 * The account's own page (#598), from the card at the top of Settings: sync, sign out and delete.
 * Signing out or deleting leaves it through [onSignedOut].
 */
@Composable
fun AccountView(
    bibleViewModel: BibleViewModel,
    authViewModel: AuthViewModel,
    modifier: Modifier = Modifier,
    onSignedOut: () -> Unit
) {
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()
    val email by authViewModel.email.collectAsState()
    val pictureUrl by authViewModel.pictureUrl.collectAsState()
    val signOutState by authViewModel.signOutState.collectAsState()
    val signInMethods by authViewModel.signInMethods.collectAsState()
    val emailVerified by authViewModel.emailVerified.collectAsState()
    // Saveable, so the dialog survives the activity being recreated (#231).
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    // Signed out or deleted, also while the dialog was open (a rotation mid-request loses the
    // old callback): there's nothing left to show here.
    LaunchedEffect(isLoggedIn) { if (!isLoggedIn) onSignedOut() }
    if (!isLoggedIn) return

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl)
    ) {
        GroupedPanel {
            ProfileRow(
                email = email,
                pictureUrl = pictureUrl,
                title = email ?: stringResource(R.string.account_your_account),
                status = stringResource(R.string.label_signed_in)
            )
            if (needsEmailVerification(signInMethods, emailVerified)) {
                GroupedDivider()
                GroupedRow(
                    title = stringResource(R.string.verify_email_row_title),
                    subtitle = stringResource(R.string.verify_email_row_subtitle),
                    icon = Icons.Outlined.MarkEmailUnread,
                    onClick = authViewModel::openVerifyEmail
                )
            }
        }
        SyncSettings(bibleViewModel)
        AccountActions(
            isUploading = signOutState == SignOutState.Uploading,
            onSignOutClick = { signOut(authViewModel, bibleViewModel, discardUnsynced = false) },
            onDeleteClick = { showDeleteDialog = true }
        )
    }

    SignOutUnsyncedDialog(authViewModel, bibleViewModel)

    if (showDeleteDialog) {
        DeleteAccountDialog(
            signInMethods = signInMethods,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { password, googleIdToken, onError ->
                authViewModel.deleteAccount(password, googleIdToken) { errorMessage ->
                    if (errorMessage == null) {
                        // Its highlights and notes are gone from the device too (#141).
                        bibleViewModel.onAccountContentRemoved()
                        showDeleteDialog = false
                    } else {
                        onError(errorMessage)
                    }
                }
            }
        )
    }
}

/**
 * Until the email is verified (#159), accounts from before verification included. Only for
 * password accounts: Google already verified the others' emails. False while unknown (offline, or
 * a server from before verification).
 */
private fun needsEmailVerification(signInMethods: SignInMethods, emailVerified: Boolean?): Boolean =
    signInMethods.hasPassword == true && emailVerified == false

/** Sign-out removes the account's highlights and notes from this device (#81); the reader and
 *  Library drop them straight away. */
private fun signOut(authViewModel: AuthViewModel, bibleViewModel: BibleViewModel, discardUnsynced: Boolean) =
    authViewModel.signOut(discardUnsynced) { bibleViewModel.onAccountContentRemoved() }

/** Bible Helper conversations go too, and unlike highlights and notes they don't come back (#127).
 *  Release builds keep the old wording until #131. */
private fun signOutSubtitleRes(): Int =
    if (BuildConfig.AI_HELPER_ENABLED) R.string.account_sign_out_subtitle_ai_helper
    else R.string.account_sign_out_subtitle

@Composable
private fun AccountActions(isUploading: Boolean, onSignOutClick: () -> Unit, onDeleteClick: () -> Unit) {
    GroupedPanel {
        GroupedRow(
            title = stringResource(if (isUploading) R.string.account_signing_out else R.string.account_sign_out),
            subtitle = stringResource(signOutSubtitleRes()),
            icon = Icons.AutoMirrored.Outlined.Logout,
            showChevron = false,
            trailing = if (isUploading) {
                { CircularProgressIndicator(modifier = Modifier.size(20.dp)) }
            } else {
                null
            },
            onClick = if (isUploading) null else onSignOutClick
        )
        GroupedDivider()
        GroupedRow(
            title = stringResource(R.string.account_delete),
            titleColor = MaterialTheme.colorScheme.error,
            icon = Icons.Outlined.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            showChevron = false,
            onClick = onDeleteClick
        )
    }
}

/**
 * Some highlights or notes couldn't be uploaded (offline, server asleep): signing out would delete
 * them from the only place they are, so it's the person's call. Settings shows it too, for someone
 * who went back there while the upload was still being tried.
 */
@Composable
internal fun SignOutUnsyncedDialog(authViewModel: AuthViewModel, bibleViewModel: BibleViewModel) {
    val signOutState by authViewModel.signOutState.collectAsState()
    if (signOutState != SignOutState.UnsyncedChanges) return
    AlertDialog(
        onDismissRequest = { authViewModel.cancelSignOut() },
        title = { Text(stringResource(R.string.account_sign_out_unsynced_title)) },
        text = { Text(stringResource(R.string.account_sign_out_unsynced_message)) },
        confirmButton = {
            TextButton(onClick = { signOut(authViewModel, bibleViewModel, discardUnsynced = true) }) {
                Text(stringResource(R.string.account_sign_out_anyway), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { authViewModel.cancelSignOut() }) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/**
 * Re-asks for the password before deleting — the backend requires this too
 * (server/docs/api_contract.md decision 5), since a destructive, irreversible action
 * deserves a stronger check than "whoever is holding a still-valid access token." An account
 * that uses Google can confirm with Google instead, and one made with Google has no password to
 * ask for (#112). Until /users/me has said which applies, both are offered.
 */
@Composable
private fun DeleteAccountDialog(
    signInMethods: SignInMethods,
    onDismiss: () -> Unit,
    onConfirm: (password: String?, googleIdToken: String?, onError: (UiText) -> Unit) -> Unit
) {
    // Not saveable on purpose: saved state can be written to disk, so a password is retyped
    // if the activity is recreated rather than kept there (#231). Turning the phone keeps it (#238).
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<UiText?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isGoogleSubmitting by remember { mutableStateOf(false) }
    val submittingLong = rememberWaitingLong(isSubmitting)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val askPassword = signInMethods.hasPassword != false
    val offerGoogle = signInMethods.hasGoogle != false && GoogleSignIn.isConfigured(context)
    val onError = { error: UiText ->
        isSubmitting = false
        isGoogleSubmitting = false
        errorMessage = error
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_delete_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    stringResource(
                        if (BuildConfig.AI_HELPER_ENABLED) R.string.account_delete_message_ai_helper
                        else R.string.account_delete_message
                    )
                )
                if (askPassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.account_confirm_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (offerGoogle) {
                    if (askPassword) OrDivider() else Text(stringResource(R.string.account_delete_confirm_with_google))
                    GoogleSignInButton(
                        onClick = {
                            errorMessage = null
                            scope.launch {
                                when (val result = GoogleSignIn.requestIdToken(context)) {
                                    is GoogleSignInResult.Success -> {
                                        isSubmitting = true
                                        isGoogleSubmitting = true
                                        onConfirm(null, result.idToken, onError)
                                    }
                                    GoogleSignInResult.Cancelled -> Unit
                                    is GoogleSignInResult.Failed -> errorMessage = result.message
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        isLoading = isGoogleSubmitting
                    )
                }
                errorMessage?.let {
                    Text(it.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (submittingLong) ServerWakeHint()
            }
        },
        confirmButton = {
            if (askPassword) {
                TextButton(
                    enabled = password.isNotBlank() && !isSubmitting,
                    // On the button, not its text, so it fades while the button is off (#630).
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        isSubmitting = true
                        onConfirm(password, null, onError)
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** The signed-in card, its page's actions, and the card when a sync failed (#598). Open it on a
 *  device through PreviewActivity to check them without an account. */
@Preview(name = "Light", widthDp = 360)
@Preview(name = "Dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Largest font", widthDp = 360, fontScale = 2f)
@Composable
private fun AccountPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                GroupedPanel {
                    ProfileRow(email = "reader@example.com", pictureUrl = null, status = "Synced just now", onClick = {})
                    GroupedDivider()
                    GroupedRow(
                        title = stringResource(R.string.verify_email_row_title),
                        subtitle = stringResource(R.string.verify_email_row_subtitle),
                        icon = Icons.Outlined.MarkEmailUnread,
                        onClick = {}
                    )
                }
                GroupedPanel {
                    ProfileRow(
                        email = "reader@example.com",
                        pictureUrl = null,
                        status = stringResource(R.string.sync_failed),
                        statusColor = MaterialTheme.colorScheme.error,
                        onClick = {}
                    )
                }
                AccountActions(isUploading = false, onSignOutClick = {}, onDeleteClick = {})
                AccountActions(isUploading = true, onSignOutClick = {}, onDeleteClick = {})
            }
        }
    }
}
