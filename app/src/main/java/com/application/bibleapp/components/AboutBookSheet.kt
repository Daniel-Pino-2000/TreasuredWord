package com.application.bibleapp.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.BookResources
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryText
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyLink
import com.application.bibleapp.ui.theme.ReadingStyle
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.ExternalLinks
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.viewmodel.BookStudy
import com.application.bibleapp.viewmodel.CommentaryIntro
import com.application.bibleapp.viewmodel.StudyDownloadState
import com.application.bibleapp.viewmodel.StudyNotesViewModel
import com.application.bibleapp.viewmodel.StudyPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LeadingWidth = 48.dp
private val LeadingHeight = 30.dp
private val LogoHeight = 20.dp

/** Room above a section, on top of the column's own spacing: more than anything inside one has (#594). */
private val SectionGap = Spacing.lg
private val SubsectionIndent = Spacing.md
private val SubsectionRuleWidth = Spacing.md

/**
 * "About <book>", from the reader's info icon: an introduction to the book, Tyndale's or a classic
 * commentary's (#595), Tyndale's people and themes (#487), GotQuestions.org's summary of the book (#48), BibleProject's videos about the
 * chapter being read (#407) and their overview videos (#55). Each section shows its source's logo
 * or name (#405). GotQuestions and BibleProject are someone else's content and open outside the
 * app; the sheet stays open behind the browser or YouTube, so Back lands here, ready for part 2.
 * Tyndale's open-licensed notes are downloaded once and open in this sheet, with a back arrow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutBookSheet(
    bookId: Int,
    chapter: Int,
    bookName: (Int) -> String,
    spanish: Boolean,
    study: StudyNotesViewModel,
    onOpenVerse: (bookId: Int, chapter: Int, verse: Int?) -> Unit,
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

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // An introduction or article opened from the Study section, with what it links to on top.
    val stack = remember(bookId) { mutableStateListOf<StudyPage>() }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.large,
        // Only matters once the sheet is as tall as the window (landscape): stop below the
        // status bar instead of running the drag handle up under it.
        modifier = Modifier.statusBarsPadding(),
        // Back first steps back out of the study pages; see the BackHandler.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        BackHandler {
            if (stack.isNotEmpty()) {
                stack.removeAt(stack.lastIndex)
            } else {
                scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
            }
        }
        Box {
            val onLink: (StudyLink) -> Unit = { link -> followStudyLink(link, stack, onOpenVerse) }
            if (stack.isEmpty()) {
                val hub = rememberBookStudy(bookId, study)
                // Rieger's has no book introductions (#615): with it chosen for the study sheet, this shows the study notes'.
                val chosen by study.commentary.collectAsState()
                val commentary = chosen?.takeIf { it.hasIntroductions }
                val offered by study.offeredCommentaries.collectAsState()
                val edition by study.edition.collectAsState()
                AboutBookContent(
                    bookId, chapter, bookName, spanish, links,
                    studySource = { StudySourceMenu(commentary, offered.filter { it.hasIntroductions }, edition, study::selectCommentary) },
                    studyIntro = { StudyIntro(bookId, commentary, hub, study, links, onLink) },
                    studyMore = { StudyPeopleAndThemes(hub, links, onOpenPage = { stack.add(it) }) }
                )
            } else {
                StudyPageView(
                    page = stack.last(),
                    viewModel = study,
                    bookName = bookName,
                    links = links,
                    onBack = { stack.removeAt(stack.lastIndex) },
                    onLink = onLink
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

@Composable
private fun AboutBookContent(
    bookId: Int,
    chapter: Int,
    bookName: (Int) -> String,
    spanish: Boolean,
    links: ExternalLinks,
    studySource: @Composable () -> Unit,
    studyIntro: @Composable () -> Unit,
    studyMore: @Composable () -> Unit
) {
    val summaryUrl = BookResources.summaryUrl(bookId)
    val videos = BookResources.overviewVideos(bookId, spanish)

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl, vertical = Spacing.sm)
            .padding(bottom = if (isCompactHeight()) Spacing.sm else Spacing.xl)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(
            text = stringResource(R.string.about_book_title, bookName(bookId)),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(bottom = Spacing.xs)
                .semantics { heading() }
        )
        // Each section is headed by what you do there and whose it is (#405), so its rows only
        // say which item they are.
        val sheetColor = MaterialTheme.colorScheme.surfaceContainerLow
        // Summary first, links next (#584): the introduction opens as a short summary, so
        // GotQuestions and BibleProject sit right under it, on screen without scrolling. Its
        // people and themes follow them.
        SectionHeader(stringResource(R.string.about_book_study)) { studySource() }
        studyIntro()
        summaryUrl?.let { url ->
            SectionHeader(stringResource(R.string.about_book_read), Modifier.padding(top = SectionGap)) {
                GotQuestionsLogo(background = sheetColor, height = LogoHeight)
            }
            ResourceRow(
                title = stringResource(R.string.about_book_summary_of, bookName(bookId)),
                onClick = { links.openPage(url) }
            ) {
                // Same width as the video placeholders, so every row's text lines up.
                Box(modifier = Modifier.size(LeadingWidth, LeadingHeight), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        if (videos.isNotEmpty()) {
            SectionHeader(stringResource(R.string.about_book_watch), Modifier.padding(top = SectionGap)) {
                if (spanish) {
                    // Proyecto Biblia's own logo isn't offered for download: name it instead.
                    Text(
                        text = stringResource(R.string.source_bibleproject),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    BibleProjectLogo(background = sheetColor, height = LogoHeight)
                }
            }
            PassageVideos(bookId, chapter, bookName, spanish, links)
            videos.forEachIndexed { index, videoId ->
                val covered = BookResources.booksCovered(videoId, bookId, spanish)
                val title = when {
                    covered.first != covered.last -> stringResource(
                        R.string.about_book_video_covers, bookName(covered.first), bookName(covered.last)
                    )
                    videos.size > 1 -> stringResource(R.string.about_book_video_part, index + 1, videos.size)
                    else -> stringResource(R.string.about_book_video)
                }
                ResourceRow(
                    title = title,
                    onClick = { links.openYouTubeVideo(videoId) }
                ) {
                    VideoPlaceholder()
                }
            }
            // BibleProject's terms: a clear notice naming them as author and owner, linking to their site.
            Text(
                text = stringResource(R.string.about_book_video_credit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { links.openPage(BookResources.bibleProjectHome(spanish)) }
                    .padding(vertical = Spacing.sm)
            )
        }
        studyMore()
    }
}

@Composable
private fun StudySourceName(editions: Set<StudyEdition>) {
    Text(text = editions.joinToString(" · ") { it.sourceName }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** This book's introduction and articles, once the notes are on the phone; null until then. */
@Composable
private fun rememberBookStudy(bookId: Int, study: StudyNotesViewModel): State<BookStudy?> {
    val downloads by study.downloads.collectAsState()
    val edition by study.edition.collectAsState()
    val ready = downloads.filterValues { it == StudyDownloadState.Ready }.keys
    return produceState<BookStudy?>(null, bookId, edition, ready) {
        value = study.bookStudy(bookId)
    }
}

/**
 * Whose introduction the Study section shows (#595): the current source as an outlined button that
 * drops down the list, so more commentaries (#585) don't take more room. The choice is remembered
 * and shared with the study sheet's tabs.
 */
@Composable
internal fun StudySourceMenu(selected: Commentary?, commentaries: List<Commentary>, edition: StudyEdition, onSelect: (Commentary?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.sm)
        ) {
            // A long name at the largest font wraps instead of pushing the arrow out.
            Text(text = selected.sourceName(edition), modifier = Modifier.weight(1f, fill = false))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.about_book_change_source),
                modifier = Modifier
                    .padding(start = Spacing.xs)
                    .size(18.dp)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf<Commentary?>(null) + commentaries).forEach { source ->
                val current = source == selected
                DropdownMenuItem(
                    text = { Text(source.sourceName(edition)) },
                    // The check is for the eye; TalkBack hears "selected".
                    trailingIcon = if (current) ({ Icon(Icons.Filled.Check, contentDescription = null) }) else null,
                    onClick = {
                        open = false
                        onSelect(source)
                    },
                    modifier = Modifier.semantics { this.selected = current }
                )
            }
        }
    }
}

/** A proper name, so never translated. */
private fun Commentary?.sourceName(edition: StudyEdition): String = this?.shortName ?: edition.sourceName

/** What [StudyIntro] shows: the study notes' introduction when [commentary] is null. [content] is null before a commentary's is known. */
private data class ShownIntro(val commentary: Commentary?, val content: CommentaryIntro? = null)

/**
 * The top of About this book's Study section: [commentary]'s introduction to the book (#595), or
 * the study notes' when null, with its credit.
 *
 * A new source fades through in place while the height moves with it, and the last one stays until
 * the new one is loaded, so the sections below never snap up and down (#602).
 */
@Composable
private fun StudyIntro(
    bookId: Int,
    commentary: Commentary?,
    hub: State<BookStudy?>,
    study: StudyNotesViewModel,
    links: ExternalLinks,
    onLink: (StudyLink) -> Unit
) {
    key(bookId) {
        var attempt by remember(commentary) { mutableIntStateOf(0) }
        val shown by produceState(
            ShownIntro(commentary, commentary?.let { study.loadedIntro(it, bookId) }), commentary, attempt
        ) {
            if (commentary == null) {
                value = ShownIntro(null)
                return@produceState
            }
            // Progress only for a slow load, or at once to answer a tap on Retry.
            val progress = launch {
                if (attempt == 0) delay(LOADING_DELAY_MS)
                value = ShownIntro(commentary, CommentaryIntro.Loading)
            }
            val loaded = study.commentaryIntro(commentary, bookId)
            progress.cancel()
            value = ShownIntro(commentary, loaded)
        }
        // Material's fade through, whose size transform moves the height. It only runs while the
        // source changes, so "Read the full introduction" still opens at once.
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS)) togetherWith fadeOut(tween(FADE_OUT_MS))
            },
            label = "study introduction"
        ) { intro ->
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (intro.commentary == null) {
                    StudyNotesIntro(bookId, hub, study, links, onLink)
                } else {
                    CommentaryIntroduction(bookId, intro.commentary, intro.content, links, onLink, onRetry = { attempt++ })
                }
            }
        }
    }
}

/** Material's fade through: out, then in. */
private const val FADE_OUT_MS = 90
private const val FADE_IN_MS = 210

/**
 * The study notes' introduction (#487): its summary (purpose, author, date, setting), then the whole
 * introduction. Before the notes are downloaded, it offers that.
 */
@Composable
private fun StudyNotesIntro(
    bookId: Int,
    hub: State<BookStudy?>,
    study: StudyNotesViewModel,
    links: ExternalLinks,
    onLink: (StudyLink) -> Unit
) {
    val downloads by study.downloads.collectAsState()
    val edition by study.edition.collectAsState()
    val onPhone = listOf(edition, StudyEdition.ENGLISH).any { downloads[it] == StudyDownloadState.Ready }
    if (!onPhone) {
        Text(
            text = stringResource(
                if (edition == StudyEdition.ENGLISH) R.string.about_book_study_download else R.string.about_book_study_download_aquifer
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        StudyDownloadPrompt(
            edition,
            downloads[edition] ?: StudyDownloadState.NotDownloaded(),
            onDownload = { study.startDownload(edition) },
            describe = false
        )
        return
    }
    val shown = hub.value ?: return
    StudyLanguageLine(shown.introEdition, study)
    val intro = shown.intro ?: return
    CollapsibleIntro(bookId, intro.summary, onLink, credit = { StudyNotesCredit(links, setOf(shown.introEdition), divider = false) }) {
        IntroBody(intro.summary, onLink)
        IntroBody(intro.body, onLink, Modifier.padding(top = Spacing.sm))
    }
}

/** A classic commentary's introduction (#595), fetched the first time and kept on the phone. [content] null draws nothing yet. */
@Composable
private fun CommentaryIntroduction(
    bookId: Int,
    commentary: Commentary,
    content: CommentaryIntro?,
    links: ExternalLinks,
    onLink: (StudyLink) -> Unit,
    onRetry: () -> Unit
) {
    when (val shown = content) {
        // As tall as the lines that follow, so little moves when they come.
        null, CommentaryIntro.Loading -> Box(modifier = Modifier.fillMaxWidth().height(collapsedIntroHeight())) {
            if (shown != null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        is CommentaryIntro.Failed -> CommentaryFailed(shown.error, onRetry)
        CommentaryIntro.Missing -> StudyNotice(stringResource(R.string.about_book_commentary_no_intro))
        is CommentaryIntro.Loaded -> {
            StudyEnglishOnlyLine(R.string.commentary_english_only)
            val start = remember(shown) {
                CommentaryText.introductionMarkup(CommentaryText.introductionStart(shown.text), commentary.lemmaDashes)
            }
            CollapsibleIntro(bookId, start, onLink, credit = { CommentaryCredit(commentary, links, divider = false) }) {
                IntroBody(remember(shown) { CommentaryText.introductionMarkup(shown.text, commentary.lemmaDashes) }, onLink)
            }
        }
    }
}

/**
 * An introduction cut to a few lines of its [start], and "Read the full introduction", which opens
 * the [full] text in place (#584); then the source's [credit].
 */
@Composable
private fun CollapsibleIntro(
    bookId: Int,
    start: String,
    onLink: (StudyLink) -> Unit,
    credit: @Composable () -> Unit,
    full: @Composable () -> Unit
) {
    var expanded by rememberSaveable(bookId) { mutableStateOf(false) }
    if (expanded) {
        full()
    } else {
        // A few lines, faded out at the cut, so the links below stay in view. The fade is the
        // sheet's own color, so it works in every theme.
        val fade = MaterialTheme.colorScheme.surfaceContainerLow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = collapsedIntroHeight())
                .clipToBounds()
        ) {
            IntroBody(start, onLink)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(with(LocalDensity.current) { (ReadingStyle.StudyBody.lineHeight * 0.6f).toDp() })
                    .background(Brush.verticalGradient(listOf(fade.copy(alpha = 0f), fade)))
            )
        }
    }
    // "Show less" far down a long introduction would leave the sheet scrolled into the people
    // and themes: bring the button, and the links under it, back into view.
    val toggleInView = remember { BringIntoViewRequester() }
    var collapses by remember { mutableIntStateOf(0) }
    LaunchedEffect(collapses) {
        if (collapses == 0) return@LaunchedEffect
        withFrameNanos { } // once the shorter summary is laid out
        toggleInView.bringIntoView()
    }
    val toggle = @Composable {
        IntroToggle(
            expanded,
            onExpandedChange = {
                expanded = it
                if (!it) collapses++
            },
            modifier = Modifier.bringIntoViewRequester(toggleInView)
        )
    }
    // Landscape has the width for the credit beside the button, which keeps the links below on
    // the first screen (#584); not in large text, where the button alone fills the line.
    if (isCompactHeight() && LocalDensity.current.fontScale <= 1.3f) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            toggle()
            Box(modifier = Modifier.weight(1f)) { credit() }
        }
    } else {
        toggle()
        credit()
    }
}

/** An introduction with its own headings ("Purpose") small and gray, not in the serif of "Study" right above (#594). */
@Composable
private fun IntroBody(markup: String, onLink: (StudyLink) -> Unit, modifier: Modifier = Modifier) {
    StudyBody(
        markup, onLink, modifier,
        headingStyle = MaterialTheme.typography.titleSmall,
        headingColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * "Read the full introduction" / "Show less" (#584). TalkBack hears the label and whether the
 * introduction is open, and can expand or collapse it from its actions menu.
 */
@Composable
internal fun IntroToggle(expanded: Boolean, onExpandedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val stateText = stringResource(if (expanded) R.string.about_book_intro_expanded else R.string.about_book_intro_collapsed)
    TextButton(
        onClick = { onExpandedChange(!expanded) },
        modifier = modifier.semantics {
            stateDescription = stateText
            if (expanded) collapse { onExpandedChange(false); true } else expand { onExpandedChange(true); true }
        }
    ) {
        Text(stringResource(if (expanded) R.string.about_book_intro_show_less else R.string.about_book_intro_read_more))
    }
}

/** The height of a collapsed introduction's lines. */
@Composable
private fun collapsedIntroHeight(): Dp {
    // Landscape has little height: fewer lines, so the links start on the first screen too.
    val lines = if (isCompactHeight()) SUMMARY_LINES_COMPACT else SUMMARY_LINES
    return with(LocalDensity.current) { (ReadingStyle.StudyBody.lineHeight * lines).toDp() }
}

/** How many lines of the introduction's summary show before "Read the full introduction" (#584). */
private const val SUMMARY_LINES = 4
private const val SUMMARY_LINES_COMPACT = 3

/**
 * The book's people and themes from the study notes, as chips that open in this sheet
 * ([onOpenPage]), then the notes' credit. Below the GotQuestions and BibleProject links (#584).
 */
@Composable
private fun StudyPeopleAndThemes(hub: State<BookStudy?>, links: ExternalLinks, onOpenPage: (StudyPage) -> Unit) {
    val shown = hub.value ?: return
    val people = shown.articles.filter { it.kind == StudyArticleKind.PROFILE }
    val themes = shown.articles.filter { it.kind == StudyArticleKind.THEME }
    // The introduction has its own credit under it (#595).
    if (people.isEmpty() && themes.isEmpty()) return
    SectionHeader(stringResource(R.string.study_notes_people_and_themes), Modifier.padding(top = SectionGap)) {
        StudySourceName(shown.credits)
    }
    if (people.isNotEmpty()) {
        SubsectionLabel(stringResource(R.string.about_book_people))
        IndentedChips(people, onOpenPage)
    }
    if (themes.isNotEmpty()) {
        SubsectionLabel(stringResource(R.string.about_book_themes), Modifier.padding(top = Spacing.xs))
        IndentedChips(themes, onOpenPage)
    }
    StudyNotesCredit(links, shown.credits)
}

/** People or themes, in line with the [SubsectionLabel] above them (#594). */
@Composable
private fun IndentedChips(articles: List<StudyArticleSummary>, onOpenPage: (StudyPage) -> Unit) {
    Column(
        modifier = Modifier.padding(start = SubsectionIndent),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        StudyArticleChips(articles, onOpen = { onOpenPage(StudyPage.Article(it)) }, limited = true)
    }
}

/**
 * BibleProject's videos about [chapter] itself (#407), under "This chapter", then a "The whole
 * book" label for the overview rows that follow. A long list (Exodus 20, Matthew 5) shows its
 * first few until asked for the rest, so the overviews stay in reach.
 */
@Composable
private fun PassageVideos(bookId: Int, chapter: Int, bookName: (Int) -> String, spanish: Boolean, links: ExternalLinks) {
    val passages = remember(bookId, chapter, spanish) { BookResources.passageVideos(bookId, chapter, spanish) }
    if (passages.isEmpty()) return
    var showAll by rememberSaveable(bookId, chapter) { mutableStateOf(false) }
    SubsectionLabel(stringResource(R.string.about_book_this_chapter))
    val shown = if (showAll || passages.size <= PASSAGES_SHOWN + 1) passages else passages.take(PASSAGES_SHOWN)
    shown.forEach { video ->
        val reference = video.reference(bookName(bookId))
        // A series about the same verses (the Character of God, the Shema) is told apart by part.
        val series = passages.filter { it.chapters == video.chapters && it.verses == video.verses }
        val title = if (series.size > 1) {
            stringResource(R.string.about_book_passage_video_part, reference, series.indexOf(video) + 1, series.size)
        } else {
            stringResource(R.string.about_book_passage_video, reference)
        }
        ResourceRow(title = title, onClick = { links.openYouTubeVideo(video.videoId) }) {
            VideoPlaceholder()
        }
    }
    if (shown.size < passages.size) {
        val hidden = passages.size - shown.size
        TextButton(onClick = { showAll = true }) {
            Text(pluralStringResource(R.plurals.about_book_show_more_videos, hidden, hidden))
        }
    }
    SubsectionLabel(stringResource(R.string.about_book_whole_book), Modifier.padding(top = Spacing.sm))
}

/** How many chapter videos show before "Show more"; a list just one longer shows whole. */
private const val PASSAGES_SHOWN = 3

/**
 * The sheet's second heading level: "This chapter" in Watch (#407), "People in this book" in
 * People and themes. Small and gray, indented after a short rule, so it can't be taken for a
 * [SectionHeader] right above it (#594).
 */
@Composable
private fun SubsectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = SubsectionIndent),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        // In the label's color: outlineVariant all but disappears on the dark themes' sheets.
        HorizontalDivider(modifier = Modifier.width(SubsectionRuleWidth), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
    }
}

/**
 * The sheet's first heading level: a section's [label] ("Read", "Watch") in the bold serif, as the
 * book picker's Testament headers (#593), and whose content it is, [source], on the right. At the
 * largest font a long label fills the line, so the source drops under it (#594).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeader(label: String, modifier: Modifier = Modifier, source: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = Spacing.sm)
                .semantics { heading() }
        )
        Box(modifier = Modifier.align(Alignment.CenterVertically)) { source() }
    }
}

/** One outside resource: [leading] art, what it is, and the opens-outside icon. */
@Composable
private fun ResourceRow(
    title: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            leading()
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.external_link_opens_outside),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Stands in for a thumbnail: no image loading, and nothing fetched just to draw the sheet. */
@Composable
private fun VideoPlaceholder() {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(LeadingWidth, LeadingHeight)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}
