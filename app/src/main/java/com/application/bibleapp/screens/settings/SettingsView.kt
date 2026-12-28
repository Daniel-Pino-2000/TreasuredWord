package com.application.bibleapp.screens.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.application.bibleapp.R
import com.application.bibleapp.components.SearchBar
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.utils.AppLanguage
import com.application.bibleapp.utils.PRIVACY_POLICY_URL
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.viewmodel.AuthViewModel
import com.application.bibleapp.viewmodel.BibleViewModel

/**
 * Every setting on one page of cards (#598): the account first, then what's changed most, with a
 * field at the top that filters the rows. Simple choices stay inline (switches, segmented bars);
 * a choice from a long list, or a group of its own like the account and the reader's text, is a
 * row that opens its own page.
 *
 * The cards are lists of [SettingsRow]s built up front rather than composed in place, so the
 * search knows what every row says, and a dialog or permission request a row started goes on
 * while the search hides it.
 */
@Composable
fun SettingsView(
    bibleViewModel: BibleViewModel,
    authViewModel: AuthViewModel,
    modifier: Modifier = Modifier,
    onSignInClick: () -> Unit,
    onAccountClick: () -> Unit,
    onReadingSettingsClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onBibleVersionClick: () -> Unit,
    onLicensesClick: () -> Unit
) {
    // Saveable, so coming back from a page a result opened returns to the same results.
    var query by rememberSaveable { mutableStateOf("") }
    val groups = listOf(
        SettingsGroup(null, accountRows(authViewModel, bibleViewModel, onSignInClick, onAccountClick)),
        SettingsGroup(
            stringResource(R.string.settings_group_bible),
            bibleAndLanguageRows(bibleViewModel, onBibleVersionClick, onLanguageClick)
        ),
        SettingsGroup(stringResource(R.string.settings_group_look), lookRows(bibleViewModel, onReadingSettingsClick)),
        SettingsGroup(stringResource(R.string.settings_group_reminders), reminderRows(bibleViewModel)),
        SettingsGroup(stringResource(R.string.settings_group_wallpaper), wallpaperRows(bibleViewModel)),
        SettingsGroup(stringResource(R.string.settings_section_about), aboutRows(bibleViewModel, onLicensesClick))
    )
    val shown = filterSettings(groups, query)

    // The field scrolls with the page: in landscape a pinned one would take a third of it, and
    // the top bar already steps aside while typing.
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = Spacing.lg)
    ) {
        SearchBar(
            searchText = query,
            onTextChange = { query = it },
            // With the field's own margin, in line with the cards.
            modifier = Modifier.padding(horizontal = Spacing.sm),
            placeholder = stringResource(R.string.settings_search_placeholder)
        )
        Column(
            modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl)
        ) {
            shown.forEach { group -> key(group.title) { SettingsCard(group) } }
            if (shown.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_search_no_match, query.trim()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.lg)
                        // Nothing else tells TalkBack that the page just emptied.
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }
    }

    SignOutUnsyncedDialog(authViewModel, bibleViewModel)
}

@Composable
private fun bibleAndLanguageRows(
    bibleViewModel: BibleViewModel,
    onBibleVersionClick: () -> Unit,
    onLanguageClick: () -> Unit
): List<SettingsRow> {
    val versionLabel by bibleViewModel.currentVersionLabel.collectAsState()
    return listOf(
        // Also here, not only behind the reader's "KJV" button: a tester asked for "more
        // versions" without finding the 200+ the picker offers (#304).
        settingsRow(
            key = "bible_version",
            title = stringResource(R.string.settings_bible_version),
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            subtitle = stringResource(R.string.settings_bible_version_subtitle),
            value = versionLabel,
            onClick = onBibleVersionClick
        ),
        // "App language", as next to the Bible version "Language" could mean either.
        settingsRow(
            key = "language",
            title = stringResource(R.string.search_report_language),
            icon = Icons.Outlined.Language,
            value = AppLanguage.currentTag()?.let { AppLanguage.displayName(it) }
                ?: stringResource(R.string.language_system_default),
            onClick = onLanguageClick
        )
    )
}

@Composable
private fun reminderRows(bibleViewModel: BibleViewModel): List<SettingsRow> {
    val dailyVerseOn by bibleViewModel.notificationEnabled.collectAsState()
    val memorizeOn by bibleViewModel.memorizeReminderEnabled.collectAsState()
    val delivery = reminderDeliveryRow()
    return listOfNotNull(
        dailyVerseReminderRow(bibleViewModel),
        memorizeReminderRow(bibleViewModel),
        delivery.takeIf { dailyVerseOn || memorizeOn }
    )
}

@Composable
private fun aboutRows(bibleViewModel: BibleViewModel, onLicensesClick: () -> Unit): List<SettingsRow> {
    val context = LocalContext.current
    val links = rememberExternalLinks { bibleViewModel.showMessage(it) }
    val opensOutside: @Composable () -> Unit = {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = stringResource(R.string.external_link_opens_outside),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    return listOf(
        // Google Play requires the privacy policy to be reachable from inside the app, too.
        settingsRow(
            key = "privacy_policy",
            title = stringResource(R.string.settings_privacy_policy),
            icon = Icons.Outlined.PrivacyTip,
            trailing = opensOutside,
            onClick = { links.openPage(PRIVACY_POLICY_URL) }
        ),
        // For anyone who wants to rate on their own (#426); Play's own card asks only now and then.
        settingsRow(
            key = "rate",
            title = stringResource(R.string.settings_rate_app, stringResource(R.string.app_name)),
            icon = Icons.Outlined.StarRate,
            trailing = opensOutside,
            onClick = { links.openStoreListing() }
        ),
        // The Apache License asks for its text to ship with the libraries it covers (#99).
        settingsRow(
            key = "licenses",
            title = stringResource(R.string.settings_open_source_licenses),
            icon = Icons.Outlined.Description,
            onClick = onLicensesClick
        ),
        settingsRow(
            key = "version",
            title = stringResource(R.string.search_report_app_version),
            icon = Icons.Outlined.Info,
            value = remember { appVersionName(context) }
        )
    )
}

/** From the installed package rather than a hardcoded string, so it can't drift from build.gradle. */
private fun appVersionName(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
