package com.application.bibleapp.components

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBlock
import com.application.bibleapp.data.model.StudyBlockKind
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyLink
import com.application.bibleapp.data.model.StudyMarkup
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.ui.theme.ReadingStyle
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.ExternalLinks
import com.application.bibleapp.utils.asString
import com.application.bibleapp.utils.formatFullVerseRefs
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.viewmodel.StudyDownloadState
import com.application.bibleapp.viewmodel.StudyNotesViewModel
import com.application.bibleapp.viewmodel.StudyPage
import com.application.bibleapp.viewmodel.StudyPageContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The notes' credits, as their license asks, wherever they're shown (docs/study-notes.md). */
private const val TYNDALE_CREDIT = "Tyndale Open Study Notes · © 2022 Tyndale House Publishers"
private const val TYNDALE_URL = "https://tyndaleopenresources.com/"
private const val TYNDALE_SITE_NAME = "tyndaleopenresources.com"
private const val AQUIFER_CREDIT = "Aquifer Open Study Notes · © 2026 Mission Mutual"
private const val AQUIFER_URL = "https://github.com/BibleAquifer/AquiferOpenStudyNotes"
private const val AQUIFER_SITE_NAME = "github.com/BibleAquifer"
/** What Aquifer's are adapted from, in the words of its own notice (#613). */
private const val TYNDALE_ORIGINAL = "Tyndale Open Study Notes © 2023 Tyndale House Publishers"
private const val BIBLICA_CREDIT = "Biblica Study Notes · © 2023 Biblica Inc."
private const val BIBLICA_URL = "https://github.com/BibleAquifer/BiblicaStudyNotes"
/** Who put Biblica's notes into the app's languages, as its notice says (#614). */
private const val BIBLICA_TRANSLATOR = "Mission Mutual"
private const val LICENSE_URL = "https://creativecommons.org/licenses/by-sa/4.0/"
private const val LICENSE_NAME = "CC BY-SA 4.0"

/** How many people or themes About this book shows before "Show all", unless more are set in the book itself. */
private const val ARTICLES_SHOWN = 6

/**
 * Study notes for the selected verses (#487), from the selection bar: every study note whose
 * range overlaps them, then the people and themes set there. A link in a note opens the reader
 * at that verse, or another note, article or introduction on top in this same sheet, with a back
 * arrow; Back goes back through them before closing the sheet.
 *
 * Before the notes are on the phone the sheet offers the one-time download in their place.
 *
 * The sheet is always full height: sized to its text, its top edge jumped with every tab and page
 * (#602).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyNotesSheet(
    passage: StudyPage.Passage,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    onOpenVerse: (bookId: Int, chapter: Int, verse: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    // Its own window, over the screen's snackbar: a link that can't open says so in here.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val links = rememberExternalLinks { message ->
        scope.launch { snackbarHostState.showSnackbar(message.resolve(context.resources)) }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stack = remember(passage) { mutableStateListOf<StudyPage>(passage) }
    // Keeps the pages under the top one as they were left: their tab and scroll positions (#602).
    val pageStates = rememberSaveableStateHolder()
    val pop = {
        pageStates.removeState(stackKey(stack))
        stack.removeAt(stack.lastIndex)
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.statusBarsPadding(),
        // Back first steps back through the pages opened from links; see the BackHandler.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        BackHandler {
            if (stack.size > 1) {
                pop()
            } else {
                scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
            }
        }
        Box(modifier = Modifier.fillMaxHeight()) {
            val onBack: (() -> Unit)? = if (stack.size > 1) ({ pop() }) else null
            val onLink: (StudyLink) -> Unit = { link -> followStudyLink(link, stack, onOpenVerse) }
            pageStates.SaveableStateProvider(stackKey(stack)) {
                when (val page = stack.last()) {
                    // The selection itself: Tyndale's notes and the commentaries as tabs (#503).
                    is StudyPage.Passage -> StudyPassageTabs(
                        passage = page,
                        viewModel = viewModel,
                        bookName = bookName,
                        links = links,
                        onLink = onLink,
                        onWholeChapter = { commentary ->
                            stack.add(StudyPage.CommentaryChapter(commentary, page.bookId, page.chapter))
                        },
                        onEnglishNotes = { stack.add(StudyPage.EnglishPassage(page.bookId, page.chapter, page.verses)) }
                    )
                    is StudyPage.CommentaryChapter -> CommentaryChapterView(page, viewModel, bookName, links, onBack, onLink)
                    else -> StudyPageView(page, viewModel, bookName, links, onBack, onLink)
                }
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

/** The top page and its depth, since a page can be in the stack twice; text, to survive a rotation. */
private fun stackKey(stack: List<StudyPage>): String = "${stack.size} ${stack.last()}"

/** A Bible reference opens the reader; anything else goes on top of [stack]. */
internal fun followStudyLink(
    link: StudyLink,
    stack: SnapshotStateList<StudyPage>,
    onOpenVerse: (bookId: Int, chapter: Int, verse: Int?) -> Unit
) {
    when (link) {
        is StudyLink.Verse -> onOpenVerse(link.bookId, link.chapter, link.verse)
        is StudyLink.Note -> stack.add(StudyPage.Note(link.id))
        is StudyLink.Article -> stack.add(StudyPage.Article(link.id))
        is StudyLink.Intro -> stack.add(StudyPage.Intro(link.bookId))
    }
}

/**
 * One page of study notes, scrolling on its own: its title (with a back arrow when [onBack] is
 * set), the notes, and the credit. Also shown inside About this book, for its introduction,
 * people and themes. [scroll] when the caller keeps the scroll position (the tabs, #602).
 * [onEnglishNotes] opens Tyndale's notes on the same passage, offered over Biblica's (#637).
 */
@Composable
internal fun StudyPageView(
    page: StudyPage,
    viewModel: StudyNotesViewModel,
    bookName: (Int) -> String,
    links: ExternalLinks,
    onBack: (() -> Unit)?,
    onLink: (StudyLink) -> Unit,
    scroll: ScrollState? = null,
    onEnglishNotes: (() -> Unit)? = null
) {
    val downloads by viewModel.downloads.collectAsState()
    val language by viewModel.edition.collectAsState()
    val ready = downloads.filterValues { it == StudyDownloadState.Ready }.keys
    // Each page its own state and scroll position: going back to the notes doesn't open
    // mid-article, or show the article until the notes are read again.
    key(page) {
        // Text already loaded is there from the first frame, so the scroll position can be too (#602).
        val content by produceState(viewModel.loadedContent(page) ?: StudyPageContent.Loading, page, language, ready) {
            value = viewModel.content(page)
        }
        Column(
            modifier = Modifier
                .verticalScroll(scroll ?: rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.sm)
                .padding(bottom = if (isCompactHeight()) Spacing.sm else Spacing.xl)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            StudyPageHeader(studyPageTitle(page, content, bookName), onBack)
            when (val shown = content) {
                StudyPageContent.Loading -> StudyLoading()
                is StudyPageContent.NotDownloaded -> {
                    val wanted = shown.edition
                    // The app's language is here, but has nothing on this: only English does (#613).
                    // Tyndale's page was asked for, and its title says it's in English (#637).
                    val englishInstead = wanted != language && page !is StudyPage.EnglishPassage
                    if (englishInstead) StudyNotice(stringResource(R.string.study_notes_not_in_language_download))
                    StudyDownloadPrompt(
                        wanted,
                        downloads[wanted] ?: StudyDownloadState.NotDownloaded(),
                        onDownload = { viewModel.startDownload(wanted) },
                        describe = !englishInstead
                    )
                }
                StudyPageContent.Missing -> Text(
                    text = stringResource(R.string.study_notes_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is StudyPageContent.Passage -> {
                    if (page !is StudyPage.EnglishPassage) StudyLanguageLine(shown.edition, viewModel)
                    if (shown.biblica) {
                        StudyNotice(stringResource(R.string.study_notes_biblica))
                        // Up here, not after the notes: Biblica's can be long, and this is what the line above is missing.
                        onEnglishNotes?.let {
                            OutlinedButton(onClick = it) { Text(stringResource(R.string.study_notes_read_tyndale_english)) }
                        }
                    }
                    val nearest = shown.notes.nearest
                    when {
                        shown.notes.notes.isNotEmpty() -> shown.notes.notes.forEach { note ->
                            StudyBody(note.body, onLink, Modifier.padding(bottom = Spacing.sm))
                        }
                        nearest != null -> {
                            StudyNotice(stringResource(R.string.study_notes_none_nearest))
                            StudyBody(nearest.body, onLink)
                        }
                        else -> StudyNotice(stringResource(R.string.study_notes_none_in_chapter))
                    }
                    if (shown.articles.isNotEmpty()) {
                        StudySubheading(stringResource(R.string.study_notes_people_and_themes), Modifier.padding(top = Spacing.sm))
                        StudyArticleChips(
                            articles = shown.articles.map { StudyArticleSummary(it.id, it.kind, it.title, anchored = true) },
                            onOpen = { onLink(StudyLink.Article(it)) }
                        )
                    }
                    StudyNotesCredit(links, shown.credits, biblica = shown.biblica)
                }
                is StudyPageContent.Note -> StudyPageBody(shown.note.body, shown.edition, viewModel, onLink, links, StudyEdition.isBiblica(shown.note.id))
                is StudyPageContent.Article -> StudyPageBody(shown.article.body, shown.edition, viewModel, onLink, links)
                is StudyPageContent.Intro -> StudyPageBody(shown.intro.body, shown.edition, viewModel, onLink, links)
            }
        }
    }
}

/**
 * A page's progress bar, only once it has taken a moment: what's on the phone loads sooner, and a
 * bar that flashes by is a jump of its own (#602). [atOnce] after Retry, to answer the tap.
 */
@Composable
internal fun StudyLoading(atOnce: Boolean = false) {
    var visible by remember { mutableStateOf(atOnce) }
    LaunchedEffect(Unit) {
        delay(LOADING_DELAY_MS)
        visible = true
    }
    if (visible) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
}

/** How long a load may take before it shows progress (#602). */
internal const val LOADING_DELAY_MS = 150L

@Composable
private fun StudyPageBody(
    body: String,
    edition: StudyEdition,
    viewModel: StudyNotesViewModel,
    onLink: (StudyLink) -> Unit,
    links: ExternalLinks,
    biblica: Boolean = false
) {
    StudyLanguageLine(edition, viewModel)
    StudyBody(body, onLink)
    StudyNotesCredit(links, if (biblica) emptySet() else setOf(edition), biblica = biblica)
}

@Composable
private fun studyPageTitle(page: StudyPage, content: StudyPageContent, bookName: (Int) -> String): String = when (page) {
    is StudyPage.Passage -> stringResource(
        R.string.study_notes_title,
        formatFullVerseRefs(page.verses.map { VerseLocationDto(page.bookId, page.chapter, it) }, bookName)
    )
    is StudyPage.EnglishPassage -> stringResource(
        R.string.study_notes_tyndale_english_title,
        formatFullVerseRefs(page.verses.map { VerseLocationDto(page.bookId, page.chapter, it) }, bookName)
    )
    is StudyPage.Note -> (content as? StudyPageContent.Note)?.note?.let {
        stringResource(R.string.study_notes_title, "${bookName(it.bookId)} ${it.range.label()}")
    }.orEmpty()
    is StudyPage.Article -> (content as? StudyPageContent.Article)?.article?.title.orEmpty()
    is StudyPage.Intro -> stringResource(R.string.study_notes_intro_title, bookName(page.bookId))
    // Has its own page (CommentaryChapterView); never shown here.
    is StudyPage.CommentaryChapter -> ""
}

@Composable
internal fun StudyPageHeader(title: String, onBack: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = Spacing.xs)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = Spacing.xs)
                .semantics { heading() }
        )
    }
}

/** In any app language but English, a line saying the notes (or a commentary, #503) are English only (#487). */
@Composable
internal fun StudyEnglishOnlyLine(text: Int = R.string.study_notes_english_only) {
    if (LocalConfiguration.current.locales[0].language == "en") return
    StudyNotice(stringResource(text))
}

/**
 * Why the notes shown are in English when the app isn't (#613): its language has none anywhere, or
 * none on this, or has them but they aren't on the phone yet, with their download. Nothing when
 * [shown] is the app language's own.
 */
@Composable
internal fun StudyLanguageLine(shown: StudyEdition, viewModel: StudyNotesViewModel) {
    val language by viewModel.edition.collectAsState()
    if (language == StudyEdition.ENGLISH) return StudyEnglishOnlyLine()
    if (shown == language) return
    val downloads by viewModel.downloads.collectAsState()
    val download = downloads[language] ?: StudyDownloadState.NotDownloaded()
    if (download == StudyDownloadState.Ready) {
        StudyNotice(stringResource(R.string.study_notes_not_in_language))
    } else {
        StudyNotice(stringResource(R.string.study_notes_language_offer))
        StudyDownloadPrompt(language, download, onDownload = { viewModel.startDownload(language) }, describe = false)
    }
}

@Composable
internal fun StudyNotice(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun StudySubheading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() }
    )
}

/**
 * A note, introduction or article in the reading serif, its links in the accent color.
 * [headingStyle] and [headingColor] are for About this book, where the text sits under a section
 * title that is itself in the bold serif (#594).
 */
@Composable
internal fun StudyBody(
    markup: String,
    onLink: (StudyLink) -> Unit,
    modifier: Modifier = Modifier,
    headingStyle: TextStyle = ReadingStyle.StudyHeading,
    headingColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val blocks = remember(markup) { StudyMarkup.parse(markup) }
    // Underlined as well as colored: in Ink and Graphite the accent is as dark as the text, and
    // color alone doesn't mark a link for everyone anyway.
    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        blocks.forEach { block ->
            val text = block.annotated(linkStyles, onLink)
            when (block.kind) {
                StudyBlockKind.HEADING -> LinkText(
                    text = text,
                    style = headingStyle,
                    color = headingColor,
                    modifier = Modifier
                        .padding(top = Spacing.xs)
                        .semantics { heading() }
                )
                StudyBlockKind.LIST_ITEM -> Row(modifier = Modifier.padding(start = Spacing.md)) {
                    Text("•", style = ReadingStyle.StudyBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinkText(
                        text = text,
                        style = ReadingStyle.StudyBody,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = Spacing.sm)
                    )
                }
                StudyBlockKind.PARAGRAPH -> LinkText(
                    text = text,
                    style = ReadingStyle.StudyBody,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun StudyBlock.annotated(linkStyles: TextLinkStyles, onLink: (StudyLink) -> Unit): AnnotatedString =
    buildAnnotatedString {
        spans.forEach { span ->
            val style = SpanStyle(
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null
            )
            val link = span.link
            if (link != null) {
                withLink(LinkAnnotation.Clickable("study", linkStyles) { onLink(link) }) {
                    withStyle(style) { append(span.text) }
                }
            } else {
                withStyle(style) { append(span.text) }
            }
        }
    }

/** People and themes as chips; past [ARTICLES_SHOWN] (and those set in the book) behind "Show all". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudyArticleChips(articles: List<StudyArticleSummary>, onOpen: (Long) -> Unit, limited: Boolean = false) {
    var showAll by remember(articles) { mutableStateOf(false) }
    val limit = maxOf(ARTICLES_SHOWN, articles.count { it.anchored })
    val shown = if (!limited || showAll || articles.size <= limit + 1) articles else articles.take(limit)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier.fillMaxWidth()
    ) {
        shown.forEach { article ->
            AssistChip(
                onClick = { onOpen(article.id) },
                label = { Text(article.title) },
                leadingIcon = {
                    Icon(
                        imageVector = if (article.kind == StudyArticleKind.PROFILE) Icons.Outlined.Person else Icons.Outlined.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
    if (shown.size < articles.size) {
        TextButton(onClick = { showAll = true }) {
            Text(stringResource(R.string.about_book_show_all, articles.size))
        }
    }
}

/**
 * The notes aren't on the phone: what they are, their size, and Download; then its progress, or
 * why it didn't work (offline, a timeout) with Retry. [describe] off for About this book, which
 * says it in its own words.
 */
@Composable
internal fun StudyDownloadPrompt(
    edition: StudyEdition,
    state: StudyDownloadState,
    onDownload: () -> Unit,
    describe: Boolean = true
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
        if (describe) {
            Text(
                text = stringResource(
                    if (edition == StudyEdition.ENGLISH) R.string.study_notes_download_body else R.string.study_notes_download_body_aquifer
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (edition.hasBiblica) StudyNotice(stringResource(R.string.study_notes_gaps_biblica))
        if (edition.psalmsInEnglish) StudyNotice(stringResource(R.string.study_notes_psalms_english))
        when (state) {
            is StudyDownloadState.Downloading -> {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    text = stringResource(R.string.study_notes_downloading, (state.progress * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is StudyDownloadState.NotDownloaded -> {
                state.error?.let { error ->
                    Text(text = error.asString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                val size = remember(edition) { Formatter.formatShortFileSize(context, edition.downloadBytes) }
                Button(onClick = onDownload) {
                    Text(
                        if (state.error != null) stringResource(R.string.action_retry)
                        else stringResource(R.string.study_notes_download_size, size)
                    )
                }
            }
            StudyDownloadState.Ready -> Unit
        }
    }
}

/**
 * Who the notes on a page are by, a line per edition in [editions]:
 * "Tyndale Open Study Notes · © 2022 Tyndale House Publishers · CC BY-SA 4.0 · tyndaleopenresources.com", or
 * "Aquifer Open Study Notes · © 2026 Mission Mutual · CC BY-SA 4.0 · github.com/BibleAquifer · Adapted from Tyndale…"
 * and what the app changed (#613). [biblica] adds Biblica's, first, when the notes are theirs (#614).
 * [divider] off for About this book's introduction, where it sits
 * between sections, not at the end of a page (#595).
 */
@Composable
internal fun StudyNotesCredit(links: ExternalLinks, editions: Set<StudyEdition>, divider: Boolean = true, biblica: Boolean = false) {
    Column(
        modifier = if (divider) Modifier.padding(top = Spacing.sm) else Modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        if (divider) CreditDivider()
        if (biblica) {
            val translated = stringResource(R.string.study_notes_credit_translated, BIBLICA_TRANSLATOR)
            val changes = stringResource(R.string.study_notes_credit_changes)
            StudyCreditLine(BIBLICA_CREDIT, BIBLICA_URL, AQUIFER_SITE_NAME, "$translated $changes", links)
        }
        editions.sorted().asReversed().forEach { edition ->
            if (edition == StudyEdition.ENGLISH) {
                StudyCreditLine(TYNDALE_CREDIT, TYNDALE_URL, TYNDALE_SITE_NAME, adaptation = null, links)
            } else {
                val changes = stringResource(
                    if (edition == StudyEdition.CHINESE) R.string.study_notes_credit_changes_chinese else R.string.study_notes_credit_changes
                )
                val adapted = stringResource(R.string.study_notes_credit_adapted, TYNDALE_ORIGINAL)
                StudyCreditLine(AQUIFER_CREDIT, AQUIFER_URL, AQUIFER_SITE_NAME, "$adapted $changes", links)
            }
        }
    }
}

@Composable
private fun StudyCreditLine(credit: String, url: String, siteName: String, adaptation: String?, links: ExternalLinks) {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    LinkText(
        text = buildAnnotatedString {
            append("$credit · ")
            withLink(LinkAnnotation.Clickable("license", linkStyles) { links.openPage(LICENSE_URL) }) {
                append(LICENSE_NAME)
            }
            append(" · ")
            withLink(LinkAnnotation.Clickable("source", linkStyles) { links.openPage(url) }) {
                append(siteName)
            }
            if (adaptation != null) append(" · $adaptation")
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** The thin line over a credit at the end of a page. */
@Composable
internal fun CreditDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.5.dp,
        modifier = Modifier.padding(bottom = Spacing.sm)
    )
}
