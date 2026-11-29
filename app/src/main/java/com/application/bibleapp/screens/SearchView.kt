package com.application.bibleapp.screens


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalConfiguration
import com.application.bibleapp.BuildConfig
import com.application.bibleapp.components.SearchReportSheet
import com.application.bibleapp.utils.AppLanguage
import com.application.bibleapp.utils.UiText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.application.bibleapp.components.AiCrisisCard
import com.application.bibleapp.components.AskHelperCard
import com.application.bibleapp.components.SearchBar
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.utils.rememberHelplineUrl
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.viewmodel.BibleViewModel
import androidx.compose.foundation.lazy.items
import com.application.bibleapp.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.application.bibleapp.components.SEARCH_PLACEHOLDER_LINES
import com.application.bibleapp.components.SearchResultPlaceholder
import com.application.bibleapp.components.rememberPlaceholderShimmer
import com.application.bibleapp.components.ServerWakeHint
import com.application.bibleapp.components.rememberDelayedProgress
import com.application.bibleapp.components.rememberWaitingLong
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.application.bibleapp.components.appendVersionTag
import com.application.bibleapp.components.passageText
import com.application.bibleapp.components.versionTagLinkColor
import com.application.bibleapp.data.model.LicensedBibles
import androidx.compose.ui.text.buildAnnotatedString
import com.application.bibleapp.utils.formatVerseReference
import com.application.bibleapp.viewmodel.KeyPassage
import com.application.bibleapp.viewmodel.MeaningSearchState
import com.application.bibleapp.viewmodel.MeaningSearchStatus
import com.application.bibleapp.viewmodel.SearchUiState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.CrisisPhrases
import com.application.bibleapp.viewmodel.SearchMode

@Composable
fun SearchView(
    bibleViewModel: BibleViewModel,
    modifier: Modifier = Modifier,
    /** Opens Ask with these words in the field, unsent (#401); null where the Bible Helper is off. */
    onAskHelper: ((String) -> Unit)? = null,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {

    val searchText by bibleViewModel.searchQuery.collectAsState()
    val searchState by bibleViewModel.searchState.collectAsState()
    val searchMode by bibleViewModel.searchMode.collectAsState()
    val bookNames by bibleViewModel.bookNames.collectAsState()
    val suggestions by bibleViewModel.searchSuggestions.collectAsState()
    val meaningState by bibleViewModel.meaningSearchState.collectAsState()
    val selectedVersion by bibleViewModel.selectedVersion.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val links = rememberExternalLinks { bibleViewModel.showMessage(it) }
    val helplineUrl = rememberHelplineUrl()
    val words = WordsStatus(
        state = searchState,
        versionName = bibleViewModel.versionLabel(selectedVersion.id),
        onLoadMore = bibleViewModel::onSearchLoadMore,
        publisherUrl = LicensedBibles.publisherUrl(selectedVersion.id),
        notice = LicensedBibles.notice(selectedVersion.id),
        onOpenLink = links::openPage
    )
    val language = AppLanguage.answerLanguageTag(LocalConfiguration.current.locales[0])

    // "These results didn't help" (#402). Worked out again from the section, so a new search or
    // version closes the sheet rather than sending a search that's no longer on the screen.
    var reporting by rememberSaveable { mutableStateOf(false) }
    val reportDraft = remember(meaningState, selectedVersion) { bibleViewModel.searchReportDraft() }
    if (reporting && reportDraft != null) {
        SearchReportSheet(
            draft = reportDraft,
            language = language,
            appVersion = BuildConfig.VERSION_NAME,
            versionLabel = bibleViewModel.versionLabel(reportDraft.bibleVersionId),
            bookName = { bookNames[it] ?: BibleBooks.getBookById(it)?.name ?: "Unknown" },
            send = { bibleViewModel.sendSearchReport(reportDraft, language) },
            onSent = {
                reporting = false
                bibleViewModel.showMessage(UiText.Res(R.string.search_report_sent))
            },
            onDismiss = { reporting = false }
        )
    }

    // A verse reference or a quoted phrase is always Exact words (#435), so "By meaning" is off for it.
    val wordsOnly = remember(searchText, bookNames) { bibleViewModel.isWordsOnlySearch(searchText) }
    val modeSwitch: @Composable (Modifier) -> Unit = { switchModifier ->
        SearchModeSwitch(
            mode = searchMode,
            meaningEnabled = !wordsOnly,
            onSelect = { mode ->
                // Search by meaning runs now, so its results get the room the keyboard took.
                if (mode == SearchMode.MEANING && searchText.isNotBlank()) keyboardController?.hide()
                bibleViewModel.onSearchModeChange(mode)
            },
            modifier = switchModifier
        )
    }
    val searchBar: @Composable (Modifier) -> Unit = { barModifier ->
        SearchBar(
            searchText = searchText,
            onTextChange = { bibleViewModel.onSearchQueryChange(it) },
            onSearch = { bibleViewModel.onSearchSubmit() },
            modifier = barModifier,
            placeholder = stringResource(R.string.search_verse_placeholder),
            // Search by meaning takes whole sentences: let them wrap (#443).
            maxLines = 3
        )
    }

    // The window resizes for the keyboard (manifest): only the results get shorter (#228).
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // In landscape the switch sits beside the field: under it, the keyboard would leave no
        // room for results (#435).
        if (isCompactHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                searchBar(Modifier.weight(1f))
                // A set width: on its own the row takes its narrowest and cuts the labels.
                modeSwitch(Modifier.padding(end = Spacing.lg).width(LANDSCAPE_SWITCH_WIDTH))
            }
        } else {
            searchBar(Modifier.fillMaxWidth())
            modeSwitch(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm))
        }

        val query = searchText.trim()
        // Results for another query (typing moved on) give way to the offer to search this one.
        val meaningShown = meaningState.takeIf { it.query == query } ?: MeaningSearchState()
        val loading = when (searchMode) {
            SearchMode.WORDS -> searchState.isSearching
            SearchMode.MEANING -> query.isNotEmpty() && meaningShown.isLoading
        }
        // Always reserves its height so results don't jump when a search starts or ends. Delayed
        // and held so a quick search (most of them) shows nothing instead of a flash (#337).
        val showProgress = rememberDelayedProgress(loading = loading)
        // Placeholder results under it while nothing else is there yet (#438). Not held like the
        // bar: the results take their place the moment they arrive.
        val showPlaceholders = loading && showProgress
        // Read out once when the bar appears: the placeholders say nothing to TalkBack (#438).
        val searchingLabel = stringResource(
            if (searchMode == SearchMode.MEANING) R.string.search_meaning_loading else R.string.search_searching
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    if (showProgress) contentDescription = searchingLabel
                }
        ) {
            // The plain overload: inside this Column, the ColumnScope one (an expanding slide) would win.
            androidx.compose.animation.AnimatedVisibility(visible = showProgress, enter = fadeIn(), exit = fadeOut()) {
                // The default track is secondaryContainer, the same solid black/white as the bar in Ink (#451).
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }

        val onFindHelpline: () -> Unit = { links.openPage(helplineUrl) }
        when (searchMode) {
            SearchMode.MEANING -> {
                if (query.isEmpty()) {
                    val examples = listOf(
                        stringResource(R.string.search_meaning_example_1),
                        stringResource(R.string.search_meaning_example_2),
                        stringResource(R.string.search_meaning_example_3)
                    )
                    SearchEmptyState(
                        prompt = stringResource(R.string.search_meaning_empty_prompt),
                        suggestions = examples,
                        onSuggestionClick = { example ->
                            keyboardController?.hide()
                            bibleViewModel.onSearchQueryChange(example)
                            bibleViewModel.onSearchSubmit()
                        }
                    )
                } else MeaningResultsList(
                    query = query,
                    bookNames = bookNames,
                    onVerseClicked = onVerseClicked,
                    meaning = MeaningSection(
                        state = meaningShown,
                        placeholders = showPlaceholders,
                        selectedVersionId = selectedVersion.id,
                        versionLabel = bibleViewModel::versionLabel,
                        publisherUrl = { LicensedBibles.publisherUrl(it) },
                        kjvInsteadOf = selectedVersion.id.takeUnless { LicensedBibles.allowsAi(it) }?.let { bibleViewModel.versionLabel(it) },
                        onOpenLink = links::openPage,
                        onSearch = {
                            keyboardController?.hide()
                            bibleViewModel.onSearchSubmit()
                        },
                        onFindHelpline = onFindHelpline,
                        onAsk = onAskHelper?.let { ask -> { ask(query) } },
                        onReport = {
                            keyboardController?.hide()
                            reporting = true
                        }
                    )
                )
            }
            SearchMode.WORDS -> {
                // The help card comes first in Exact words too, from the phone's own phrases (#435, #444).
                val crisis = remember(searchState.query) {
                    searchState.query.isNotEmpty() && CrisisPhrases.matches(searchState.query)
                }
                when {
                    crisis || searchState.results.isNotEmpty() -> WordResultsList(
                        query = searchState.query,
                        searchedVerses = searchState.results,
                        bookNames = bookNames,
                        onVerseClicked = onVerseClicked,
                        words = words,
                        onFindHelpline = onFindHelpline.takeIf { crisis },
                        onRetry = { bibleViewModel.onSearchSubmit() },
                        placeholders = showPlaceholders
                    )
                    searchState.isSearching -> if (showPlaceholders) SearchPlaceholders()
                    searchState.hasError -> SearchErrorState(onRetry = { bibleViewModel.onSearchSubmit() })
                    searchState.query.isEmpty() -> {
                        // A reference first, in the version's own book names, then words that find something (#88).
                        val reference = "${bookNames[JOHN_BOOK_ID] ?: BibleBooks.getBookById(JOHN_BOOK_ID)?.name ?: "John"} 3:16"
                        SearchEmptyState(
                            prompt = stringResource(R.string.search_empty_prompt),
                            suggestions = listOf(reference) + suggestions,
                            onSuggestionClick = { keyword ->
                                bibleViewModel.onSearchQueryChange(keyword)
                                bibleViewModel.onSearchSubmit()
                            }
                        )
                    }
                    else -> SearchNoResultsState(
                        query = searchState.query,
                        note = if (searchState.savedChaptersOnly) stringResource(R.string.search_saved_chapters_only, bibleViewModel.versionLabel(selectedVersion.id)) else null
                    )
                }
            }
        }
    }
}

private const val JOHN_BOOK_ID = 43

/** Room for both labels with the check mark, in every app language (#435). */
private val LANDSCAPE_SWITCH_WIDTH = 360.dp

/** Material's alpha for disabled content. */
private const val DISABLED_ALPHA = 0.38f

/** "Exact words | By meaning" (#435): which search ran, and one tap to run the other. TalkBack
 *  reads each as a radio button with its state, in a group. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchModeSwitch(
    mode: SearchMode,
    meaningEnabled: Boolean,
    onSelect: (SearchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        SearchMode.WORDS to stringResource(R.string.search_mode_words),
        SearchMode.MEANING to stringResource(R.string.search_mode_meaning)
    )
    // Dimmed the usual Material way when off (a verse reference): the defaults left it looking tappable.
    val disabled = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    val colors = SegmentedButtonDefaults.colors(disabledInactiveContentColor = disabled)
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { index, (option, label) ->
            SegmentedButton(
                selected = option == mode,
                onClick = { onSelect(option) },
                enabled = option == SearchMode.WORDS || meaningEnabled,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = colors
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchEmptyState(prompt: String, suggestions: List<String>, onSuggestionClick: (String) -> Unit) {
    // Centered when it fits, scrollable when it doesn't: in landscape the suggestions were
    // pushed below the screen with no way to reach them (#88).
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xl)
            )
            // None when the version's language has no list, or none of its words find anything (#60, #88).
            if (suggestions.isEmpty()) return@Column
            Text(
                text = stringResource(R.string.search_suggestions_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = Spacing.sm)
            )
            // Wrapped and centered: the examples by meaning are whole sentences (#435).
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)
            ) {
                suggestions.forEach { keyword ->
                    SuggestionChip(
                        onClick = { onSuggestionClick(keyword) },
                        label = { Text(keyword) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchNoResultsState(query: String, note: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.search_no_results, query),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.lg)
        )
        // A licensed version searched without YouVersion: it may well be in a chapter not opened yet (#378).
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.md)
            )
        }
    }
}

@Composable
private fun SearchErrorState(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.search_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.md)
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

/** What By meaning's results need (#287, #435). [onSearch] submits the search: the offer to
 *  search and Retry do the same. */
private class MeaningSection(
    val state: MeaningSearchState,
    /** Placeholder results while the search runs (#438): false for a quick one (#337). */
    val placeholders: Boolean,
    val selectedVersionId: String,
    val versionLabel: (String) -> String,
    /** A licensed version's publisher site, which its tag links to (#383); null for every other. */
    val publisherUrl: (String) -> String?,
    /** The selected version's tag when its terms bar AI features from showing it (the ESV, #377). */
    val kjvInsteadOf: String? = null,
    val onOpenLink: (String) -> Unit,
    val onSearch: () -> Unit,
    val onFindHelpline: () -> Unit,
    /** The Bible Helper card's tap (#401); null where the Bible Helper is off. */
    val onAsk: (() -> Unit)? = null,
    /** "These results didn't help" (#402): opens the sheet that shows what's sent. */
    val onReport: (() -> Unit)? = null
)

/** The word search's paging and notes (#382, #378), and [onLoadMore] for its next results. */
private class WordsStatus(
    val state: SearchUiState,
    val versionName: String,
    val onLoadMore: () -> Unit,
    /** A licensed version's publisher site and notice, for the credit under its results (#377). */
    val publisherUrl: String? = null,
    val notice: String? = null,
    val onOpenLink: (String) -> Unit = {}
)

/**
 * Exact words' results (#435). [onFindHelpline] is there when the phone's own crisis phrases
 * match the query (#444): the Bible Helper's help card comes first, before any verse, and stays
 * even when no verse has these words.
 */
@Composable
private fun WordResultsList(
    query: String,
    searchedVerses: List<VerseUI>,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit,
    words: WordsStatus,
    onFindHelpline: (() -> Unit)?,
    onRetry: () -> Unit,
    placeholders: Boolean
) {
    // A fresh scroll position per query: new results start at the top, while Back from a verse
    // still restores where the user was in these results.
    key(query) {
        val listState = rememberLazyListState()
        HideKeyboardOnScroll(listState)
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            if (onFindHelpline != null) {
                item(key = "crisis_card") {
                    AiCrisisCard(
                        onFindHelpline = onFindHelpline,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    )
                }
                if (searchedVerses.isEmpty()) when {
                    words.state.isSearching -> if (placeholders) placeholderItems()
                    words.state.hasError -> item(key = "words_error") { SectionNote(stringResource(R.string.search_error), onRetry = onRetry) }
                    else -> item(key = "words_none") { SectionNote(stringResource(R.string.search_no_results, query)) }
                }
            }
            wordsNotes(words)
            // GROUP BY book/chapter/verse makes this unique, unlike VerseUI.id's string hash.
            items(searchedVerses, key = { "${it.bookId}_${it.chapter}_${it.verse}" }) { verse ->
                val bookName = bookNames[verse.bookId ?: 0] ?: BibleBooks.getBookById(verse.bookId ?: 0)?.name ?: "Unknown"
                SearchResultRow(
                    reference = "$bookName ${verse.chapter}:${verse.verse}",
                    text = verse.text,
                    onClick = { onVerseClicked(verse.bookId!!, verse.chapter!!, verse.verse!!) }
                )
            }
            moreWords(words)
            if (searchedVerses.isNotEmpty()) wordsCredit(words)
        }
    }
}

/**
 * By meaning's results (#287, #435), from the server once the search is submitted. When the
 * query matched a topic guide, its "Key passages" come first (#320), then "Related by meaning".
 * When that guide is the crisis guide, the Bible Helper's help card and then the key passages come
 * first of all (#324); offline or unavailable, the card alone when the phone's own crisis phrases
 * match (#330).
 */
@Composable
private fun MeaningResultsList(
    query: String,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit,
    meaning: MeaningSection
) {
    key(query) {
        val listState = rememberLazyListState()
        HideKeyboardOnScroll(listState)
        val meaningSlow = rememberWaitingLong(meaning.state.isLoading)
        val crisis = meaning.state.crisis
        // The help card must be the first thing seen: the list keeps the item it shows at the
        // top, so bring it into view when it arrives. Once per query, so Back from a verse still
        // returns to where the user was (#324).
        var crisisShown by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(crisis) {
            if (crisis && !crisisShown) {
                crisisShown = true
                listState.scrollToItem(0)
            }
        }
        // The Bible Helper card (#401) arrives the same way, but it's an offer, not a warning:
        // brought into view only if the person hasn't started scrolling. By the time this runs
        // the card is item 0, so an unscrolled list shows item 1 at its very top.
        val offerAsk = meaning.onAsk != null && meaning.state.suggestAsk && !crisis
        var askShown by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(offerAsk) {
            if (offerAsk && !askShown) {
                askShown = true
                if (listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) listState.scrollToItem(0)
            }
        }

        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            if (crisis) {
                // Someone may be in danger: a kind word and a way to real help before any verse,
                // then the crisis guide's verses of comfort (#324).
                item(key = "crisis_card") {
                    AiCrisisCard(
                        onFindHelpline = meaning.onFindHelpline,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    )
                }
                keyPassagesSection(meaning, bookNames, onVerseClicked)
            }
            if (offerAsk) {
                // A search about someone's life: the Bible Helper answers it better than a list of
                // verses that sound like it. The results stay below (#401).
                item(key = "ask_card") {
                    AskHelperCard(
                        onAsk = meaning.onAsk!!,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    )
                }
            }
            meaningSection(meaning, meaningSlow, bookNames, onVerseClicked)
        }
    }
}

/** Scrolling the results puts the keyboard away, so they get the whole screen. */
@Composable
private fun HideKeyboardOnScroll(listState: LazyListState) {
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) keyboardController?.hide()
    }
}

/** Above the word results: only saved chapters were searched (#378), or a corrected spelling was (#382). */
private fun LazyListScope.wordsNotes(words: WordsStatus) {
    if (words.state.savedChaptersOnly) item(key = "words_saved_only") {
        SectionNote(stringResource(R.string.search_saved_chapters_only, words.versionName))
    }
    words.state.closeMatchesFor?.let { typed ->
        item(key = "words_close_matches") { SectionNote(stringResource(R.string.search_close_matches, typed)) }
    }
}

/**
 * Under a licensed version's word results, its tag linked to the publisher and its notice: Crossway
 * asks for the ESV's notice and a link to esv.org on every page that shows its text (#377), and
 * Lockman for its tag linked to lockman.org with quoted verses.
 */
private fun LazyListScope.wordsCredit(words: WordsStatus) {
    val url = words.publisherUrl ?: return
    item(key = "words_credit") {
        val linkColor = versionTagLinkColor
        Text(
            text = buildAnnotatedString {
                appendVersionTag(words.versionName, url, linkColor, words.onOpenLink)
                words.notice?.let {
                    append(" · ")
                    append(it)
                }
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md)
        )
    }
}

/**
 * Below the word results, while a licensed version has more (#382): a loading row that finds the
 * next results when it scrolls into view, so chapters are fetched only for rows about to be seen;
 * or Retry after a failure.
 */
private fun LazyListScope.moreWords(words: WordsStatus) {
    val state = words.state
    if (!state.canLoadMore) return
    if (state.moreFailed) {
        item(key = "words_more_failed") { SectionNote(stringResource(R.string.search_more_failed), onRetry = words.onLoadMore) }
        return
    }
    item(key = "words_more") {
        // Again each time a batch ends with this row still in view (VerseSearch ignores it while one runs).
        LaunchedEffect(state.loadsDone) { words.onLoadMore() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.search_loading_more),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.md)
            )
        }
    }
}

private fun LazyListScope.meaningSection(
    meaning: MeaningSection,
    slow: Boolean,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val state = meaning.state
    if (meaning.kjvInsteadOf != null && state.status == MeaningSearchStatus.DONE) item(key = "meaning_kjv_note") {
        SectionNote(stringResource(R.string.ai_version_kjv_note, meaning.kjvInsteadOf))
    }
    // A matching topic guide's passages (#320): the ones that answer the query, above the verses
    // that are only close to it. They arrive with the results, so they never move the loading row.
    // A crisis guide's are already at the top, under the help card (#324).
    if (!state.crisis) keyPassagesSection(meaning, bookNames, onVerseClicked)
    // A header only under key passages, to tell the two apart: the switch already says "By meaning" (#435).
    if (state.status == MeaningSearchStatus.DONE && state.keyPassages.isNotEmpty()) item(key = "meaning_header") {
        SectionHeader(stringResource(R.string.search_section_meaning))
    }
    when (state.status) {
        MeaningSearchStatus.IDLE -> item(key = "meaning_start") {
            TextButton(onClick = meaning.onSearch, modifier = Modifier.padding(horizontal = Spacing.sm)) {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.search_meaning_start), modifier = Modifier.padding(start = Spacing.sm))
            }
        }
        MeaningSearchStatus.WAKING, MeaningSearchStatus.SEARCHING -> {
            // The first search after Render's server slept waits up to a minute (#280): say why,
            // above the placeholders (#438).
            if (meaning.placeholders) placeholderItems(wakeHint = slow)
        }
        MeaningSearchStatus.OFFLINE -> item(key = "meaning_offline") {
            SectionNote(stringResource(R.string.search_meaning_offline), onRetry = meaning.onSearch)
        }
        MeaningSearchStatus.UNAVAILABLE -> item(key = "meaning_unavailable") {
            SectionNote(stringResource(R.string.search_meaning_unavailable), onRetry = meaning.onSearch)
        }
        MeaningSearchStatus.DONE -> {
            if (state.results.isEmpty()) {
                item(key = "meaning_none") { SectionNote(stringResource(R.string.search_meaning_none)) }
            }
            items(state.results, key = { "meaning_${it.bookId}_${it.chapter}_${it.verse}" }) { verse ->
                val bookName = bookNames[verse.bookId] ?: BibleBooks.getBookById(verse.bookId)?.name ?: "Unknown"
                SearchResultRow(
                    reference = meaning.taggedReference("$bookName ${verse.chapter}:${verse.verse}", verse.versionId),
                    text = AnnotatedString(verse.text),
                    onClick = { onVerseClicked(verse.bookId, verse.chapter, verse.verse) }
                )
            }
            // Quiet, under everything the server found, and only once it answered: offline there's
            // nothing to report, and the sheet says so if the connection drops before Send (#402).
            meaning.onReport?.let { onReport ->
                item(key = "meaning_report") {
                    TextButton(
                        onClick = onReport,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm)
                    ) {
                        Text(stringResource(R.string.search_report_link))
                    }
                }
            }
        }
    }
}

/** The "Key passages" header and rows (#320), when the search is done and a guide matched. */
private fun LazyListScope.keyPassagesSection(
    meaning: MeaningSection,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val state = meaning.state
    if (state.status != MeaningSearchStatus.DONE || state.keyPassages.isEmpty()) return
    item(key = "key_header") { SectionHeader(stringResource(R.string.search_section_key_passages)) }
    items(state.keyPassages, key = { "key_${it.reference}" }) { passage ->
        KeyPassageRow(passage, meaning, bookNames, onVerseClicked)
    }
}

/** One key passage (#320): a verse, or a range or whole chapter with its verses numbered, cut short when long. */
@Composable
private fun KeyPassageRow(
    passage: KeyPassage,
    meaning: MeaningSection,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val reference = formatVerseReference(passage.reference) { bookNames[it] ?: BibleBooks.getBookById(it)?.name ?: "Unknown" }
    SearchResultRow(
        reference = meaning.taggedReference(reference, passage.versionId),
        text = passageText(passage.verses, MaterialTheme.colorScheme.onSurfaceVariant),
        // A whole chapter (Psalm 73) or a long range (Ephesians 5:21-33) would push everything else
        // off the screen; the reader is a tap away. 8 lines, like the Bible Helper's verse cards.
        maxLines = KEY_PASSAGE_MAX_LINES,
        onClick = { onVerseClicked(passage.reference.bookId, passage.reference.chapter, passage.reference.startVerse ?: 1) }
    )
}

private const val KEY_PASSAGE_MAX_LINES = 8

/**
 * [reference] with its version's tag when it's from the bundled KJV because the selected
 * translation lacks it, or from a licensed version, whose tag links to its publisher (Lockman's
 * rule for quoted verses, #383).
 */
@Composable
private fun MeaningSection.taggedReference(reference: String, versionId: String): AnnotatedString {
    val publisher = publisherUrl(versionId)
    val linkColor = versionTagLinkColor
    return buildAnnotatedString {
        append(reference)
        if (versionId != selectedVersionId || publisher != null) {
            append(" · ")
            appendVersionTag(versionLabel(versionId), publisher, linkColor, onOpenLink)
        }
    }
}

/**
 * Result-shaped placeholders while a search with nothing to show yet runs (#438), with the server
 * wake hint above them when [wakeHint].
 */
@Composable
private fun SearchPlaceholders(wakeHint: Boolean = false) {
    val shimmer = rememberPlaceholderShimmer()
    Column(modifier = Modifier.fillMaxWidth()) {
        if (wakeHint) ServerWakeHint(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm))
        SEARCH_PLACEHOLDER_LINES.forEach { SearchResultPlaceholder(shimmer, lines = it) }
    }
}

/**
 * [SearchPlaceholders] as one list item, under a help card. The hint is inside it: as an item of
 * its own above, the list would keep the placeholders at the top and leave the hint out of view.
 */
private fun LazyListScope.placeholderItems(wakeHint: Boolean = false) {
    item(key = "placeholders") { SearchPlaceholders(wakeHint) }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xs)
    )
}

/** One quiet line in place of a section's results, with Retry when trying again may help. */
@Composable
private fun SectionNote(text: String, onRetry: (() -> Unit)? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

@Composable
private fun SearchResultRow(reference: String, text: String, onClick: () -> Unit) =
    SearchResultRow(reference, AnnotatedString(text), onClick = onClick)

@Composable
private fun SearchResultRow(reference: String, text: AnnotatedString, maxLines: Int = Int.MAX_VALUE, onClick: () -> Unit) =
    SearchResultRow(AnnotatedString(reference), text, maxLines, onClick)

@Composable
private fun SearchResultRow(reference: AnnotatedString, text: AnnotatedString, maxLines: Int = Int.MAX_VALUE, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
    ) {
        Text(
            text = reference,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.xs)
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
