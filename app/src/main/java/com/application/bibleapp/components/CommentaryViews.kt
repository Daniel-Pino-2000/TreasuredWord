package com.application.bibleapp.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.application.bibleapp.R
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.CommentaryMatching
import com.application.bibleapp.data.model.CommentaryText
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyLink
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.ExternalLinks
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.utils.asString
import com.application.bibleapp.utils.formatFullVerseRefs
import com.application.bibleapp.viewmodel.CommentaryContent
import com.application.bibleapp.viewmodel.StudyNotesViewModel
import com.application.bibleapp.viewmodel.StudyPage
import kotlinx.coroutines.launch

/*
 * Classic commentaries in the study sheet (#503): Matthew Henry and Jamieson-Fausset-Brown, public
 * domain, from bible.helloao.org (docs/study-notes.md). English only, like Tyndale's notes, but for
 * Rieger's, offered when the app is in German (#615).
 */

private const val SOURCE_SITE_NAME = "bible.helloao.org"
private const val SOURCE_URL = "https://bible.helloao.org"

/**
 * The selection's study sheet: "Study notes (Tyndale)", or (Aquifer), first, then each commentary, as tabs over
 * pages that slide, by tab or by swipe (#602). Without motion when the phone's "Remove animations"
 * is on: Compose follows that setting itself. The open tab is kept in [viewModel] for the next
 * selection.
 */
@Composable
internal fun StudyPassageTabs(
    passage: StudyPage.Passage,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    links: ExternalLinks,
    onLink: (StudyLink) -> Unit,
    onWholeChapter: (Commentary) -> Unit,
    onEnglishNotes: () -> Unit
) {
    val offered by viewModel.offeredCommentaries.collectAsState()
    // Other tabs in another app language, so another pager.
    key(offered) {
        // Whose notes each tab shows: the study notes (null) first.
        StudySourcePager(listOf<Commentary?>(null) + offered, passage, viewModel, bookName, links, onLink, onWholeChapter, onEnglishNotes)
    }
}

@Composable
private fun StudySourcePager(
    sources: List<Commentary?>,
    passage: StudyPage.Passage,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    links: ExternalLinks,
    onLink: (StudyLink) -> Unit,
    onWholeChapter: (Commentary) -> Unit,
    onEnglishNotes: () -> Unit
) {
    val edition by viewModel.edition.collectAsState()
    val pager = rememberPagerState(
        initialPage = remember { sources.indexOf(viewModel.commentary.value).coerceAtLeast(0) }
    ) { sources.size }
    // Held here, not in the pages: the pager forgets a page off screen when another page of the
    // sheet opens over the tabs, or the phone turns.
    val scrolls = sources.map { source -> key(source) { rememberScrollState() } }
    val scope = rememberCoroutineScope()
    // A swipe chooses the source as a tab does, once the page has come to rest.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { viewModel.selectCommentary(sources[it]) }
    }
    Column {
        // The page being moved to, so the tab answers the tap at once.
        StudySourceTabs(sources, sources[pager.targetPage], edition) { source ->
            scope.launch { pager.animateScrollToPage(sources.indexOf(source)) }
        }
        // Opening the sheet fetches only the open tab; sliding to another also readies the one after it.
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Top
        ) { index ->
            // Tab and Shift+Tab stay in the open commentary (#686).
            PagerPage(pager, index) {
                when (val commentary = sources[index]) {
                    null -> StudyPageView(
                        passage, viewModel, bookName, links, onBack = null, onLink = onLink, scroll = scrolls[index],
                        onEnglishNotes = onEnglishNotes
                    )
                    else -> CommentaryPassageView(
                        commentary, passage, viewModel, bookName, links, scrolls[index], onLink,
                        onWholeChapter = { onWholeChapter(commentary) },
                        onStudyNotes = { scope.launch { pager.animateScrollToPage(sources.indexOf(null)) } }
                    )
                }
            }
        }
    }
}

/** Scrollable, since "Study notes (Tyndale)" is long in some languages; like Memorize's game tabs (#416). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudySourceTabs(sources: List<Commentary?>, selected: Commentary?, edition: StudyEdition, onSelect: (Commentary?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    SecondaryScrollableTabRow(
        selectedTabIndex = sources.indexOf(selected),
        containerColor = BottomSheetDefaults.ContainerColor,
        contentColor = colors.primary,
        edgePadding = Spacing.lg,
        divider = { HorizontalDivider(color = colors.outlineVariant) }
    ) {
        sources.forEach { source ->
            Tab(
                selected = source == selected,
                onClick = { onSelect(source) },
                selectedContentColor = colors.primary,
                unselectedContentColor = colors.onSurfaceVariant,
                text = {
                    Text(
                        text = source?.shortName ?: stringResource(R.string.study_notes_tab, edition.sourceName),
                        maxLines = 1
                    )
                }
            )
        }
    }
}

/** A commentary on the selected verses, then "Read the whole chapter's notes" when there's more. */
@Composable
private fun CommentaryPassageView(
    commentary: Commentary,
    passage: StudyPage.Passage,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    links: ExternalLinks,
    scroll: ScrollState,
    onLink: (StudyLink) -> Unit,
    onWholeChapter: () -> Unit,
    onStudyNotes: () -> Unit
) {
    val reference = formatFullVerseRefs(passage.verses.map { VerseLocationDto(passage.bookId, passage.chapter, it) }, bookName)
    CommentaryPage(
        commentary = commentary,
        bookId = passage.bookId,
        chapter = passage.chapter,
        title = "${commentary.shortName} · $reference",
        viewModel = viewModel,
        links = links,
        onBack = null,
        scroll = scroll,
        onStudyNotes = onStudyNotes
    ) { chapter ->
        val shown = remember(chapter, passage.verses) { CommentaryMatching.passage(chapter, passage.verses) }
        if (shown.isEmpty) {
            StudyNotice(stringResource(R.string.commentary_none_in_chapter))
        } else {
            shown.introduction?.let { CommentaryNote(introductionLabel(chapter), it, commentary, onLink) }
            shown.sections.forEach { CommentaryNote(sectionLabel(it.startVerse, it.endVerse), it.text, commentary, onLink) }
        }
        if (!CommentaryMatching.showsWholeChapter(shown, chapter)) {
            OutlinedButton(onClick = onWholeChapter, modifier = Modifier.padding(top = Spacing.xs)) {
                Text(stringResource(R.string.commentary_whole_chapter))
            }
        }
    }
}

/** All of a commentary's notes on a chapter, on top of the selection's page, with a back arrow. */
@Composable
internal fun CommentaryChapterView(
    page: StudyPage.CommentaryChapter,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    links: ExternalLinks,
    onBack: (() -> Unit)?,
    onLink: (StudyLink) -> Unit
) {
    CommentaryPage(
        commentary = page.commentary,
        bookId = page.bookId,
        chapter = page.chapter,
        title = "${page.commentary.shortName} · ${bookName(page.bookId)} ${page.chapter}",
        viewModel = viewModel,
        links = links,
        onBack = onBack
    ) { chapter ->
        if (chapter.introduction == null && chapter.sections.isEmpty()) {
            StudyNotice(stringResource(R.string.commentary_none_in_chapter))
        }
        chapter.introduction?.let { CommentaryNote(introductionLabel(chapter), it, page.commentary, onLink) }
        chapter.sections.forEach { CommentaryNote(sectionLabel(it.startVerse, it.endVerse), it.text, page.commentary, onLink) }
    }
}

/**
 * A commentary page, scrolling on its own: its title, then the chapter once it's on the phone, or
 * the fetch's progress, or why it couldn't load with Retry; and the credit. [scroll] when the
 * caller keeps the scroll position (the tabs). [onStudyNotes] opens the English study notes, offered
 * where a commentary in the app's language has nothing (#615).
 */
@Composable
private fun CommentaryPage(
    commentary: Commentary,
    bookId: Int,
    chapter: Int,
    title: String,
    viewModel: StudyNotesViewModel,
    links: ExternalLinks,
    onBack: (() -> Unit)?,
    scroll: ScrollState? = null,
    onStudyNotes: (() -> Unit)? = null,
    body: @Composable (CommentaryChapter) -> Unit
) {
    // Each commentary and chapter its own scroll position and state.
    key(commentary, bookId, chapter) {
        var attempt by remember { mutableIntStateOf(0) }
        // As StudyPageView: text already loaded is there from the first frame (#602).
        val loaded = remember { viewModel.loadedChapter(commentary, bookId, chapter) }
        val content by produceState(loaded ?: CommentaryContent.Loading, attempt) {
            if (attempt > 0) value = CommentaryContent.Loading
            value = viewModel.commentaryChapter(commentary, bookId, chapter)
        }
        Column(
            modifier = Modifier
                .verticalScroll(scroll ?: rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.sm)
                .padding(bottom = if (isCompactHeight()) Spacing.sm else Spacing.xl)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            StudyPageHeader(title, onBack)
            when (val shown = content) {
                CommentaryContent.Loading -> StudyLoading(atOnce = attempt > 0)
                is CommentaryContent.Failed -> CommentaryFailed(shown.error, onRetry = { attempt++ })
                CommentaryContent.Missing -> {
                    StudyNotice(stringResource(R.string.commentary_none_in_chapter))
                    if (commentary == Commentary.RIEGER) {
                        StudyNotice(stringResource(R.string.commentary_rieger_books))
                        onStudyNotes?.let {
                            OutlinedButton(onClick = it) { Text(stringResource(R.string.commentary_english_study_notes)) }
                        }
                    }
                    CommentaryCredit(commentary, links)
                }
                is CommentaryContent.Loaded -> {
                    if (commentary.isEnglish) StudyEnglishOnlyLine(R.string.commentary_english_only)
                    body(shown.chapter)
                    CommentaryCredit(commentary, links)
                }
            }
        }
    }
}

/** Why a commentary couldn't load (offline, a timeout), with Retry. */
@Composable
internal fun CommentaryFailed(error: UiText, onRetry: () -> Unit) {
    Text(
        text = stringResource(R.string.commentary_load_failed, error.asString()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error
    )
    Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
}

/** One note: the verses it's on, then its text in the reading serif, references linked. */
@Composable
private fun CommentaryNote(label: String, text: String, commentary: Commentary, onLink: (StudyLink) -> Unit) {
    val markup = remember(text, commentary) { CommentaryText.toMarkup(text, commentary.lemmaDashes, german = commentary == Commentary.RIEGER) }
    StudySubheading(label, Modifier.padding(top = Spacing.sm))
    StudyBody(markup, onLink)
}

@Composable
private fun introductionLabel(chapter: CommentaryChapter): String =
    chapter.introductionEnd?.let { sectionLabel(1, it) } ?: stringResource(R.string.commentary_introduction)

@Composable
private fun sectionLabel(start: Int, end: Int?): String = when {
    end == null -> stringResource(R.string.commentary_from_verse, start)
    end <= start -> stringResource(R.string.commentary_verse, start)
    else -> stringResource(R.string.commentary_verses, start, end)
}

/** "Matthew Henry Bible Commentary · Public domain · via bible.helloao.org", the last two linked. [divider] as in [StudyNotesCredit]. */
@Composable
internal fun CommentaryCredit(commentary: Commentary, links: ExternalLinks, divider: Boolean = true) {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    val publicDomain = stringResource(R.string.commentary_public_domain)
    val via = stringResource(R.string.commentary_via, SOURCE_SITE_NAME)
    Column(modifier = if (divider) Modifier.padding(top = Spacing.sm) else Modifier) {
        if (divider) CreditDivider()
        LinkText(
            text = buildAnnotatedString {
                append("${commentary.fullName} · ")
                withLink(LinkAnnotation.Clickable("license", linkStyles) { links.openPage(commentary.licenseUrl) }) {
                    append(publicDomain)
                }
                append(" · ")
                val at = via.indexOf(SOURCE_SITE_NAME)
                if (at < 0) {
                    append(via)
                } else {
                    append(via.substring(0, at))
                    withLink(LinkAnnotation.Clickable("source", linkStyles) { links.openPage(SOURCE_URL) }) {
                        append(SOURCE_SITE_NAME)
                    }
                    append(via.substring(at + SOURCE_SITE_NAME.length))
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
