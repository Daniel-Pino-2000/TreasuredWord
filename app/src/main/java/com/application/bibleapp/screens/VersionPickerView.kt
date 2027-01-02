package com.application.bibleapp.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Resources
import com.application.bibleapp.components.LanguagePickerSheet
import com.application.bibleapp.data.remote.catalogLanguageCode
import com.application.bibleapp.data.remote.groupVersionsByLanguage
import com.application.bibleapp.data.remote.languageOptions
import com.application.bibleapp.data.remote.suggestedLanguages
import com.application.bibleapp.data.remote.withBundledTranslation
import com.application.bibleapp.R
import com.application.bibleapp.components.SearchBar
import com.application.bibleapp.data.model.BUNDLED_TRANSLATION
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.ChapterAudio
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.SelectedBibleVersion
import com.application.bibleapp.data.remote.VersionFilters
import com.application.bibleapp.data.remote.applyVersionFilters
import com.application.bibleapp.data.remote.defaultVersionLanguage
import com.application.bibleapp.data.remote.downloadedSection
import com.application.bibleapp.data.remote.filterVersions
import com.application.bibleapp.data.remote.versionBadge
import com.application.bibleapp.data.remote.versionLanguageLine
import com.application.bibleapp.data.remote.versionTitle
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.asString
import com.application.bibleapp.viewmodel.BibleViewModel

/**
 * Choosing a Bible version (#440, "Version A"): a search field, filter chips (language, versions
 * with audio, versions that work offline), "My versions" first, then the versions by language.
 *
 * Each row: the short name as a badge, the full name, a status or language line with small
 * icons for audio and "on this phone", and its action at the end. A row is in one of these
 * states, purely from what [BibleViewModel.selectedVersion] and
 * [BibleViewModel.downloadedVersions] say — this composable never queries storage itself:
 * - active (check, badge in the selection color). Never offered a delete action, since it's
 *   always also downloaded.
 * - downloaded, not active (delete icon, or a refresh icon with "Update available" when
 *   [DownloadedVersionInfo.isUpToDate] is false).
 * - read online a chapter at a time (the licensed ones, #366): no download button.
 * - neither (download icon) — tapping the row downloads then switches; the icon downloads
 *   without switching away from whatever's active.
 *
 * "My versions" is built from what's on the device, not from the catalog, so it stays usable
 * when the catalog can't load offline and lists downloads the catalog no longer has (#63). The
 * bundled KJV heads it, "Built in" (#56). Its versions still also appear under their language,
 * so browsing a language never looks like one is missing.
 *
 * The language chip opens on the app's own language when the catalog has it, and only narrows
 * browsing: a search looks through every language. Tapping it opens a searchable language sheet
 * ([LanguagePickerSheet], #485) instead of a menu hundreds of languages long.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun VersionPickerView(
    bibleViewModel: BibleViewModel,
    modifier: Modifier = Modifier,
    onVersionClicked: () -> Unit
) {
    val versions by bibleViewModel.availableVersions.collectAsState()
    val searchQuery by bibleViewModel.versionSearchQuery.collectAsState()
    val isLoading by bibleViewModel.isLoadingVersions.collectAsState()
    val error by bibleViewModel.versionsError.collectAsState()
    val selectedVersion by bibleViewModel.selectedVersion.collectAsState()
    val downloadedVersions by bibleViewModel.downloadedVersions.collectAsState()
    val downloadingVersionId by bibleViewModel.downloadingVersionId.collectAsState()
    val downloadProgress by bibleViewModel.downloadProgress.collectAsState()
    val downloadError by bibleViewModel.downloadError.collectAsState()
    val downloadInfo by bibleViewModel.downloadInfo.collectAsState()

    // Deleting is destructive (it wipes local content, not just this screen's state),
    // so it's confirmed here rather than firing straight off the row's icon tap.
    // Its id is kept (saveable, so recreating the activity doesn't close the dialog, #231) and the
    // version looked up again; one that's gone meanwhile just closes it.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val versionPendingDelete = pendingDeleteId?.let { id ->
        versions.firstOrNull { it.id == id }
            ?: downloadedSection(emptyList(), downloadedVersions).firstOrNull { it.id == id }
    }

    versionPendingDelete?.let { version ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.version_remove_title, version.displayName)) },
            text = { Text(stringResource(R.string.version_remove_message)) },
            confirmButton = {
                TextButton(onClick = {
                    bibleViewModel.deleteVersion(version.id)
                    pendingDeleteId = null
                }) {
                    Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // The language chip: null until chosen, when it follows the app's language ([NO_LANGUAGE]
    // once "All languages" is picked). Saved, so turning the phone keeps the choice.
    var chosenLanguage by rememberSaveable { mutableStateOf<String?>(null) }
    var audioOnly by rememberSaveable { mutableStateOf(false) }
    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]
    val languages = remember(versions, locale) {
        languageOptions(withBundledTranslation(versions), locale ?: java.util.Locale.ENGLISH)
    }
    // Includes the bundled KJV, which the catalog doesn't list (#56). Grouped here and not in the
    // view model: the languages' names, also searched, follow the app's language (#702).
    val allGroups = remember(versions, languages) {
        groupVersionsByLanguage(withBundledTranslation(versions), languages = languages)
    }
    // Only what the version search leaves, where allGroups is the whole catalog.
    val groupedVersions = remember(versions, languages, searchQuery) {
        if (searchQuery.isBlank()) allGroups
        else groupVersionsByLanguage(withBundledTranslation(versions), searchQuery, languages)
    }
    val appLanguage = locale?.let { defaultVersionLanguage(allGroups, it) }
    val languageCode = when (chosenLanguage) {
        null -> appLanguage
        NO_LANGUAGE -> null
        else -> chosenLanguage
    }
    val filters = VersionFilters(languageCode, audioOnly, offlineOnly)
    // Suggested (#485): the app's language, the phone's languages (the system's list,
    // not the app's own language setting), then those of "My versions".
    val suggested = remember(languages, appLanguage, downloadedVersions, selectedVersion.id) {
        val codes = languages.mapTo(HashSet()) { it.code }
        val phone = ConfigurationCompat.getLocales(Resources.getSystem().configuration)
        val phoneCodes = (0 until phone.size()).map { phone[it]?.let { l -> catalogLanguageCode(codes, l) } }
        val mineCodes = downloadedSection(allGroups, downloadedVersions).map { it.languageCode } +
            versions.filter { it.id == selectedVersion.id }.map { it.languageCode }
        suggestedLanguages(languages, listOf(appLanguage) + phoneCodes + mineCodes)
    }
    // Kept out here, not in the chip row: that row steps aside while typing in landscape, which
    // would close the sheet as soon as its own search field brought the keyboard up.
    var languageSheetOpen by rememberSaveable { mutableStateOf(false) }
    if (languageSheetOpen) {
        LanguagePickerSheet(
            options = languages,
            suggested = suggested,
            chosenCode = languageCode,
            onChoose = { chosenLanguage = it ?: NO_LANGUAGE },
            onDismiss = { languageSheetOpen = false }
        )
    }
    val isOnlineOnly: (String) -> Boolean = { LicensedBibles.isLicensed(it) }

    // The window resizes for the keyboard (manifest): only the list gets shorter (#228).
    Column(modifier = modifier.fillMaxSize().imePadding()) {

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // A failed or empty catalog (offline with no cached copy) only hides the catalog: what's
        // already on the device can still be opened or removed (#56, #63).
        val catalogUnavailable = error != null || versions.isEmpty()
        val searching = searchQuery.isNotBlank()

        if (catalogUnavailable) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            ) {
                if (error != null) {
                    Text(stringResource(R.string.version_load_failed), color = MaterialTheme.colorScheme.error)
                } else {
                    Text(stringResource(R.string.version_none_available))
                }
                Text(
                    text = stringResource(R.string.tap_to_retry),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = Spacing.sm)
                        .clickable { bibleViewModel.loadAvailableVersions() }
                )
            }
        } else {
            SearchBar(
                searchText = searchQuery,
                onTextChange = bibleViewModel::onVersionSearchQueryChange,
                placeholder = stringResource(R.string.version_search_placeholder)
            )
            // In landscape only ~110 dp is left above the keyboard, so the chips step aside while
            // typing (#225).
            if (!(isCompactHeight() && WindowInsets.isImeVisible)) {
                FilterChips(
                    languageName = languages.firstOrNull { it.code == languageCode }?.ownName,
                    onLanguageClick = { languageSheetOpen = true },
                    audioOnly = audioOnly,
                    onAudioChange = { audioOnly = it },
                    offlineOnly = offlineOnly,
                    onOfflineChange = { offlineOnly = it }
                )
            }
        }

        downloadError?.let {
            Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                Text(text = stringResource(R.string.version_download_failed, it.asString()), color = MaterialTheme.colorScheme.error)
                Text(
                    text = stringResource(R.string.version_download_retry_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Success, but some content wasn't available for this version.
        downloadInfo?.let {
            Text(
                text = it.asString(),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            )
        }

        val shownGroups = if (catalogUnavailable) emptyList() else {
            applyVersionFilters(groupedVersions, filters, searching, ChapterAudio::hasAudio, isOnlineOnly)
        }
        // On the device, in any language. Once searching, a match's status is already on its row,
        // so repeating it up top would only be noise.
        val mine = when {
            catalogUnavailable -> downloadedSection(emptyList(), downloadedVersions)
            searching -> emptyList()
            else -> {
                val onDevice = downloadedSection(groupedVersions, downloadedVersions)
                // A licensed version being read online isn't downloaded, but it's still one's own.
                val reading = versions.filter { it.id == selectedVersion.id && onDevice.none { d -> d.id == it.id } }
                filterVersions(onDevice + reading, filters, ChapterAudio::hasAudio, isOnlineOnly)
            }
        }

        if (!catalogUnavailable && shownGroups.isEmpty() && mine.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(Spacing.lg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searching) {
                        stringResource(R.string.version_no_match, searchQuery)
                    } else {
                        stringResource(R.string.version_no_match_filters)
                    },
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        // Only these can be re-downloaded; a download the catalog doesn't list can only be removed (#63).
        val catalogIds = versions.mapTo(HashSet()) { it.id }
        val row: @Composable (BibleTranslation, Boolean) -> Unit = { version, showLanguage ->
            VersionRow(
                version = version,
                showLanguage = showLanguage,
                languageLine = if (showLanguage) versionLanguageLine(version, languages) else null,
                selectedVersion = selectedVersion,
                downloadingVersionId = downloadingVersionId,
                downloadProgress = downloadProgress,
                downloadedVersions = downloadedVersions,
                isInCatalog = version.id in catalogIds,
                bibleViewModel = bibleViewModel,
                onVersionClicked = onVersionClicked,
                onDeleteClicked = { pendingDeleteId = it.id }
            )
        }

        LazyColumn {
            if (mine.isNotEmpty()) {
                stickyHeader(key = "header-mine") { SectionHeader(stringResource(R.string.version_section_mine)) }
                // Keys are namespaced per section — a version of one's own also appears in its
                // language group below, and LazyColumn keys must be unique across the whole list.
                items(mine, key = { "mine-${it.id}" }) { row(it, true) }
            }
            shownGroups.forEach { group ->
                stickyHeader(key = "header-${group.languageCode}-${group.languageName}") { SectionHeader(group.languageName) }
                items(group.translations, key = { "lang-${group.languageCode}-${it.id}" }) { row(it, false) }
            }
        }
    }
}

/** Marks "All languages" as chosen, apart from "not chosen yet" (null, the app's language). */
private const val NO_LANGUAGE = ""

@Composable
private fun FilterChips(
    languageName: String?,
    onLanguageClick: () -> Unit,
    audioOnly: Boolean,
    onAudioChange: (Boolean) -> Unit,
    offlineOnly: Boolean,
    onOfflineChange: (Boolean) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
    ) {
        FilterChip(
            selected = languageName != null,
            onClick = onLanguageClick,
            label = { Text(languageName ?: stringResource(R.string.version_filter_all_languages)) },
            leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        )
        FilterChip(
            selected = audioOnly,
            onClick = { onAudioChange(!audioOnly) },
            label = { Text(stringResource(R.string.version_filter_audio)) },
            leadingIcon = { Icon(Icons.Outlined.Headphones, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        )
        FilterChip(
            selected = offlineOnly,
            onClick = { onOfflineChange(!offlineOnly) },
            label = { Text(stringResource(R.string.version_filter_offline)) },
            leadingIcon = { Icon(Icons.Outlined.DownloadDone, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        )
    }
}

/** "My versions" or a language, pinned while its versions scroll under it. */
@Composable
private fun SectionHeader(text: String) {
    // Painted in the page color, so the rows scrolling under it don't show through.
    Surface(color = MaterialTheme.colorScheme.background) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.xs)
                .semantics { heading() }
        )
    }
}

@Composable
private fun VersionRow(
    version: BibleTranslation,
    showLanguage: Boolean,
    languageLine: String?,
    selectedVersion: SelectedBibleVersion,
    downloadingVersionId: String?,
    downloadProgress: Float,
    downloadedVersions: Map<String, DownloadedVersionInfo>,
    isInCatalog: Boolean,
    bibleViewModel: BibleViewModel,
    onVersionClicked: () -> Unit,
    onDeleteClicked: (BibleTranslation) -> Unit
) {
    val isSelected = version.id == selectedVersion.id
    val isDownloading = version.id == downloadingVersionId
    val isBundled = version.id == BUNDLED_TRANSLATION.id
    val downloadInfoForVersion = downloadedVersions[version.id]
    val isDownloaded = isBundled || downloadInfoForVersion != null
    // Read online, a chapter at a time (#366): never downloaded whole, so no download button.
    val isOnline = LicensedBibles.isLicensed(version.id)
    // Re-downloading needs the catalog to still list this id (#63).
    val needsUpdate = isInCatalog && downloadInfoForVersion != null && !downloadInfoForVersion.isUpToDate
    val hasAudio = ChapterAudio.hasAudio(version.id)

    // The line under the name. Always present for a version on the device, so selecting a row
    // never changes its height (the list used to jump).
    val status = when {
        needsUpdate -> stringResource(R.string.version_update_available)
        // The ESV keeps only 500 verses on the phone (#377), unlike the others.
        isOnline && !isSelected -> stringResource(if (EsvBible.isEsv(version.id)) R.string.version_status_esv else R.string.version_status_online)
        languageLine != null -> languageLine
        isSelected -> stringResource(R.string.version_status_active)
        isBundled -> stringResource(R.string.version_status_built_in)
        isDownloaded -> stringResource(R.string.version_status_downloaded)
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = downloadingVersionId == null) {
                // Only leave this screen once the version is actually ready — otherwise the
                // download progress/error never gets seen. Tapping the already-active version
                // just finishes and lets the caller dismiss the picker.
                bibleViewModel.selectVersion(version.id) { success ->
                    if (success) onVersionClicked()
                }
            }
            .heightIn(min = 64.dp)
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VersionBadge(
            text = versionBadge(version),
            selected = isSelected,
            mine = isDownloaded
        )
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = versionTitle(version),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (status != null || hasAudio || (isDownloaded && !isBundled)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    status?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (hasAudio) {
                        Icon(
                            Icons.Outlined.Headphones,
                            contentDescription = stringResource(R.string.version_has_audio),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (isDownloaded && showLanguage) {
                        Icon(
                            Icons.Outlined.DownloadDone,
                            contentDescription = stringResource(R.string.version_status_downloaded),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (isDownloading) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                // Not the default track: secondaryContainer is the bar's own color in Ink (#451).
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    text = stringResource(R.string.version_download_progress, (downloadProgress * 100).toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Colors go on the buttons, not their icons, so they fade while a download turns the
        // buttons off (#631).
        if (needsUpdate) {
            IconButton(
                enabled = downloadingVersionId == null,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                onClick = { bibleViewModel.redownloadVersion(version.id) }
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.version_redownload, version.displayName)
                )
            }
        } else if (isDownloaded && !isSelected && !isBundled) {
            // Never offered for the active version — selecting a version always downloads it
            // first, so "downloaded and selected" always holds together. Nor for the bundled
            // KJV, which ships with the app (#56).
            IconButton(
                enabled = downloadingVersionId == null,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                onClick = { onDeleteClicked(version) }
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.version_remove_downloaded, version.displayName)
                )
            }
        } else if (!isDownloaded && !isSelected && !isOnline) {
            // Downloads without switching — tapping the row itself still downloads and switches.
            IconButton(
                enabled = downloadingVersionId == null,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                onClick = { bibleViewModel.downloadVersion(version.id) }
            ) {
                Icon(
                    Icons.Default.Download,
                    contentDescription = stringResource(R.string.version_download, version.displayName)
                )
            }
        }

        if (isSelected) {
            // Sized like the IconButtons above (48 dp), so the check lines up with them.
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.version_currently_active),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** The short name in a small rounded box: the selection color for the version being read, the
 *  accent tint for the ones on the device, and a plain tint for the rest. */
@Composable
private fun VersionBadge(text: String, selected: Boolean, mine: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        selected -> colors.secondaryContainer to colors.onSecondaryContainer
        mine -> colors.primaryContainer to colors.onPrimaryContainer
        else -> colors.surfaceContainerHighest to colors.onSurface
    }
    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.width(64.dp).heightIn(min = 36.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
