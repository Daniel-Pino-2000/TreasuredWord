package com.application.bibleapp.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.PassageVerse
import com.application.bibleapp.data.repository.ChapterProblem
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.viewmodel.CompareCard
import com.application.bibleapp.viewmodel.CompareRequest
import com.application.bibleapp.viewmodel.CompareState
import com.application.bibleapp.viewmodel.CompareText
import kotlinx.coroutines.launch

/**
 * Compare (#436), from the verse selection toolbar: the selected verses in every version chosen
 * for it, one card each with the version's code, the text and its credit, the reader's version
 * first. "+ Add version" chooses which of the phone's versions to show ([onSetVersions], which
 * remembers the choice). Tapping a card reads it in that version ([onRead]); a licensed card past
 * the fetch cap says "Tap to load", and a failed one "Retry" ([onLoad]). Two cards per row in
 * landscape.
 *
 * Licensed text is only shown here, never sent anywhere (docs/bible-licensing.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareVersionsSheet(
    state: CompareState,
    onDevice: List<CompareCard>,
    readerVersionId: String,
    onRead: (versionId: String) -> Unit,
    onLoad: (versionId: String) -> Unit,
    onSetVersions: (Set<String>) -> Unit,
    onGetMoreVersions: () -> Unit,
    onDismiss: () -> Unit
) {
    // The sheet is its own window, drawn over the screen's snackbar, so a link that can't open
    // (offline, no browser) says so in here instead.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val links = rememberExternalLinks { message ->
        scope.launch { snackbarHostState.showSnackbar(message.resolve(context.resources)) }
    }
    var choosing by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large,
        // Stop below the status bar once the sheet is as tall as the window (landscape).
        modifier = Modifier.statusBarsPadding()
    ) {
        Box {
            if (choosing) {
                CompareVersionChooser(
                    onDevice = onDevice,
                    shown = state.cards.mapTo(mutableSetOf()) { it.versionId },
                    readerVersionId = readerVersionId,
                    onSetVersions = onSetVersions,
                    onGetMoreVersions = onGetMoreVersions,
                    onDone = { choosing = false }
                )
            } else {
                CompareContent(
                    state = state,
                    onlyVersion = onDevice.size <= 1,
                    onRead = onRead,
                    onLoad = onLoad,
                    onAddVersion = { choosing = true },
                    onGetMoreVersions = onGetMoreVersions,
                    onOpenLink = links::openPage
                )
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }
}

/** The cards, under the reference and "+ Add version". [onlyVersion]: the phone has just the one. */
@Composable
fun CompareContent(
    state: CompareState,
    onlyVersion: Boolean,
    onRead: (String) -> Unit,
    onLoad: (String) -> Unit,
    onAddVersion: () -> Unit,
    onGetMoreVersions: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    val compactHeight = isCompactHeight()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues()
    LazyVerticalGrid(
        // Two per row in landscape, where one card across the screen is a long, thin line.
        columns = GridCells.Fixed(if (compactHeight) 2 else 1),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.xs,
            bottom = (if (compactHeight) Spacing.sm else Spacing.xl) + navigationBar.calculateBottomPadding()
        ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Spacing.xs)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.compare_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = state.request.reference,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onAddVersion) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(Spacing.xs))
                    Text(stringResource(R.string.compare_add_version))
                }
            }
        }
        items(state.cards, key = { it.versionId }) { card ->
            CompareVersionCard(
                card = card,
                isReaderVersion = card.versionId == state.cards.firstOrNull()?.versionId,
                onRead = { onRead(card.versionId) },
                onLoad = { onLoad(card.versionId) },
                onOpenLink = onOpenLink
            )
        }
        if (onlyVersion) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                    Text(
                        text = stringResource(R.string.compare_only_one),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = onGetMoreVersions) { Text(stringResource(R.string.compare_get_more)) }
                }
            }
        }
    }
}

/** One version's card: its code and name, the verses, and its credit. */
@Composable
fun CompareVersionCard(
    card: CompareCard,
    isReaderVersion: Boolean,
    onRead: () -> Unit,
    onLoad: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val text = card.text
    OutlinedCard(
        onClick = if (card.loadsOnTap) onLoad else onRead,
        // Nothing to read while it loads or when the version lacks the verses.
        enabled = text is CompareText.Loaded || card.loadsOnTap,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.md,
                // A licensed credit is a 48dp touch target with its one line in the middle: no more room under it.
                bottom = if (card.publisherUrl != null && card.notice != null) 0.dp else Spacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = card.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isReaderVersion) stringResource(R.string.compare_reader_version) else card.title.takeIf { it != card.label }.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            when (text) {
                // Not the default track: secondaryContainer is the bar's own color in Ink (#451).
                CompareText.Loading -> LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                is CompareText.Loaded -> Text(
                    text = passageText(text.verses, MaterialTheme.colorScheme.onSurfaceVariant),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                    color = MaterialTheme.colorScheme.onSurface
                )
                CompareText.Missing -> CardMessage(stringResource(R.string.compare_missing))
                CompareText.TapToLoad -> CardAction(stringResource(R.string.compare_tap_to_load))
                is CompareText.Failed -> {
                    CardMessage(
                        stringResource(
                            when (text.problem) {
                                ChapterProblem.OFFLINE -> R.string.compare_needs_connection
                                // The calm "try again in a minute" on a 429 (#366).
                                ChapterProblem.BUSY -> R.string.youversion_busy
                                ChapterProblem.UNAVAILABLE -> R.string.youversion_chapter_failed
                            }
                        )
                    )
                    CardAction(stringResource(R.string.action_retry))
                }
            }
            val publisherUrl = card.publisherUrl
            val notice = card.notice
            when {
                // A licensed version's tag, linked to its publisher, and notice go with its text (#434).
                publisherUrl != null && notice != null -> LicensedTextCredit(
                    tag = card.label,
                    publisherUrl = publisherUrl,
                    notice = notice,
                    onOpenLink = onOpenLink,
                    textAlign = TextAlign.Start,
                    horizontalPadding = 0.dp
                )
                notice != null -> Text(
                    text = notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CardMessage(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** What tapping the card does, when that's loading it rather than reading it. */
@Composable
private fun CardAction(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/**
 * "+ Add version": every version on the phone, checked when Compare shows it. The reader's own
 * is always shown. Each change applies (and is remembered) at once.
 */
@Composable
private fun CompareVersionChooser(
    onDevice: List<CompareCard>,
    shown: Set<String>,
    readerVersionId: String,
    onSetVersions: (Set<String>) -> Unit,
    onGetMoreVersions: () -> Unit,
    onDone: () -> Unit
) {
    val compactHeight = isCompactHeight()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues()
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (compactHeight) 2 else 1),
        contentPadding = PaddingValues(
            start = Spacing.sm,
            end = Spacing.lg,
            bottom = (if (compactHeight) Spacing.sm else Spacing.xl) + navigationBar.calculateBottomPadding()
        )
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDone) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.compare_done))
                }
                Text(
                    text = stringResource(R.string.compare_choose_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDone) { Text(stringResource(R.string.compare_done)) }
            }
        }
        items(onDevice, key = { it.versionId }) { version ->
            val isReader = version.versionId == readerVersionId
            val checked = isReader || version.versionId in shown
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = checked, enabled = !isReader, role = Role.Checkbox) { on ->
                        onSetVersions(if (on) shown + version.versionId else shown - version.versionId)
                    }
                    .padding(vertical = Spacing.xs)
            ) {
                Checkbox(checked = checked, onCheckedChange = null, enabled = !isReader, modifier = Modifier.padding(Spacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = version.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = if (isReader) stringResource(R.string.compare_reader_version) else version.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = onGetMoreVersions, modifier = Modifier.padding(start = Spacing.sm, top = Spacing.sm)) {
                Text(stringResource(R.string.compare_get_more))
            }
        }
    }
}

@Preview(name = "Light", widthDp = 360, heightDp = 900)
@Preview(name = "Dark", widthDp = 360, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CompareContentPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    // Placeholder words for the licensed card: licensed text never goes in this repo.
    val verses = listOf(PassageVerse(16, "For God so loved the world, that he gave his only begotten Son."))
    BibleAppTheme(palette = palette) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            CompareContent(
                state = CompareState(
                    CompareRequest(43, 3, listOf(16), "John 3:16"),
                    listOf(
                        CompareCard("kjv", "KJV", "King James Version (KJV)", CompareText.Loaded(verses)),
                        CompareCard(
                            "yv-nasb2020", "NASB 2020", "New American Standard Bible (NASB 2020)",
                            CompareText.Loaded(listOf(PassageVerse(16, "The verse in a licensed version."))),
                            publisherUrl = "https://www.lockman.org",
                            notice = "The licensed version's copyright notice, word for word."
                        ),
                        CompareCard("yv-lbla", "LBLA", "La Biblia de las Américas (LBLA)", CompareText.TapToLoad, "https://www.lockman.org", "Notice."),
                        CompareCard("yv-amp", "AMP", "Amplified Bible (AMP)", CompareText.Failed(ChapterProblem.BUSY), "https://www.lockman.org", "Notice."),
                        CompareCard("spa_rv1909", "RV1909", "Reina-Valera 1909 (RV1909)", CompareText.Loading),
                        CompareCard("engwebp", "WEB", "World English Bible (WEB)", CompareText.Missing)
                    )
                ),
                onlyVersion = false,
                onRead = {},
                onLoad = {},
                onAddVersion = {},
                onGetMoreVersions = {},
                onOpenLink = {}
            )
        }
    }
}
