package com.application.bibleapp.screens

import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.components.AiCrisisCard
import com.application.bibleapp.components.AiNoticeSheet
import com.application.bibleapp.components.AiReportSheet
import com.application.bibleapp.components.AiVerseCard
import com.application.bibleapp.components.AiVerseCardList
import com.application.bibleapp.components.AiAnswerPlaceholder
import com.application.bibleapp.components.AiTypingDots
import com.application.bibleapp.components.LinkText
import com.application.bibleapp.components.appendVersionTag
import com.application.bibleapp.components.rememberWaitingLong
import com.application.bibleapp.data.model.AiMessage
import com.application.bibleapp.data.model.AiQuestionPassage
import com.application.bibleapp.data.model.AiRole
import com.application.bibleapp.data.remote.AiAskResult
import com.application.bibleapp.data.remote.nextUtcMidnight
import com.application.bibleapp.data.remote.AiPartialAnswer
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.YouVersionBibles
import com.application.bibleapp.data.repository.AiHelperRepository.Companion.MAX_QUESTION_CHARS
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.isKeyboardOpenOrOpening
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider
import com.application.bibleapp.utils.AiAnswerPart
import com.application.bibleapp.utils.AppLanguage
import com.application.bibleapp.utils.CrisisPhrases
import com.application.bibleapp.utils.VerseReference
import com.application.bibleapp.utils.bookNameInVersion
import com.application.bibleapp.utils.citedReferences
import com.application.bibleapp.utils.formatChapterRange
import com.application.bibleapp.utils.formatVerseReference
import com.application.bibleapp.utils.crisisComfortVerse
import com.application.bibleapp.utils.parseAiAnswer
import com.application.bibleapp.utils.withoutUnfinishedMarker
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.utils.rememberHelplineUrl
import com.application.bibleapp.utils.rememberIsOnline
import com.application.bibleapp.utils.tabMovesFocus
import com.application.bibleapp.viewmodel.AskChatScroll
import com.application.bibleapp.viewmodel.AskUiState
import com.application.bibleapp.viewmodel.AskViewModel
import com.application.bibleapp.viewmodel.BibleViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The starter questions a new conversation offers (#128), with the ids the server knows them by,
 *  for their ready answers (#284; the server's StarterQuestions.kt has the same wording). */
private val STARTER_QUESTIONS = listOf(
    "saved" to R.string.ai_starter_saved,
    "baptism" to R.string.ai_starter_baptism,
    "trinity" to R.string.ai_starter_trinity,
    "prayer" to R.string.ai_starter_prayer,
    "start_reading" to R.string.ai_starter_start_reading,
    "death" to R.string.ai_starter_death
)

/**
 * Most answers come in 5–11 s (Render's logs, #280); past this the writing state says a longer
 * answer takes a little more time (#283). Counted from when the question goes, after any waking.
 */
private const val STILL_WRITING_AFTER_MILLIS = 15_000L

/**
 * The Ask tab (#128): the Bible Helper's chat. Signed out it explains itself and offers sign-in;
 * signed in it shows the open conversation (or starter questions), every way a question can fail,
 * and the one-time notice before the first question. Every answer can be reported, and one the
 * server flagged as a crisis shows the help card above it (#130). [onReadChapter] opens the reader at a cited
 * passage, the way a Search result does. [onWakeServer] starts Render's cold start while the person
 * types (#87). [onSessionEnded] runs when the server says the session is gone, so the app re-checks
 * whether it's still signed in (the refresh that failed has already cleared the tokens).
 */
@Composable
fun AskView(
    askViewModel: AskViewModel,
    bibleViewModel: BibleViewModel,
    isLoggedIn: Boolean,
    modifier: Modifier = Modifier,
    onSignInClick: () -> Unit,
    onWakeServer: () -> Unit,
    onSessionEnded: () -> Unit,
    onReadChapter: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    LaunchedEffect(isLoggedIn) {
        askViewModel.onSignInChanged(isLoggedIn)
        if (isLoggedIn) {
            // Before the wake-up's ping, so it reads the count only from a server already awake (#465).
            askViewModel.refreshUsage()
            onWakeServer()
        }
    }
    if (!isLoggedIn) {
        AskSignedOut(onSignInClick = onSignInClick, modifier = modifier)
        return
    }

    val state by askViewModel.state.collectAsState()
    val draft by askViewModel.draft.collectAsState()
    val noticeAccepted by askViewModel.noticeAccepted.collectAsState()
    val language = AppLanguage.answerLanguageTag(LocalConfiguration.current.locales[0])
    val online = rememberIsOnline()
    LaunchedEffect(state.failure) {
        if (state.failure == AiAskResult.SignedOut) onSessionEnded()
    }

    // Before the first question; until "Got it", it comes back at the next one.
    var noticeOpen by rememberSaveable { mutableStateOf(!noticeAccepted) }
    var sendAfterNotice by rememberSaveable { mutableStateOf(false) }
    // The starter a question waiting for the notice came from (#284).
    var starterAfterNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val send = { starter: String? ->
        if (noticeAccepted) {
            askViewModel.send(language, starter)
        } else {
            sendAfterNotice = true
            starterAfterNotice = starter
            noticeOpen = true
        }
    }
    if (noticeOpen) {
        AiNoticeSheet(
            onAccept = {
                askViewModel.acceptNotice()
                noticeOpen = false
                if (sendAfterNotice) askViewModel.send(language, starterAfterNotice)
                sendAfterNotice = false
                starterAfterNotice = null
            },
            onDismiss = {
                noticeOpen = false
                sendAfterNotice = false
            }
        )
    }

    val selectedVersion by bibleViewModel.selectedVersion.collectAsState()
    val bookNames by bibleViewModel.bookNames.collectAsState()
    val chapterStructure by bibleViewModel.chapterStructure.collectAsState()
    val bookName = { id: Int -> bookNameInVersion(selectedVersion.id, id, mapOf(selectedVersion.id to bookNames)) }
    val links = rememberExternalLinks { bibleViewModel.showMessage(it) }
    val helplineUrl = rememberHelplineUrl()

    var reportingId by rememberSaveable { mutableStateOf<Long?>(null) }
    reportingId?.let { answerId ->
        AiReportSheet(
            send = { reason, comment -> askViewModel.report(answerId, reason, comment, language) },
            onSent = {
                reportingId = null
                bibleViewModel.showMessage(UiText.Res(R.string.ai_report_sent))
            },
            onDismiss = { reportingId = null }
        )
    }

    AskChat(
        state = state,
        draft = draft,
        online = online,
        modifier = modifier,
        // The ESV's terms bar its text from AI features (#377): the cards show the KJV, and say why.
        kjvInsteadOf = selectedVersion.id.takeUnless { LicensedBibles.allowsAi(it) }?.let { bibleViewModel.versionLabel(it) },
        onDraftChange = askViewModel::onDraftChange,
        onSend = { send(null) },
        onStarter = { id, question ->
            askViewModel.onDraftChange(question)
            send(id)
        },
        onRetry = { askViewModel.retry(language) },
        onSignInClick = onSignInClick,
        onRemovePassage = askViewModel::removePassage,
        onOpenLink = links::openPage,
        onFindHelpline = { links.openPage(helplineUrl) },
        scroll = askViewModel.chatScroll,
        answer = { message, streaming ->
            // While it's written, a reference still being typed ("[[JHN 3:") waits until it's whole (#285).
            val text = if (streaming) withoutUnfinishedMarker(message.content) else message.content
            AiAnswer(
                message = message,
                parts = parseAiAnswer(answerWithBullets(text), chapterStructure),
                bookName = bookName,
                onReference = { onReadChapter(it.bookId, it.chapter, it.startVerse ?: 1) },
                onReport = { reportingId = message.id },
                onFindHelpline = { links.openPage(helplineUrl) },
                verseCard = { reference -> AiVerseCard(reference, bibleViewModel, onReadChapter) },
                streaming = streaming
            )
        }
    )
}

/** The chat without its view models, so previews can draw every state and tests can tap it (#468). */
@Composable
internal fun AskChat(
    state: AskUiState,
    draft: String,
    online: Boolean,
    modifier: Modifier,
    kjvInsteadOf: String? = null,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStarter: (id: String, question: String) -> Unit,
    onRetry: () -> Unit,
    onSignInClick: () -> Unit,
    onRemovePassage: () -> Unit,
    onOpenLink: (String) -> Unit = {},
    onFindHelpline: () -> Unit = {},
    scroll: AskChatScroll = remember { AskChatScroll() },
    answer: @Composable (message: AiMessage, streaming: Boolean) -> Unit
) {
    // Starts where the person left it: each tab tap is a new screen, whose list would start at the
    // top after reading a cited verse (#278).
    val listState = rememberLazyListState(scroll.firstVisibleItem, scroll.firstVisibleItemOffset)
    LaunchedEffect(listState, scroll) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (item, offset) -> scroll.savePosition(item, offset) }
    }
    val stillWriting = rememberWaitingLong(waiting = state.isSending && !state.isWaking, afterMillis = STILL_WRITING_AFTER_MILLIS)
    // A new question scrolls down to the "Thinking…" row; its answer then shows from its first line
    // (see AskChatScroll). Coming back to the screen with nothing new leaves the list where it was.
    LaunchedEffect(state.conversationId, state.messages.size, state.isSending, state.isWaking, state.failure, stillWriting) {
        val target = scroll.autoScrollTarget(state, stillWriting) ?: return@LaunchedEffect
        // Before the list's first layout an animated scroll does nothing (it has no items yet),
        // which is what left a returning chat at the top; jump there instead.
        if (listState.layoutInfo.totalItemsCount > 0) {
            listState.animateScrollToItem(target)
        } else {
            listState.scrollToItem(target)
        }
        // The "Thinking…" row or failure card is the list's last item.
        if (target == state.messages.size && target > 0) listState.keepEndInView(target)
    }

    // While the day's questions are used up (or the service rests), one banner says so in every
    // conversation (#271), unless the open question's own card already does.
    val limit = state.limit
    // Not while typing in landscape, where the field has only ~110dp above the keyboard; Send
    // already shows it can't go yet.
    val typingInCompactHeight = isCompactHeight() && isKeyboardOpenOrOpening()
    val limitBanner = limit != null && !typingInCompactHeight &&
        state.failure !is AiAskResult.DailyLimit && state.failure !is AiAskResult.Resting
    // The server's crisis flag can't come when no answer can (#444): a question that failed, or one
    // typed while offline or out of questions for the day, which Send can't send. The phone's own
    // phrases (#330) show the help card then, as Search's do.
    val unanswered = state.failure?.let { state.messages.lastOrNull()?.takeIf { it.role == AiRole.USER }?.content }
    val unsendable = draft.takeIf { !online || limit != null }
    val phoneCrisis = remember(unanswered, unsendable) { listOfNotNull(unanswered, unsendable).any(CrisisPhrases::matches) }
    LaunchedEffect(phoneCrisis) {
        if (phoneCrisis) listState.layoutInfo.totalItemsCount.takeIf { it > 0 }?.let { listState.animateScrollToItem(it - 1) }
    }
    // Answered too, the phone's phrases show the card when the server's guide missed (#444): a
    // floor under its flag, since the phrases have no false alarm on the routing probes.
    val phoneCrisisAnswers = remember(state.messages) {
        state.messages.zipWithNext()
            .filter { (question, answer) -> question.role == AiRole.USER && answer.role == AiRole.ASSISTANT && !answer.crisis && CrisisPhrases.matches(question.content) }
            .mapTo(HashSet()) { (_, answer) -> answer.id }
    }
    val lastQuestion = state.messages.lastOrNull()?.takeIf { it.role == AiRole.USER }?.content
    val writingToCrisis = remember(lastQuestion) { lastQuestion != null && CrisisPhrases.matches(lastQuestion) }
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        AnimatedVisibility(visible = !online) { OfflineBanner() }
        AnimatedVisibility(visible = online && limitBanner) { limit?.let { LimitBanner(it) } }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            if (state.messages.isEmpty() && !state.isSending) {
                // With a passage attached the question is already written; starters would only distract.
                item(key = "intro") {
                    // Starters have ready answers that don't use a daily question, so they stay on
                    // while the limit lasts (#284).
                    AskIntro(onStarter = onStarter, enabled = online, showStarters = state.passage == null, kjvInsteadOf = kjvInsteadOf)
                }
            }
            items(state.messages, key = { it.id }) { message ->
                when {
                    message.role == AiRole.USER -> QuestionBubble(message, onOpenLink)
                    message.id in phoneCrisisAnswers -> answer(message.copy(crisis = true), false)
                    else -> answer(message, false)
                }
            }
            if (state.isSending) {
                item(key = "thinking") {
                    // The answer as it's written (#285), in place of the writing state once it starts.
                    val partial = state.partial
                    if (partial != null) {
                        answer(AiMessage(STREAMING_ID, state.conversationId ?: STREAMING_ID, AiRole.ASSISTANT, partial.text, partial.crisis || writingToCrisis, createdAt = ""), true)
                    } else {
                        Writing(waking = state.isWaking, stillWriting = stillWriting)
                    }
                }
            }
            if (phoneCrisis) {
                item(key = "phone-crisis") { AiCrisisCard(onFindHelpline = onFindHelpline) }
            }
            state.failure?.let { failure ->
                item(key = "failure") {
                    FailureCard(failure = failure, online = online, onRetry = onRetry, onSignInClick = onSignInClick)
                }
            }
        }
        // Not while the limit's card or banner already says it. With the reset in local time,
        // since 00:00 UTC is a different hour in every time zone (#465).
        state.remainingToday?.takeIf { it <= REMAINING_SHOWN_FROM && limit == null && state.failure !is AiAskResult.DailyLimit }?.let { remaining ->
            Text(
                text = stringResource(
                    R.string.ai_remaining_with_reset,
                    pluralStringResource(R.plurals.ai_remaining_today, remaining, remaining),
                    resetTimeText(nextUtcMidnight(System.currentTimeMillis()))
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.lg)
            )
        }
        // In landscape the chip sits beside the field instead of on a row of its own, which left
        // the conversation a line or two of the little height there is (#210).
        val compact = isCompactHeight()
        val passage = state.passage
        if (passage != null && !compact) {
            PassageChip(
                passage.label,
                onRemove = onRemovePassage,
                modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.xs)
            )
        }
        QuestionField(
            draft = draft,
            // The field stays editable, so a question can wait there for the reset (#271).
            canSend = draft.isNotBlank() && !state.isSending && online && limit == null,
            onDraftChange = onDraftChange,
            onSend = onSend,
            leading = if (passage != null && compact) {
                {
                    PassageChip(
                        passage.label,
                        onRemove = onRemovePassage,
                        modifier = Modifier.padding(end = Spacing.sm).widthIn(max = PASSAGE_CHIP_MAX_WIDTH)
                    )
                }
            } else {
                null
            }
        )
    }
}

/**
 * The answers' verse cards load their text after the chat has scrolled, and grow, which pushed a
 * failure card at the end back out of view (#278). Follows the end while they settle: until the
 * person drags the list, or [KEEP_END_MILLIS] have passed.
 */
private suspend fun LazyListState.keepEndInView(lastItem: Int) {
    withTimeoutOrNull(KEEP_END_MILLIS) {
        coroutineScope {
            val follow = launch {
                snapshotFlow { canScrollForward }.collect { below -> if (below) scrollToItem(lastItem) }
            }
            interactionSource.interactions.first { it is DragInteraction.Start }
            follow.cancel()
        }
    }
}

/** Long enough for the verse cards to load after a cold start. */
private const val KEEP_END_MILLIS = 3_000L

/** The id of an answer still being written, which has none yet (#285). */
private const val STREAMING_ID = -2L

/** "Questions left today" shows once this few remain (#128): from 5, early enough to plan the
 *  last ones, without a count all the time that would make the limit feel tighter (#465). */
private const val REMAINING_SHOWN_FROM = 5

/** In landscape the passage chip shares the field's row; past this a long reference ellipsizes (#210). */
private val PASSAGE_CHIP_MAX_WIDTH = 280.dp

@Composable
private fun AskSignedOut(onSignInClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = Icons.Outlined.QuestionAnswer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = stringResource(R.string.ai_signed_out_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.ai_signed_out_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onSignInClick) { Text(stringResource(R.string.action_sign_in)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskIntro(
    onStarter: (id: String, question: String) -> Unit,
    enabled: Boolean,
    showStarters: Boolean,
    kjvInsteadOf: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(text = stringResource(R.string.ai_intro_title), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.ai_intro_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (kjvInsteadOf != null) Text(
            text = stringResource(R.string.ai_version_kjv_note, kjvInsteadOf),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (showStarters) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            STARTER_QUESTIONS.forEach { (id, res) ->
                val question = stringResource(res)
                SuggestionChip(onClick = { onStarter(id, question) }, label = { Text(question) }, enabled = enabled)
            }
        }
    }
}

/** A question, with the passage it was asked about above it (#281). */
@Composable
private fun QuestionBubble(message: AiMessage, onOpenLink: (String) -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(start = Spacing.xxl), contentAlignment = Alignment.CenterEnd) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                message.passage?.let { PassageQuote(it, onOpenLink) }
                Text(text = message.content, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/**
 * The verses a question was asked about (#281), so a reopened conversation still says which: the
 * reference, and the text cut to a few lines until it's tapped.
 */
@Composable
private fun PassageQuote(passage: AiQuestionPassage, onOpenLink: (String) -> Unit) {
    var expanded by rememberSaveable(passage.reference) { mutableStateOf(false) }
    var overflows by remember(passage) { mutableStateOf(false) }
    val toggleLabel = stringResource(if (expanded) R.string.ai_passage_show_less else R.string.ai_passage_show_whole)
    Row(
        modifier = Modifier
            .height(IntrinsicSize.Min)
            .then(
                if (overflows || expanded) {
                    Modifier.clickable(onClickLabel = toggleLabel) { expanded = !expanded }
                } else {
                    Modifier
                }
            )
    ) {
        // A quotation bar, decorative: the bubble's text color, faded.
        Box(
            modifier = Modifier
                .width(PASSAGE_QUOTE_BAR_WIDTH)
                .fillMaxHeight()
                .background(LocalContentColor.current.copy(alpha = PASSAGE_QUOTE_BAR_ALPHA), MaterialTheme.shapes.extraSmall)
        )
        Column(modifier = Modifier.padding(start = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                LinkText(text = passageLabel(passage, onOpenLink), style = MaterialTheme.typography.labelLarge)
            }
            // Empty once a licensed version is taken off the app (#383): only the reference stays.
            if (passage.text.isNotEmpty()) Text(
                text = passage.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                maxLines = if (expanded) Int.MAX_VALUE else PASSAGE_QUOTE_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow }
            )
        }
    }
}

/**
 * [passage]'s label, its licensed version's tag ("Juan 3:16 (LBLA)") linked to the publisher's site
 * (Lockman's rule for quoted verses, #383), in the bubble's own text color so it reads on any theme.
 */
@Composable
private fun passageLabel(passage: AiQuestionPassage, onOpenLink: (String) -> Unit): AnnotatedString {
    val url = passage.publisherUrl
    val tag = passage.linkedTag
    val at = if (url != null && tag != null) passage.label.lastIndexOf("($tag)") else -1
    if (at < 0) return AnnotatedString(passage.label)
    val linkColor = LocalContentColor.current
    return buildAnnotatedString {
        append(passage.label.substring(0, at + 1))
        appendVersionTag(tag!!, url, linkColor, onOpenLink)
        append(passage.label.substring(at + 1 + tag.length))
    }
}

/** How much of an asked-about passage a question shows before it's tapped (#281). */
private const val PASSAGE_QUOTE_LINES = 3
private val PASSAGE_QUOTE_BAR_WIDTH = 3.dp
private const val PASSAGE_QUOTE_BAR_ALPHA = 0.4f

/**
 * One answer: the crisis help card first when the server flagged it (#130), the "AI answer" label
 * (plan section 7), the text with each cited passage as a link, a verse card for each one under it
 * (#129), and the report action (#130). A whole book shows as its name (#190).
 *
 * While it's [streaming] (#285), the help card shows without its verse of comfort (#282), which
 * depends on what the answer cites, and the verse cards and Report wait for the end; typing dots
 * under the text show more is coming.
 */
@Composable
private fun AiAnswer(
    message: AiMessage,
    parts: List<AiAnswerPart>,
    bookName: (Int) -> String,
    onReference: (VerseReference) -> Unit,
    onReport: () -> Unit,
    onFindHelpline: () -> Unit,
    verseCard: @Composable (VerseReference) -> Unit,
    streaming: Boolean = false
) {
    val cited = parts.citedReferences()
    // Shown in the help card, so not again under the answer (#282). Chosen once the answer is
    // complete, since it depends on what the answer cites.
    val comfort = if (message.crisis && !streaming) crisisComfortVerse(cited) else null
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (message.crisis) AiCrisisCard(onFindHelpline = onFindHelpline, verse = comfort?.let { { verseCard(it) } })
        // A crisis answer can be the help card alone: the server sends no text when the model
        // wrote only the crisis marker (docs/api_contract.md).
        if (message.content.isNotBlank()) {
            AiAnswerLabel()
            LinkText(
                text = answerText(parts, bookName, MaterialTheme.colorScheme.primary, onReference),
                style = MaterialTheme.typography.bodyLarge
            )
            if (streaming) {
                AiTypingDots()
                return@Column
            }
            AiVerseCardList(cited.filter { it != comfort }) { verseCard(it) }
            // Inside: a report needs an answer to send.
            TextButton(onClick = onReport, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.ai_action_report), modifier = Modifier.padding(start = Spacing.xs))
            }
        }
    }
}

@Composable
private fun AiAnswerLabel() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = stringResource(R.string.ai_answer_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The instructions allow simple lists that start with "- " (system_prompt.md); show them as bullets. */
private fun answerWithBullets(answer: String): String = answer.replace(Regex("(?m)^[ \t]*[-*] "), "• ")

private fun answerText(
    parts: List<AiAnswerPart>,
    bookName: (Int) -> String,
    linkColor: Color,
    onReference: (VerseReference) -> Unit
): AnnotatedString = buildAnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium))
    parts.forEach { part ->
        when (part) {
            is AiAnswerPart.Text -> append(part.text)
            is AiAnswerPart.Book -> append(bookName(part.bookId))
            // A range of chapters opens the reader at the first one (#339).
            is AiAnswerPart.Chapters -> withLink(
                LinkAnnotation.Clickable(tag = "verse", styles = linkStyle) {
                    onReference(VerseReference(part.bookId, part.first))
                }
            ) {
                append(formatChapterRange(part.bookId, part.first, part.last, bookName))
            }
            is AiAnswerPart.Reference -> withLink(
                LinkAnnotation.Clickable(tag = "verse", styles = linkStyle) { onReference(part.reference) }
            ) {
                append(formatVerseReference(part.reference, bookName))
            }
        }
    }
}

@Composable
private fun Writing(waking: Boolean, stillWriting: Boolean) {
    val step = stringResource(
        when {
            waking -> R.string.ai_stage_waking
            stillWriting -> R.string.ai_stage_still_writing
            else -> R.string.ai_stage_writing
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AiAnswerLabel()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AiTypingDots()
            // Read out as it changes, since the dots say nothing to TalkBack.
            Text(
                text = step,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (waking) {
            Text(
                text = stringResource(R.string.ai_waking_detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            AiAnswerPlaceholder(modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}

/** Why the last question has no answer, and what can be done about it. */
@Composable
private fun FailureCard(failure: AiAskResult.Failure, online: Boolean, onRetry: () -> Unit, onSignInClick: () -> Unit) {
    // The daily limit and resting messages are whole sentences with the reset time, also used by
    // the banner, so they go without a title (#283).
    val title = when (failure) {
        AiAskResult.Offline -> stringResource(R.string.ai_failure_offline_title)
        AiAskResult.Unavailable -> stringResource(R.string.ai_failure_unavailable_title)
        AiAskResult.Unanswerable -> stringResource(R.string.ai_failure_unanswerable_title)
        AiAskResult.RateLimited -> stringResource(R.string.ai_failure_rate_limited_title)
        AiAskResult.SignedOut -> stringResource(R.string.ai_failure_signed_out_title)
        is AiAskResult.DailyLimit, is AiAskResult.Resting -> null
    }
    val icon = when (failure) {
        AiAskResult.Offline -> Icons.Outlined.CloudOff
        AiAskResult.Unavailable -> Icons.Outlined.SyncProblem
        AiAskResult.Unanswerable -> Icons.Outlined.Info
        AiAskResult.RateLimited -> Icons.Outlined.HourglassEmpty
        AiAskResult.SignedOut -> Icons.Outlined.AccountCircle
        is AiAskResult.DailyLimit -> Icons.Outlined.Schedule
        is AiAskResult.Resting -> Icons.Outlined.Bedtime
    }
    val message = when (failure) {
        AiAskResult.Offline -> stringResource(R.string.ai_failure_offline)
        AiAskResult.Unavailable -> stringResource(R.string.ai_failure_unavailable)
        AiAskResult.Unanswerable -> stringResource(R.string.ai_failure_unanswerable)
        AiAskResult.RateLimited -> stringResource(R.string.ai_failure_rate_limited)
        AiAskResult.SignedOut -> stringResource(R.string.ai_failure_signed_out)
        is AiAskResult.DailyLimit -> stringResource(R.string.ai_failure_daily_limit, resetTimeText(failure.resetsAtMillis))
        is AiAskResult.Resting -> stringResource(R.string.ai_failure_resting, resetTimeText(failure.resetsAtMillis))
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    title?.let {
                        Text(text = it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when (failure) {
                AiAskResult.Offline, AiAskResult.Unavailable, AiAskResult.RateLimited ->
                    Button(onClick = onRetry, enabled = online, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.action_retry), modifier = Modifier.padding(start = Spacing.sm))
                    }
                AiAskResult.SignedOut ->
                    Button(onClick = onSignInClick, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.action_sign_in))
                    }
                // Trying again before the reset can't help, nor can asking a refused question again (#496).
                is AiAskResult.DailyLimit, is AiAskResult.Resting, AiAskResult.Unanswerable -> Unit
            }
        }
    }
}

/** The daily limit or the resting service, above every conversation until it resets (#271). The
 *  same words as the card under a question that hit it. */
@Composable
private fun LimitBanner(limit: AiAskResult.Failure) {
    val message = when (limit) {
        is AiAskResult.Resting -> stringResource(R.string.ai_failure_resting, resetTimeText(limit.resetsAtMillis))
        is AiAskResult.DailyLimit -> stringResource(R.string.ai_failure_daily_limit, resetTimeText(limit.resetsAtMillis))
        else -> return
    }
    // primaryContainer like the offline banner: secondaryContainer is the selection color (#244).
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/** When the daily limits reset (00:00 UTC), as a weekday and time in the phone's time zone and
 *  12/24-hour setting: "Tue 7:00 PM". */
@Composable
internal fun resetTimeText(epochMillis: Long): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val skeleton = if (DateFormat.is24HourFormat(context)) "EEEHm" else "EEEhm"
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(epochMillis))
}

@Composable
private fun OfflineBanner() {
    // primaryContainer: secondaryContainer is the selection color, solid black in Ink (#244).
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.ai_offline_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/** The verses "Ask about this verse" attached (#132), above the field (beside it in landscape, #210) while they go with each question. */
@Composable
private fun PassageChip(label: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(start = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.ai_passage_remove, label), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun QuestionField(
    draft: String,
    canSend: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    leading: (@Composable () -> Unit)? = null
) {
    val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
    val counter = stringResource(R.string.ai_question_counter, numbers.format(draft.length), numbers.format(MAX_QUESTION_CHARS))
    // In landscape the counter goes inside the field, and the field grows less, so the
    // conversation keeps most of the little height there is.
    val compact = isCompactHeight()
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.invoke()
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = { Text(stringResource(R.string.ai_question_placeholder)) },
            suffix = if (compact) {
                { Text(counter, style = MaterialTheme.typography.bodySmall) }
            } else {
                null
            },
            supportingText = if (compact) {
                null
            } else {
                { Text(text = counter, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) }
            },
            maxLines = if (compact) 2 else 5,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.weight(1f).tabMovesFocus()
        )
        IconButton(
            onClick = onSend,
            enabled = canSend,
            // Level with the field, not with the counter under it.
            modifier = if (compact) Modifier else Modifier.padding(bottom = Spacing.lg)
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.ai_action_send))
        }
    }
}

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Landscape", widthDp = 780, heightDp = 360)
@Composable
private fun AskChatPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    val messages = listOf(
        AiMessage(
            1, 1, AiRole.USER, "What does this passage mean?", createdAt = "",
            passage = AiQuestionPassage(
                "John 3:16-17 (KJV)",
                "JHN 3:16-17",
                "16 For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life. 17 For God sent not his Son into the world to condemn the world; but that the world through him might be saved."
            )
        ),
        AiMessage(2, 1, AiRole.ASSISTANT, "One God in three persons: the Father, the Son and the Holy Spirit [[MAT 28:19]]. On his gifts, read [[1CO 12-14]].\n- The [[PSA]] praise him.", createdAt = ""),
        AiMessage(3, 1, AiRole.USER, "How should I pray?", createdAt = ""),
        // A licensed version's passage (#383): its tag links to the publisher. Placeholder words:
        // licensed text never goes in this repo.
        AiMessage(
            4, 1, AiRole.USER, "What does this passage mean?", createdAt = "",
            passage = YouVersionBibles.all.first().let { bible ->
                AiQuestionPassage("Juan 3:16 (${bible.abbreviation})", "JHN 3:16", "The verse in the reader's licensed version.", bible.id)
            }
        )
    )
    BibleAppTheme(palette = palette) {
        Surface {
            AskChat(
                state = AskUiState(
                    conversationId = 1, messages = messages, failure = AiAskResult.Unavailable, remainingToday = 2,
                    passage = AiQuestionPassage("John 3:16", "JHN 3:16", "For God so loved the world")
                ),
                draft = "Why",
                online = false,
                modifier = Modifier,
                onDraftChange = {},
                onSend = {},
                onStarter = { _, _ -> },
                onRetry = {},
                onSignInClick = {},
                onRemovePassage = {},
                answer = { message, streaming ->
                    AiAnswer(
                        message = message,
                        parts = parseAiAnswer(answerWithBullets(message.content)),
                        bookName = { when (it) { 40 -> "Matthew"; 46 -> "1 Corinthians"; else -> "Psalms" } },
                        onReference = {},
                        onReport = {},
                        onFindHelpline = {},
                        verseCard = {},
                        streaming = streaming
                    )
                }
            )
        }
    }
}

/** A question the server refused (#496): the "can't answer this" card, with no Retry, in every
 *  color theme at once, since PreviewActivity on a device shows only a provider's first value. */
@Preview(name = "Light", widthDp = 360, heightDp = 900)
@Preview(name = "Dark", widthDp = 360, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Landscape", widthDp = 780, heightDp = 900)
@Composable
private fun AskUnanswerablePreview() {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        ThemePalette.entries.forEach { palette ->
            BibleAppTheme(palette = palette) {
                Surface {
                    Column(modifier = Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(stringResource(palette.labelRes), style = MaterialTheme.typography.labelMedium)
                        FailureCard(AiAskResult.Unanswerable, online = true, onRetry = {}, onSignInClick = {})
                    }
                }
            }
        }
    }
}

/** A new conversation while today's questions are used up (#271): the banner, the starters and
 *  Send disabled, and a draft waiting in the field for the reset. */
@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Landscape", widthDp = 780, heightDp = 360)
@Composable
private fun AskLimitPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface {
            AskChat(
                state = AskUiState(limit = AiAskResult.DailyLimit(System.currentTimeMillis() + 3_600_000L)),
                draft = "What does grace mean?",
                online = true,
                modifier = Modifier,
                onDraftChange = {},
                onSend = {},
                onStarter = { _, _ -> },
                onRetry = {},
                onSignInClick = {},
                onRemovePassage = {},
                answer = { _, _ -> }
            )
        }
    }
}

/** Offline, with a crisis question typed that Send can't send (#444): the phone's own phrases show
 *  the help card, as Search does. */
@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Landscape", widthDp = 780, heightDp = 360)
@Composable
private fun AskOfflineCrisisPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface {
            AskChat(
                state = AskUiState(),
                draft = "Everyone would be better off without me",
                online = false,
                modifier = Modifier,
                onDraftChange = {},
                onSend = {},
                onStarter = { _, _ -> },
                onRetry = {},
                onSignInClick = {},
                onRemovePassage = {},
                answer = { _, _ -> }
            )
        }
    }
}

/** A question on its way (#283): the writing state, or [waking] a sleeping server first (#280),
 *  or the answer as it's written ([partial], #285). */
@Composable
private fun AskWritingPreviewContent(palette: ThemePalette, waking: Boolean, partial: AiPartialAnswer? = null) {
    BibleAppTheme(palette = palette) {
        Surface {
            AskChat(
                state = AskUiState(
                    conversationId = 1,
                    messages = listOf(AiMessage(1, 1, AiRole.USER, "How should I pray?", createdAt = "")),
                    isSending = true,
                    isWaking = waking,
                    partial = partial
                ),
                draft = "",
                online = true,
                modifier = Modifier,
                onDraftChange = {},
                onSend = {},
                onStarter = { _, _ -> },
                onRetry = {},
                onSignInClick = {},
                onRemovePassage = {},
                answer = { message, streaming ->
                    AiAnswer(
                        message = message,
                        parts = parseAiAnswer(answerWithBullets(if (streaming) withoutUnfinishedMarker(message.content) else message.content)),
                        bookName = { "Matthew" },
                        onReference = {},
                        onReport = {},
                        onFindHelpline = {},
                        verseCard = {},
                        streaming = streaming
                    )
                }
            )
        }
    }
}

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AskWritingPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) =
    AskWritingPreviewContent(palette, waking = false)

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AskWakingPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) =
    AskWritingPreviewContent(palette, waking = true)

/** An answer halfway written (#285): its reference is a link, the one still being typed waits. */
@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AskStreamingPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) =
    AskWritingPreviewContent(
        palette,
        waking = false,
        partial = AiPartialAnswer("Jesus taught us to pray to our Father in heaven [[MAT 6:9-13]]. Pray honestly and often, as [[MAT 7:", crisis = false)
    )

/** A crisis answer as it's written (#285): the help card first, its verse once the answer is whole. */
@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AskStreamingCrisisPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) =
    AskWritingPreviewContent(palette, waking = false, partial = AiPartialAnswer("You matter to God, and you", crisis = true))
