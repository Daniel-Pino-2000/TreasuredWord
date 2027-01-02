package com.application.bibleapp.screens

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.application.bibleapp.BuildConfig
import com.application.bibleapp.R
import com.application.bibleapp.components.AiCrisisCard
import com.application.bibleapp.components.AskHelperCard
import com.application.bibleapp.components.SEARCH_PLACEHOLDER_LINES
import com.application.bibleapp.components.RecentSearchChip
import com.application.bibleapp.components.SearchAnnouncer
import com.application.bibleapp.components.LinkText
import com.application.bibleapp.components.PairLayout
import com.application.bibleapp.components.SearchBar
import com.application.bibleapp.components.SearchReportSheet
import com.application.bibleapp.components.SearchResultPlaceholder
import com.application.bibleapp.components.ServerWakeHint
import com.application.bibleapp.components.appendVersionTag
import com.application.bibleapp.components.rememberDelayedProgress
import com.application.bibleapp.components.rememberPlaceholderShimmer
import com.application.bibleapp.components.rememberWaitingLong
import com.application.bibleapp.components.versionTagLinkColor
import com.application.bibleapp.components.appSegmentedButtonColors
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.repository.LicensedWordSearch
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.HighlightColors
import com.application.bibleapp.ui.theme.biblePartColor
import com.application.bibleapp.ui.theme.searchMark
import com.application.bibleapp.ui.theme.topicTileFill
import com.application.bibleapp.ui.theme.searchResultCard
import com.application.bibleapp.utils.AppLanguage
import com.application.bibleapp.utils.CrisisPhrases
import com.application.bibleapp.utils.MissingPassage
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.utils.formatVerseReference
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.utils.rememberHelplineUrl
import com.application.bibleapp.utils.SearchQuery
import com.application.bibleapp.utils.searchMatchRanges
import com.application.bibleapp.utils.unquoted
import com.application.bibleapp.viewmodel.BiblePart
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.viewmodel.NoResultsStep
import com.application.bibleapp.viewmodel.SearchExamples
import com.application.bibleapp.viewmodel.groupByPhrase
import com.application.bibleapp.viewmodel.MeaningSearchState
import com.application.bibleapp.viewmodel.MeaningSearchStatus
import com.application.bibleapp.viewmodel.SearchMode
import com.application.bibleapp.viewmodel.SearchOutcome
import com.application.bibleapp.viewmodel.SearchUiState
import com.application.bibleapp.viewmodel.TestamentFilter
import com.application.bibleapp.viewmodel.announcementKey
import com.application.bibleapp.viewmodel.meaningOutcome
import com.application.bibleapp.viewmodel.wordsOutcome
import java.text.NumberFormat

@OptIn(ExperimentalLayoutApi::class)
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
    val movedToMeaning by bibleViewModel.movedToMeaning.collectAsState()
    val bookNames by bibleViewModel.bookNames.collectAsState()
    val examples by bibleViewModel.searchExamples.collectAsState()
    val meaningState by bibleViewModel.meaningSearchState.collectAsState()
    val selectedVersion by bibleViewModel.selectedVersion.collectAsState()
    val recentSearches by bibleViewModel.recentSearches.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val links = rememberExternalLinks { bibleViewModel.showMessage(it) }
    val helplineUrl = rememberHelplineUrl()
    // Named and credited as the version the results came from, not the selected one (#646).
    val wordsVersionId = searchState.versionId ?: selectedVersion.id
    // Counts the searches asked for with a key or a button: TalkBack answers each one, even when it
    // ends as the one before did (#650).
    var searchesAsked by rememberSaveable { mutableIntStateOf(0) }
    val submitSearch: () -> Unit = {
        searchesAsked++
        bibleViewModel.onSearchSubmit()
    }
    val words = WordsStatus(
        state = searchState,
        versionName = bibleViewModel.versionLabel(wordsVersionId),
        onLoadMore = {
            searchesAsked++
            bibleViewModel.onSearchLoadMore()
        },
        onRetry = submitSearch,
        publisherUrl = LicensedBibles.publisherUrl(wordsVersionId),
        notice = LicensedBibles.notice(wordsVersionId),
        onOpenLink = links::openPage
    )
    // A licensed version's results come in batches: find them all without waiting for a scroll, so
    // the count and the bar are right (#636). Only while this screen is in front.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, bibleViewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { bibleViewModel.loadAllSearchResults() }
    }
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
    // Opening a result keeps its search in Recent (#440): word search runs as you type, so this is
    // how a search that was read without pressing Search gets there.
    val openVerse: (String, Int, Int, Int) -> Unit = { search, bookId, chapter, verse ->
        bibleViewModel.rememberSearch(search)
        onVerseClicked(bookId, chapter, verse)
    }
    // A past search or an example, run now in the mode its words call for (#435).
    val runSearch: (String) -> Unit = { text ->
        keyboardController?.hide()
        bibleViewModel.onSearchQueryChange(text)
        bibleViewModel.onSearchSubmit()
    }

    // Exact words' "All / Old / New" (#440, #596): one choice per search, kept
    // when Back returns from a verse and starting again at All for the next search.
    var testament by rememberSaveable(searchState.query) { mutableStateOf(TestamentFilter.WHOLE_BIBLE) }
    val isReference = remember(searchState.query, bookNames) { bibleViewModel.isVerseReference(searchState.query) }
    // Landscape leaves ~110 dp above the keyboard: the field comes first, then results (CLAUDE.md).
    val typingInLandscape = isCompactHeight() && WindowInsets.isImeVisible
    val showSummary = searchMode == SearchMode.WORDS && searchState.results.isNotEmpty() && !isReference && !typingInLandscape

    // The window resizes for the keyboard (manifest): only the results get shorter (#228).
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        SearchHeader(
            searchText = searchText,
            onTextChange = { bibleViewModel.onSearchQueryChange(it) },
            onSearch = submitSearch,
            mode = searchMode,
            meaningEnabled = !wordsOnly,
            onModeChange = { mode ->
                // Search by meaning runs now, so its results get the room the keyboard took.
                if (mode == SearchMode.MEANING && searchText.isNotBlank()) keyboardController?.hide()
                bibleViewModel.onSearchModeChange(mode)
            }
        )
        if (showSummary) {
            WordsSummary(
                state = searchState,
                versionName = words.versionName,
                selected = testament,
                onSelect = { testament = it }
            )
        }

        val query = searchText.trim()
        // What Exact words just found nothing for, so By meaning's own "No results" doesn't send it back (#653).
        var noWordsFor by rememberSaveable { mutableStateOf("") }
        // Results for another query (typing moved on) give way to the offer to search this one.
        val meaningShown = meaningState.takeIf { it.query == query } ?: MeaningSearchState()
        val loading = when (searchMode) {
            SearchMode.WORDS -> searchState.isSearching || (searchState.results.isEmpty() && searchState.isFindingMore)
            SearchMode.MEANING -> query.isNotEmpty() && meaningShown.isLoading
        }
        // Always reserves its height so results don't jump when a search starts or ends. Delayed
        // and held so a quick search (most of them) shows nothing instead of a flash (#337).
        val showProgress = rememberDelayedProgress(loading = loading)
        // Placeholder results under it while nothing else is there yet (#438). Not held like the
        // bar: the results take their place the moment they arrive.
        val showPlaceholders = loading && showProgress
        // The help card comes first in Exact words too, from the phone's own phrases (#435, #444).
        val wordsCrisis = remember(searchState.query) {
            searchState.query.isNotEmpty() && CrisisPhrases.matches(searchState.query)
        }
        val noResultsStep = remember(searchState, bookNames) { bibleViewModel.noResultsStep(searchState) }
        val noResultsNote = noResultsNote(
            state = searchState,
            versionName = words.versionName,
            nameOf = { bookNames[it] ?: BibleBooks.getBookById(it)?.name ?: "Unknown" },
            unsupportedReference = remember(searchState.query, bookNames) { bibleViewModel.isUnsupportedReference(searchState.query) },
            step = noResultsStep
        )
        // What TalkBack hears (#650): the placeholders say nothing (#438), and the results only when explored.
        val outcome = when (searchMode) {
            SearchMode.WORDS -> wordsOutcome(searchState, typed = query)
            SearchMode.MEANING -> meaningOutcome(meaningShown, movedToMeaning).takeIf { query.isNotEmpty() }
        }
        SearchAnnouncer(
            key = outcome?.let { announcementKey(it, searchesAsked, searchMode, query, searchState.versionId) },
            text = when {
                outcome == null -> ""
                searchMode == SearchMode.WORDS -> wordsAnnouncement(outcome, searchState, words.versionName, wordsCrisis, noResultsNote)
                else -> meaningAnnouncement(outcome, meaningShown)
            },
            typed = query,
            modifier = Modifier.fillMaxWidth().height(4.dp)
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

        val recent = RecentList(
            searches = recentSearches,
            onRun = runSearch,
            onRemove = bibleViewModel::removeRecentSearch,
            onClear = bibleViewModel::clearRecentSearches
        )
        val onFindHelpline: () -> Unit = { links.openPage(helplineUrl) }
        when (searchMode) {
            SearchMode.MEANING -> {
                if (query.isEmpty()) {
                    MeaningEmptyState(recent = recent, onTopic = runSearch)
                } else if (outcome == SearchOutcome.NONE && !meaningShown.suggestAsk) {
                    MeaningNoResultsState(
                        query = query,
                        onExactWords = {
                            keyboardController?.hide()
                            bibleViewModel.onSearchModeChange(SearchMode.WORDS)
                        }.takeIf { noWordsFor != query }
                    )
                } else MeaningResultsList(
                    query = query,
                    bookNames = bookNames,
                    onVerseClicked = { bookId, chapter, verse -> openVerse(query, bookId, chapter, verse) },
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
                            submitSearch()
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
                when {
                    wordsCrisis || searchState.results.isNotEmpty() -> WordResultsList(
                        query = searchState.query,
                        searchedVerses = searchState.results,
                        testament = if (isReference) TestamentFilter.WHOLE_BIBLE else testament,
                        isReference = isReference,
                        showSpread = !isReference && !typingInLandscape,
                        bookNames = bookNames,
                        onVerseClicked = { bookId, chapter, verse -> openVerse(searchState.query, bookId, chapter, verse) },
                        words = words,
                        onFindHelpline = onFindHelpline.takeIf { wordsCrisis },
                        onShowAll = { testament = TestamentFilter.WHOLE_BIBLE },
                        placeholders = showPlaceholders
                    )
                    // A licensed version's first verses can all lack the phrase, with more to look at (#648).
                    searchState.isSearching || searchState.isFindingMore -> if (showPlaceholders) SearchPlaceholders()
                    searchState.hasError || searchState.moreFailed -> SearchErrorState(onRetry = submitSearch)
                    searchState.query.isEmpty() -> {
                        // The example verse is in the version's own book names (#88).
                        val reference = "${bookNames[JOHN_BOOK_ID] ?: BibleBooks.getBookById(JOHN_BOOK_ID)?.name ?: "John"} 3:16"
                        WordsEmptyState(recent = recent, reference = reference, examples = examples, onSearch = runSearch)
                    }
                    else -> SearchNoResultsState(
                        state = searchState,
                        note = noResultsNote,
                        step = noResultsStep,
                        onStep = { step ->
                            keyboardController?.hide()
                            when (step) {
                                NoResultsStep.RETRY -> submitSearch()
                                NoResultsStep.WITHOUT_QUOTES -> bibleViewModel.searchWithoutQuotes()
                                NoResultsStep.MEANING -> {
                                    noWordsFor = searchState.query
                                    bibleViewModel.onSearchModeChange(SearchMode.MEANING)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

/** The field and the Exact words / By meaning switch. The field keeps the focus when the phone is turned (#680). */
@Composable
internal fun SearchHeader(
    searchText: String,
    onTextChange: (String) -> Unit,
    onSearch: () -> Unit,
    mode: SearchMode,
    meaningEnabled: Boolean,
    onModeChange: (SearchMode) -> Unit
) {
    // In landscape the switch sits beside the field: under it, the keyboard would leave no room for
    // results (#435).
    val landscape = isCompactHeight()
    PairLayout(
        sideBySide = landscape,
        // As wide as its labels: the rest of the row is the field's (#654).
        secondWeight = 0f,
        first = {
            SearchBar(
                searchText = searchText,
                onTextChange = onTextChange,
                onSearch = onSearch,
                placeholder = stringResource(R.string.search_verse_placeholder),
                // Search by meaning takes whole sentences: let them wrap (#443).
                maxLines = 3,
                // Landscape has no height to spare (#654).
                verticalPadding = if (landscape) 0.dp else Spacing.sm
            )
        },
        second = {
            SearchModeSwitch(
                mode = mode,
                meaningEnabled = meaningEnabled,
                onSelect = onModeChange,
                modifier = if (landscape) Modifier.padding(end = Spacing.lg).widthIn(max = LANDSCAPE_SWITCH_MAX_WIDTH)
                else Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm)
            )
        }
    )
}

private const val JOHN_BOOK_ID = 43

/** Room for both labels with the check mark, in every app language (#435), and still some for the field. */
private val LANDSCAPE_SWITCH_MAX_WIDTH = 360.dp

/** What a switch's button holds besides its label: Material's 12 dp at each side, and the icon with its 8 dp gap. */
private val SWITCH_BUTTON_EXTRAS = 24.dp + SegmentedButtonDefaults.IconSize + 8.dp

/** Material's alpha for disabled content. */
private const val DISABLED_ALPHA = 0.38f

/** Verse text in results, in the reader's serif (#440), smaller than the reader's own 18 sp. */
private val ResultVerseStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 16.sp, lineHeight = 26.sp)

/** The prompt over the tiles before a search, in both modes (#440, #596), in the reading serif. */
private val EmptyPromptStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 28.sp)

/** A result's reference: the label size, a little bolder so it leads the card (#440). */
@Composable
private fun referenceStyle() = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)

/**
 * "Exact words | By meaning" (#435): which search ran, and one tap to run the other. TalkBack
 * reads each as a radio button with its state, in a group. The one not chosen shows what it
 * does (#440): letters for exact words, a spark for meaning. In large text, where a label has no
 * room beside its icon, both icons go, the chosen label is bold and
 * the labels can take two lines (#673).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchModeSwitch(
    mode: SearchMode,
    meaningEnabled: Boolean,
    onSelect: (SearchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple(SearchMode.WORDS, stringResource(R.string.search_mode_words), Icons.Outlined.TextFields),
        Triple(SearchMode.MEANING, stringResource(R.string.search_mode_meaning), Icons.Outlined.AutoAwesome)
    )
    // Dimmed the usual Material way when off (a verse reference): the defaults left it looking tappable.
    val disabled = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    val colors = appSegmentedButtonColors().copy(disabledInactiveContentColor = disabled)
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier, propagateMinConstraints = true) {
        // Material gives the label the whole button and draws the icon outside what's left (#673).
        val iconsFit = with(LocalDensity.current) {
            val widestLabel = options.maxOf { (_, label, _) ->
                measurer.measure(label, labelStyle, softWrap = false, maxLines = 1).size.width
            }
            widestLabel.toDp() + SWITCH_BUTTON_EXTRAS <= maxWidth / options.size
        }
        // Equal heights, for when only one of the labels takes two lines.
        SingleChoiceSegmentedButtonRow(modifier = Modifier.height(IntrinsicSize.Min)) {
            options.forEachIndexed { index, (option, label, icon) ->
                val selected = option == mode
                SegmentedButton(
                    selected = selected,
                    onClick = { onSelect(option) },
                    enabled = option == SearchMode.WORDS || meaningEnabled,
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    colors = colors,
                    modifier = Modifier.fillMaxHeight(),
                    icon = {
                        if (iconsFit) {
                            SegmentedButtonDefaults.Icon(active = selected) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize))
                            }
                        }
                    }
                ) {
                    // Where nothing sets the row's width (landscape), it's the narrowest its buttons say
                    // they can be, which for text is its longest word: this says the whole label.
                    Text(
                        label,
                        // Stands in for the check mark: the fill alone is faint in some themes.
                        fontWeight = if (selected && !iconsFit) FontWeight.Bold else null,
                        textAlign = TextAlign.Center,
                        maxLines = if (iconsFit) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(IntrinsicSize.Max)
                    )
                }
            }
        }
    }
}

/**
 * Over Exact words' results (#596): how many verses there are, and the testament chips. Side by
 * side in landscape, which has no room for two lines. Until a licensed version has listed all it
 * has, the count is "20+", "finding more" while it does (#636), or the ESV's own total (#645), and the
 * chips have none. One that isn't all saved on the phone keeps the "+", on the chips too (#703).
 */
@Composable
private fun WordsSummary(
    state: SearchUiState,
    versionName: String,
    selected: TestamentFilter,
    onSelect: (TestamentFilter) -> Unit
) {
    val showCount = state.countsWholeVersion
    val count: @Composable (Modifier) -> Unit = { countModifier ->
        Text(
            text = wordsCount(state, versionName),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = countModifier
        )
    }
    if (isCompactHeight()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.lg)
        ) {
            if (showCount) count(Modifier.padding(end = Spacing.sm))
            TestamentChips(state, selected, onSelect)
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showCount) count(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.xs))
            // Scrolls sideways when the labels don't fit (long in some languages, or with a large font).
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.lg)
            ) {
                TestamentChips(state, selected, onSelect)
            }
        }
    }
}

/**
 * Only what was found in the whole version is "in the BSB": not the saved chapters alone, nor close
 * matches for a word it doesn't have. A note says so in the count's place.
 */
private val SearchUiState.countsWholeVersion: Boolean get() = !savedChaptersOnly && closeMatchesFor == null

/** "96 verses in the BSB", or as much as is known so far. */
@Composable
private fun wordsCount(state: SearchUiState, versionName: String): String {
    val found = state.results.size
    val total = state.inBibleOrder?.total
    return when {
        state.isComplete -> pluralStringResource(R.plurals.search_count, found, found, versionName)
        // Crossway says how many there are before they're all listed (#645).
        total != null && !state.isFinished -> stringResource(R.string.search_count_of_total, total, versionName, found)
        state.isFindingMore -> stringResource(R.string.search_count_finding_more, found)
        else -> pluralStringResource(R.plurals.search_count_at_least, found, found, versionName)
    }
}

/**
 * What TalkBack says about an Exact words search (#650): what the screen shows in place of, or above,
 * the verses. [crisis]: the help card is first on the screen, so it's heard first.
 */
@Composable
private fun wordsAnnouncement(
    outcome: SearchOutcome,
    state: SearchUiState,
    versionName: String,
    crisis: Boolean,
    noResultsNote: String?
): String = spokenLines(
    if (crisis) stringResource(R.string.ai_crisis_title) else null,
    when (outcome) {
        SearchOutcome.OFFERED -> null // By meaning's only: Exact words searches as you type.
        SearchOutcome.SEARCHING -> stringResource(R.string.search_searching)
        SearchOutcome.FAILED -> stringResource(R.string.search_error)
        // The help card has no room for the note, nor for a button to search another way.
        SearchOutcome.NONE -> spokenLines(noResultsTitle(state), noResultsNote.takeUnless { crisis && !state.savedChaptersOnly })
        SearchOutcome.FOUND -> spokenLines(
            if (state.savedChaptersOnly) stringResource(R.string.search_saved_chapters_only, versionName) else null,
            state.closeMatchesFor?.let { stringResource(R.string.search_close_matches, it) },
            if (state.countsWholeVersion) wordsCount(state, versionName)
            else pluralStringResource(R.plurals.search_spoken_found, state.results.size, state.results.size),
            if (state.wholeWordsOnly) stringResource(R.string.search_whole_words_only, versionName) else null,
            if (state.moreFailed) stringResource(R.string.search_more_failed) else null
        )
    }
)

/** The same for By meaning. A crisis has only the help card and its passages, whatever the server said (#643). */
@Composable
private fun meaningAnnouncement(outcome: SearchOutcome, state: MeaningSearchState): String {
    val keyPassages = if (state.keyPassages.isEmpty()) null else stringResource(R.string.search_section_key_passages)
    if (state.crisis) return spokenLines(stringResource(R.string.ai_crisis_title), keyPassages)
    return when (outcome) {
        SearchOutcome.OFFERED -> spokenLines(
            stringResource(R.string.search_mode_meaning),
            stringResource(R.string.search_spoken_press_search)
        )
        SearchOutcome.SEARCHING -> stringResource(R.string.search_meaning_loading)
        SearchOutcome.FAILED -> stringResource(
            if (state.status == MeaningSearchStatus.OFFLINE) R.string.search_meaning_offline else R.string.search_meaning_unavailable
        )
        SearchOutcome.NONE -> spokenLines(
            stringResource(R.string.search_no_results, state.query),
            stringResource(R.string.search_meaning_no_results_hint)
        )
        SearchOutcome.FOUND -> spokenLines(
            keyPassages,
            if (state.results.isEmpty()) stringResource(R.string.search_meaning_none)
            else pluralStringResource(R.plurals.search_spoken_found_meaning, state.results.size, state.results.size)
        )
    }
}

/** A line each, which TalkBack pauses between in every language. */
private fun spokenLines(vararg lines: String?): String = lines.filterNotNull().joinToString("\n")

/** "All · 96", "Old · 71", "New · 25". TalkBack reads the testament's whole name. */
@Composable
private fun TestamentChips(state: SearchUiState, selected: TestamentFilter, onSelect: (TestamentFilter) -> Unit) {
    val options = listOf(
        Triple(TestamentFilter.WHOLE_BIBLE, R.string.search_filter_all, R.string.search_filter_whole_bible),
        Triple(TestamentFilter.OLD_TESTAMENT, R.string.search_filter_old, R.string.search_filter_old_testament),
        Triple(TestamentFilter.NEW_TESTAMENT, R.string.search_filter_new, R.string.search_filter_new_testament)
    )
    val counts = remember(state.results) { options.map { (option) -> option.apply(state.results).size } }
    options.forEachIndexed { i, (option, label, fullName) ->
        val isSelected = option == selected
        val number = countText(counts[i], atLeast = state.mayMissSome)
        val spoken = stringResource(fullName) + if (state.isFinished) ", $number" else ""
        FilterChip(
            selected = isSelected,
            onClick = { onSelect(option) },
            label = {
                Text(
                    text = stringResource(label) + if (state.isFinished) " · $number" else "",
                    modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }
                )
            },
            leadingIcon = if (isSelected) {
                { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            } else null,
            // Selected like the mode switch above it: secondaryContainer, solid black or white in Ink.
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

/** "6,749" as the app's language writes it. */
@Composable
private fun localNumber(number: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(number, locale) { NumberFormat.getIntegerInstance(locale).format(number) }
}

/** [localNumber], as "134+" when there may be more than those found ([atLeast], #703). None found is just "0". */
@Composable
private fun countText(number: Int, atLeast: Boolean): String =
    if (atLeast && number > 0) stringResource(R.string.search_number_at_least, localNumber(number)) else localNumber(number)

/** Search's "Recent" (#440): [onRun] searches one again, [onRemove] forgets just that one (#652). */
private class RecentList(
    val searches: List<String>,
    val onRun: (String) -> Unit,
    val onRemove: (String) -> Unit,
    val onClear: () -> Unit
)

/** "Recent" with Clear at its end, then the past searches as chips (#440, #596). Nothing without any. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSection(recent: RecentList) {
    if (recent.searches.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Spacing.md)) {
        AccentHeader(stringResource(R.string.search_recent_title), Modifier.weight(1f))
        TextButton(onClick = recent.onClear) { Text(stringResource(R.string.search_recent_clear)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        recent.searches.forEach { search ->
            RecentSearchChip(search, onClick = { recent.onRun(search) }, onRemove = { recent.onRemove(search) })
        }
    }
}

/** A section title in the design's accent ("Try one of these"). */
@Composable
private fun AccentHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() }
    )
}

/** An example on Exact words' empty screen: what kind of search it is, and the search it runs. */
private class Example(val label: Int, val search: String, val icon: ImageVector, val swatch: Color)

/**
 * Exact words before a search (#596), in By meaning's style: the prompt, a tile for each thing it
 * finds (a word, a phrase, a verse), recent searches, then more words to try (#88). Scrolls, so
 * landscape reaches all of it.
 */
@Composable
private fun WordsEmptyState(recent: RecentList, reference: String, examples: SearchExamples, onSearch: (String) -> Unit) {
    // A version whose language has no list, or none of whose words find anything, has only the verse.
    // Until that's known, the other two are there without an example, so no tile moves under a finger.
    val pending = "".takeIf { examples.checking }
    val tiles = listOfNotNull(
        (examples.word ?: pending)?.let { Example(R.string.search_example_word, it, Icons.Outlined.TextFields, HighlightColors.Yellow) },
        (examples.phrase ?: pending)?.let { Example(R.string.search_example_phrase, it, Icons.Outlined.FormatQuote, HighlightColors.Blue) },
        Example(R.string.search_example_verse, reference, Icons.AutoMirrored.Outlined.MenuBook, HighlightColors.Green)
    )
    // Side by side, the largest fonts would break words in the middle.
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xl)
    ) {
        Text(
            text = stringResource(R.string.search_words_empty_prompt),
            style = EmptyPromptStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = Spacing.lg).semantics { heading() }
        )
        TileGrid(tiles, columns = if (largeFont) 1 else 3) { example, tileModifier ->
            ExampleTile(example, onClick = { if (example.search.isNotEmpty()) onSearch(example.search) }, modifier = tileModifier)
        }
        RecentSection(recent)
        if (examples.more.isEmpty()) return@Column
        AccentHeader(
            stringResource(R.string.search_suggestions_title),
            Modifier.padding(top = Spacing.xl, bottom = Spacing.sm)
        )
        val columns = when {
            largeFont -> 1
            isCompactHeight() -> 3
            else -> 2
        }
        TileGrid(examples.more.withIndex().toList(), columns) { (i, word), tileModifier ->
            WordTile(word, HighlightColors.palette[i % HighlightColors.palette.size], onClick = { onSearch(word) }, modifier = tileModifier)
        }
    }
}

/** From this font size on, tiles that hold a single word get the whole width. */
private const val LARGE_FONT_SCALE = 1.5f

/** [items] in rows of [columns] equal tiles. */
@Composable
private fun <T> TileGrid(items: List<T>, columns: Int, tile: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        items.chunked(columns).forEach { row ->
            // Tiles in a row share a height when one label wraps to two lines.
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP), modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
                // An unfilled last row keeps its tiles the width of the rest.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A topic tile on By meaning's empty screen (#440): its label, the search it runs, and its
 *  color, one of the highlight swatches. */
private class Topic(val label: Int, val query: Int, val icon: ImageVector, val swatch: Color)

// Calm hues for worry and grief, warm ones for forgiveness and hope, green for strength. Blue
// twice, never side by side: there are five swatches for six topics.
private val TOPICS = listOf(
    Topic(R.string.search_topic_anxious, R.string.search_topic_anxious_query, Icons.Outlined.Air, HighlightColors.Blue),
    Topic(R.string.search_topic_alone, R.string.search_topic_alone_query, Icons.Outlined.Person, HighlightColors.Purple),
    Topic(R.string.search_topic_forgiveness, R.string.search_topic_forgiveness_query, Icons.Outlined.FavoriteBorder, HighlightColors.Pink),
    Topic(R.string.search_topic_hope, R.string.search_topic_hope_query, Icons.Outlined.WbSunny, HighlightColors.Yellow),
    Topic(R.string.search_topic_grief, R.string.search_topic_grief_query, Icons.Outlined.WaterDrop, HighlightColors.Blue),
    Topic(R.string.search_topic_strength, R.string.search_topic_strength_query, Icons.Outlined.Landscape, HighlightColors.Green)
)

/**
 * By meaning before a search (#435, #440): the prompt, topic tiles that each run a search by
 * meaning, then recent searches as chips. Two tiles a row, three in landscape.
 */
@Composable
private fun MeaningEmptyState(recent: RecentList, onTopic: (String) -> Unit) {
    val columns = if (isCompactHeight()) 3 else 2
    val queries = TOPICS.map { stringResource(it.query) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xl)
    ) {
        Text(
            text = stringResource(R.string.search_meaning_empty_prompt),
            style = EmptyPromptStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = stringResource(R.string.search_meaning_topics_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.lg)
        )
        TileGrid(TOPICS.indices.toList(), columns) { i, tileModifier ->
            TopicTile(TOPICS[i], onClick = { onTopic(queries[i]) }, modifier = tileModifier)
        }
        RecentSection(recent)
    }
}

private val TILE_GAP = Spacing.sm
private val TILE_HEIGHT = 84.dp
private val TILE_ICON_SIZE = 32.dp

/**
 * One topic (#440, option C): centered, its highlight color as a soft tint behind it and solid in
 * the round icon, so the six are told apart at a glance in every theme (Ink too, as highlights
 * are). The label says what it is; the color only helps find it again.
 */
@Composable
private fun TopicTile(topic: Topic, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconTile(topic.icon, topic.swatch, onClick, modifier) {
        Text(
            text = stringResource(topic.label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm)
        )
    }
}

/** "A word" over "grace" (#596): a topic tile whose example, in the reading serif, is what it searches. */
@Composable
private fun ExampleTile(example: Example, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconTile(example.icon, example.swatch, onClick, modifier) {
        Text(
            text = stringResource(example.label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm)
        )
        Text(
            text = example.search,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

/** A tile tinted with [swatch], with [icon] in a solid circle of it over [content], centered. */
@Composable
private fun IconTile(
    icon: ImageVector,
    swatch: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = topicTileFill(swatch, MaterialTheme.colorScheme, isSystemInDarkTheme()),
        modifier = modifier.heightIn(min = TILE_HEIGHT)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(Spacing.md)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(TILE_ICON_SIZE).background(swatch, CircleShape)
            ) {
                // Dark on every swatch, like the highlight picker's check mark (#248).
                Icon(icon, contentDescription = null, tint = HighlightColors.CheckMark, modifier = Modifier.size(18.dp))
            }
            content()
        }
    }
}

/** One of "Try one of these" (#596): the word beside its first letter, on a tint of [swatch]. */
@Composable
private fun WordTile(word: String, swatch: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = topicTileFill(swatch, MaterialTheme.colorScheme, isSystemInDarkTheme()),
        modifier = modifier.heightIn(min = WORD_TILE_HEIGHT)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(TILE_ICON_SIZE).background(swatch, CircleShape).clearAndSetSemantics {}
            ) {
                Text(
                    text = word.substring(0, word.offsetByCodePoints(0, 1)).uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Serif,
                        // A picture of the word, sized like the icons: it must fit its circle at any font size.
                        fontSize = with(LocalDensity.current) { 16.dp.toSp() },
                        lineHeight = with(LocalDensity.current) { 20.dp.toSp() }
                    ),
                    color = HighlightColors.CheckMark
                )
            }
            Text(text = word, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private val WORD_TILE_HEIGHT = 56.dp

/**
 * "No results for …". A licensed version's search looks at a limited number of verses, and a phrase
 * may be in none of those (#645): then it can't say there are none.
 */
@Composable
private fun noResultsTitle(state: SearchUiState): String =
    if (state.truncated) stringResource(R.string.search_no_results_so_far, LicensedWordSearch.MAX_RESULTS, unquoted(state.query))
    else stringResource(R.string.search_no_results, unquoted(state.query))

/** Why Exact words found nothing (#649), or what to try, when there's something to say. */
@Composable
private fun noResultsNote(
    state: SearchUiState,
    versionName: String,
    nameOf: (bookId: Int) -> String,
    unsupportedReference: Boolean,
    step: NoResultsStep?
): String? {
    val missing = state.missingPassage
    return when {
        // It may well be in a chapter not opened yet (#378).
        state.savedChaptersOnly -> stringResource(R.string.search_saved_chapters_only, versionName)
        missing is MissingPassage.NoChapter ->
            pluralStringResource(R.plurals.search_missing_chapter, missing.chapters, nameOf(missing.bookId), missing.chapters)
        missing is MissingPassage.NoVerse ->
            pluralStringResource(R.plurals.search_missing_verse, missing.lastVerse, "${nameOf(missing.bookId)} ${missing.chapter}", missing.lastVerse)
        missing is MissingPassage.LeftOut -> stringResource(R.string.search_verse_left_out, versionName)
        unsupportedReference -> stringResource(R.string.search_reference_hint, "${nameOf(JOHN_BOOK_ID)} 3:16-18")
        // The word may only be there in a longer form, or not be typed to its end yet (#707). In the hint's
        // place, not with it: both would push the button that searches by meaning behind the keyboard.
        state.wholeWordsOnly -> stringResource(R.string.search_whole_words_only, versionName)
        step == NoResultsStep.MEANING -> stringResource(R.string.search_no_results_hint)
        else -> null
    }
}

/** Exact words found nothing (#649): the [note], and the [step] most likely to help. */
@Composable
private fun SearchNoResultsState(state: SearchUiState, note: String?, step: NoResultsStep?, onStep: (NoResultsStep) -> Unit) {
    SearchMessageState(icon = Icons.Outlined.SearchOff, title = noResultsTitle(state), note = note) {
        when (step) {
            NoResultsStep.RETRY -> Button(onClick = { onStep(step) }) { Text(stringResource(R.string.action_retry)) }
            NoResultsStep.WITHOUT_QUOTES -> Button(onClick = { onStep(step) }) {
                Text(stringResource(R.string.search_without_quotes), textAlign = TextAlign.Center)
            }
            NoResultsStep.MEANING -> Button(onClick = { onStep(step) }) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Text(stringResource(R.string.search_by_meaning), textAlign = TextAlign.Center, modifier = Modifier.padding(start = Spacing.sm))
            }
            null -> Unit
        }
    }
}

/** By meaning found nothing close (#653), as for "asdfgh". [onExactWords] is null when those found nothing either. */
@Composable
private fun MeaningNoResultsState(query: String, onExactWords: (() -> Unit)?) {
    SearchMessageState(
        icon = Icons.Outlined.SearchOff,
        title = stringResource(R.string.search_no_results, query),
        note = stringResource(R.string.search_meaning_no_results_hint)
    ) {
        if (onExactWords != null) Button(onClick = onExactWords) {
            Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Text(stringResource(R.string.search_exact_words), textAlign = TextAlign.Center, modifier = Modifier.padding(start = Spacing.sm))
        }
    }
}

@Composable
private fun SearchErrorState(onRetry: () -> Unit) {
    SearchMessageState(icon = Icons.Outlined.ErrorOutline, title = stringResource(R.string.search_error)) {
        Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}

/**
 * A message in place of results, centered while it fits. The keyboard leaves little room for it, and
 * in landscape almost none (#649): so it scrolls, and goes without its icon there and while typing,
 * which keeps the [action] in view over a portrait keyboard. Over a landscape one the [action] sits
 * beside the text (#654), or only the title would show. Scrolling it puts the keyboard away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchMessageState(icon: ImageVector, title: String, note: String? = null, action: @Composable () -> Unit) {
    val compact = isCompactHeight() || WindowInsets.isImeVisible
    val scrollState = rememberScrollState()
    HideKeyboardOnScroll(scrollState)
    if (isCompactHeight() && WindowInsets.isImeVisible) {
        Row(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            action()
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = Spacing.xl, vertical = if (compact) Spacing.sm else Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!compact) Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(bottom = Spacing.lg).size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (note != null) Text(
            text = note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm)
        )
        Box(Modifier.padding(top = Spacing.md)) { action() }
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

/** The word search's paging and notes (#382, #378), and [onLoadMore] to retry its next results. */
private class WordsStatus(
    val state: SearchUiState,
    val versionName: String,
    val onLoadMore: () -> Unit,
    /** Runs the whole search again: only saved chapters were searched, or it failed. */
    val onRetry: () -> Unit,
    /** A licensed version's publisher site and notice, for the credit under its results (#377). */
    val publisherUrl: String? = null,
    val notice: String? = null,
    val onOpenLink: (String) -> Unit = {}
)

/**
 * Exact words' results (#435), as cards with the searched words marked (#440), in the chosen
 * [testament]: a bar of where in the Bible they fall, then each book's under its header (#596). Verses
 * with the words together, as a phrase, come before the ones that only have them somewhere (#648).
 * A verse looked up by its reference ([isReference]) is just its cards. [onFindHelpline] is there when the phone's own crisis phrases match the query
 * (#444): the Bible Helper's help card comes first, before any verse, and stays even when no
 * verse has these words.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordResultsList(
    query: String,
    searchedVerses: List<VerseUI>,
    testament: TestamentFilter,
    isReference: Boolean,
    showSpread: Boolean,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit,
    words: WordsStatus,
    onFindHelpline: (() -> Unit)?,
    onShowAll: () -> Unit,
    placeholders: Boolean
) {
    val shown = remember(searchedVerses, testament) { testament.apply(searchedVerses) }
    val paged = words.state.isPaged
    val phraseVerses = words.state.phraseVerses
    val groups = remember(shown, phraseVerses, paged) { groupByPhrase(shown, phraseVerses, paged) }
    val searched = remember(query) { SearchQuery.parse(query) }
    // While a licensed version's results arrive, the bar is there from the first one and fills in
    // (#636), so it never pushes the list down later.
    val spreadShown = showSpread && words.state.canShowSpread(testament) && if (paged) shown.isNotEmpty() else shown.size > 1
    // Paged results repeat a book's header, unless they come in Bible order.
    val countBooks = words.state.isFinished && (!paged || words.state.inBibleOrder != null)
    val nameOf: (Int) -> String = { bookNames[it] ?: BibleBooks.getBookById(it)?.name ?: "Unknown" }
    // A fresh scroll position per query, version (#646) and testament: new results start at the top, while Back
    // from a verse still restores where the user was in these results.
    key(query, words.state.versionId, testament) {
        val listState = rememberLazyListState()
        HideKeyboardOnScroll(listState)
        // The list keeps the item it shows at the top, so a bar that arrives above it (the landscape
        // keyboard closed) would be out of view. Never once the person has scrolled.
        LaunchedEffect(spreadShown) {
            if (spreadShown && listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) listState.scrollToItem(0)
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.sm)) {
            if (onFindHelpline != null) {
                item(key = "crisis_card") {
                    AiCrisisCard(
                        onFindHelpline = onFindHelpline,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    )
                }
                if (searchedVerses.isEmpty()) when {
                    words.state.isSearching || words.state.isFindingMore -> if (placeholders) placeholderItems()
                    words.state.hasError || words.state.moreFailed -> item(key = "words_error") { SectionNote(stringResource(R.string.search_error), onRetry = words.onRetry) }
                    else -> item(key = "words_none") { SectionNote(noResultsTitle(words.state)) }
                }
            }
            wordsNotes(words)
            // Only when there are none, not when none were found yet or before the list's limit (#645):
            // the rows at the end say that.
            if (searchedVerses.isNotEmpty() && shown.isEmpty() && words.state.isCompleteFor(testament)) item(key = "words_none_in_testament") {
                SectionNote(
                    stringResource(
                        if (testament == TestamentFilter.OLD_TESTAMENT) R.string.search_filter_none_old else R.string.search_filter_none_new
                    ),
                    onRetry = onShowAll,
                    action = R.string.search_show_all_results
                )
            }
            if (spreadShown) item(key = "words_spread") {
                // The same "+" as the count over it, whatever the reason (#703).
                BibleSpread(shown, atLeast = words.state.mayMissSome || !words.state.isCompleteFor(testament))
            }
            for (group in groups) {
                if (group.withPhrase != null) item(key = "words_group_${group.withPhrase}") {
                    WordsGroupHeader(
                        stringResource(if (group.withPhrase) R.string.search_group_phrase else R.string.search_group_words),
                        count = group.verses.size.takeIf { words.state.isFinished },
                        atLeast = words.state.mayMissSome
                    )
                }
                // The phrase is marked as one piece; elsewhere each word on its own.
                val marked = if (group.marksPhrase) searched.asPhrase ?: searched else searched
                for (book in group.books) {
                    if (!isReference) stickyHeader(key = book.key) {
                        BookHeader(nameOf(book.bookId), count = book.verses.size.takeIf { countBooks }, atLeast = words.state.mayMissSome)
                    }
                    // One row per verse makes this unique, unlike VerseUI.id's string hash.
                    items(book.verses, key = { "${it.bookId}_${it.chapter}_${it.verse}" }) { verse ->
                        WordResultCard(
                            reference = "${nameOf(book.bookId)} ${verse.chapter}:${verse.verse}",
                            // The count names the version for the rest; a licensed one's tag stays with its text (#383).
                            versionName = words.versionName.takeIf { isReference || words.publisherUrl != null },
                            text = verse.text,
                            query = marked.takeUnless { isReference },
                            onClick = { onVerseClicked(verse.bookId!!, verse.chapter!!, verse.verse!!) }
                        )
                    }
                }
            }
            moreWords(words)
            // Where a list that hit its limit stopped (#645), unless the chosen testament is all there.
            if (words.state.truncated && searchedVerses.isNotEmpty() && !words.state.isCompleteFor(testament)) item(key = "words_truncated") {
                val listed = searchedVerses.size
                val upTo = words.state.inBibleOrder?.upTo
                SectionNote(
                    if (upTo != null) stringResource(R.string.search_truncated_up_to, listed, nameOf(upTo.bookId))
                    else stringResource(R.string.search_truncated, listed)
                )
            }
            if (searchedVerses.isNotEmpty()) wordsCredit(words)
        }
    }
}

/**
 * Where in the Bible the results fall (#596): a slim bar, a stretch per part of the Bible as long
 * as its share, and under it each part's name and count. The names and counts say it all in text;
 * the bar and its colors only make it quick to see, so TalkBack skips them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BibleSpread(verses: List<VerseUI>, atLeast: Boolean) {
    val counts = remember(verses) { BiblePart.counts(verses) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth().height(SPREAD_BAR_HEIGHT).clip(CircleShape)
        ) {
            counts.forEach { (part, count) ->
                // One verse among thousands is still there to see.
                val share = (count.toFloat() / verses.size).coerceAtLeast(MIN_SPREAD_SHARE)
                Box(Modifier.weight(share).fillMaxHeight().background(biblePartColor(part)))
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.padding(top = Spacing.sm)
        ) {
            counts.forEach { (part, count) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Box(Modifier.size(SPREAD_DOT_SIZE).background(biblePartColor(part), CircleShape))
                    Text(
                        text = "${stringResource(part.label)} ${countText(count, atLeast)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private val BiblePart.label: Int
    get() = when (this) {
        BiblePart.LAW -> R.string.book_group_law
        BiblePart.HISTORY -> R.string.book_group_history
        BiblePart.POETRY -> R.string.search_part_poetry
        BiblePart.PROPHETS -> R.string.search_part_prophets
        BiblePart.GOSPELS -> R.string.book_group_gospels
        BiblePart.LETTERS -> R.string.search_part_letters
    }

private val SPREAD_BAR_HEIGHT = 8.dp
private val SPREAD_DOT_SIZE = 8.dp
private const val MIN_SPREAD_SHARE = 0.015f

/** "Verses with this phrase  17" over its books (#648), in the accent like the screen's other section titles. */
@Composable
private fun WordsGroupHeader(title: String, count: Int?, atLeast: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() }
            .padding(start = Spacing.lg + Spacing.xs, end = Spacing.lg + Spacing.xs, top = Spacing.lg)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (count != null) Text(
            text = countText(count, atLeast),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = Spacing.sm)
        )
    }
}

/** "Psalms  23", pinned while its verses scroll under it, in the bold serif the book picker and
 *  About this book use for their first level (#593, #594). [count] is null while more may come. */
@Composable
private fun BookHeader(name: String, count: Int?, atLeast: Boolean) {
    // Painted in the page color, so the cards scrolling under it don't show through.
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { heading() }
                .padding(start = Spacing.lg + Spacing.xs, end = Spacing.lg + Spacing.xs, top = Spacing.md, bottom = Spacing.xs)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (count != null) Text(
                text = countText(count, atLeast),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.sm)
            )
        }
    }
}

/**
 * One Exact words result (#440): a rounded card with the reference in the accent, the version at
 * its end when it's given, and the verse with [query]'s words marked as search found them.
 *
 * surfaceContainer, not the design's surfaceContainerLow: in Parchment and Ink light that one is
 * within a shade of the page, so the cards vanished into it.
 */
@Composable
private fun WordResultCard(reference: String, versionName: String?, text: String, query: SearchQuery?, onClick: () -> Unit) {
    val mark = SpanStyle(
        background = MaterialTheme.colorScheme.searchMark,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        fontWeight = FontWeight.SemiBold
    )
    val marked = remember(text, query, mark) {
        val ranges = if (query == null) emptyList() else searchMatchRanges(text, query)
        buildAnnotatedString {
            var at = 0
            for (range in ranges) {
                append(text.substring(at, range.first))
                withStyle(mark) { append(text.substring(range.first, range.last + 1)) }
                at = range.last + 1
            }
            append(text.substring(at))
        }
    }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.searchResultCard,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = CARD_GAP / 2)
    ) {
        Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = reference,
                    style = referenceStyle(),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (versionName != null) Text(
                    text = versionName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = Spacing.sm)
                )
            }
            Text(
                text = marked,
                style = ResultVerseStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = Spacing.xs)
            )
        }
    }
}

private val CARD_GAP = Spacing.sm

/**
 * By meaning's results (#287, #435), from the server once the search is submitted. When the
 * query matched a topic guide, its "Key passages" card comes first (#320, #440), then the verses
 * "Related by meaning". When that guide is the crisis guide, the Bible Helper's help card and then
 * passages of comfort are all there is (#324, #643), also offline or unavailable when the phone's own
 * crisis phrases match (#330).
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
                // No "Related by meaning": those verses sound like the search, so they'd be about
                // wanting to die. No offline note either: a retry would bring nothing more (#643).
                if (meaning.state.status == MeaningSearchStatus.DONE) reportLink(meaning.onReport)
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
            if (!crisis) meaningSection(meaning, meaningSlow, bookNames, onVerseClicked)
        }
    }
}

/** Scrolling the results (or the message in their place, #649) puts the keyboard away, so they get the whole screen. */
@Composable
private fun HideKeyboardOnScroll(listState: ScrollableState) {
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) keyboardController?.hide()
    }
}

/** Above the word results: only saved chapters were searched (#378), a corrected spelling was (#382), or only whole words (#707). */
private fun LazyListScope.wordsNotes(words: WordsStatus) {
    if (words.state.savedChaptersOnly) item(key = "words_saved_only") {
        // The connection may be back: this list never becomes the whole search by itself (#649).
        SectionNote(stringResource(R.string.search_saved_chapters_only, words.versionName), onRetry = words.onRetry)
    }
    words.state.closeMatchesFor?.let { typed ->
        item(key = "words_close_matches") { SectionNote(stringResource(R.string.search_close_matches, typed)) }
    }
    // In the list, not under the count, so it scrolls away: landscape has no room to keep it.
    if (words.state.wholeWordsOnly && words.state.results.isNotEmpty()) item(key = "words_whole_only") {
        SectionNote(stringResource(R.string.search_whole_words_only, words.versionName))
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
        LinkText(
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
 * Below the word results, while a licensed version has more (#382): a loading row while they're
 * found in the background (#636), or Retry after a failure.
 */
private fun LazyListScope.moreWords(words: WordsStatus) {
    val state = words.state
    if (!state.canLoadMore) return
    if (state.moreFailed) {
        item(key = "words_more_failed") { SectionNote(stringResource(R.string.search_more_failed), onRetry = words.onLoadMore) }
        return
    }
    item(key = "words_more") {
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
    keyPassagesSection(meaning, bookNames, onVerseClicked)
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
                MeaningResultRow(
                    reference = meaning.taggedReference("$bookName ${verse.chapter}:${verse.verse}", verse.versionId),
                    text = verse.text,
                    onClick = { onVerseClicked(verse.bookId, verse.chapter, verse.verse) }
                )
            }
            reportLink(meaning.onReport)
        }
    }
}

/**
 * "These results didn't help" (#402). Quiet, under everything the server found, and only once it
 * answered: offline there's nothing to report, and the sheet says so if the connection drops before Send.
 */
private fun LazyListScope.reportLink(onReport: (() -> Unit)?) {
    if (onReport == null) return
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

/**
 * The "Key passages" card (#320, #440), when the search is done and a guide matched, or for a crisis
 * even when the server didn't answer (#643): one chip per
 * passage, opening it in the reader. Only references, no verse text, so no version tag is owed.
 */
private fun LazyListScope.keyPassagesSection(
    meaning: MeaningSection,
    bookNames: Map<Int, String>,
    onVerseClicked: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val state = meaning.state
    if (state.keyPassages.isEmpty()) return
    item(key = "key_passages") {
        KeyPassagesCard(
            references = state.keyPassages.map { passage ->
                formatVerseReference(passage.reference) { bookNames[it] ?: BibleBooks.getBookById(it)?.name ?: "Unknown" } to {
                    onVerseClicked(passage.reference.bookId, passage.reference.chapter, passage.reference.startVerse ?: 1)
                }
            }
        )
    }
}

private val KEY_CHIP_HEIGHT = 32.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyPassagesCard(references: List<Pair<String, () -> Unit>>) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md)
    ) {
        Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.md, top = Spacing.md, bottom = Spacing.xs)) {
            Text(
                text = stringResource(R.string.search_section_key_passages),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() }.padding(bottom = Spacing.xs)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                references.forEach { (reference, onClick) ->
                    // The page's color on the tint, like the design: a chip that reads as a way out.
                    Surface(
                        onClick = onClick,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.heightIn(min = KEY_CHIP_HEIGHT).padding(horizontal = Spacing.md)
                        ) {
                            Text(text = reference, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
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

/** A section title in the accent, like the design's "Verses" (#440). */
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .padding(start = Spacing.lg + Spacing.xs, end = Spacing.lg, top = Spacing.md, bottom = Spacing.xs)
    )
}

/** One quiet line in place of a section's results, with Retry (or another [action]) when it may help. */
@Composable
private fun SectionNote(text: String, onRetry: (() -> Unit)? = null, action: Int = R.string.action_retry) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(action)) }
        }
    }
}

/**
 * [MeaningSection]'s [reference] with its version's tag when it's from the bundled KJV because the
 * selected translation lacks it, or from a licensed version, whose tag links to its publisher
 * (Lockman's rule for quoted verses, #383).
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

/** One By meaning result (#440): an open row, the reference in the accent over the verse, and a
 *  thin line under it. */
@Composable
private fun MeaningResultRow(reference: AnnotatedString, text: String, onClick: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.xs, vertical = Spacing.md)
        ) {
            LinkText(text = reference, style = referenceStyle(), color = MaterialTheme.colorScheme.primary)
            Text(
                text = text,
                style = ResultVerseStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = Spacing.xs)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
