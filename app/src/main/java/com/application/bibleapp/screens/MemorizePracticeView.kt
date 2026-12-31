package com.application.bibleapp.screens

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import com.application.bibleapp.components.PagerPage
import com.application.bibleapp.components.rememberAnimationsEnabled
import com.application.bibleapp.utils.isNextTile
import com.application.bibleapp.utils.pickScrambleTargets
import com.application.bibleapp.utils.scrambledTiles
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import com.application.bibleapp.ui.theme.LocalThemePalette
import com.application.bibleapp.ui.theme.lampBody
import com.application.bibleapp.ui.theme.LAMP_GLOW_ALPHA
import com.application.bibleapp.ui.theme.LampFlameCore
import com.application.bibleapp.ui.theme.LampFlameEdge
import com.application.bibleapp.ui.theme.LampFlameOuter
import com.application.bibleapp.ui.theme.LampGlow
import com.application.bibleapp.ui.theme.lampHighlight
import com.application.bibleapp.ui.theme.lampHole
import com.application.bibleapp.ui.theme.lampShade
import com.application.bibleapp.ui.theme.lampRightKey
import com.application.bibleapp.ui.theme.lampRoom
import com.application.bibleapp.ui.theme.night
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.ThemePalette
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider
import com.application.bibleapp.utils.LAMP_DROPS
import com.application.bibleapp.utils.LampGuess
import com.application.bibleapp.utils.LampState
import com.application.bibleapp.utils.LampWord
import com.application.bibleapp.utils.lampAlphabet
import com.application.bibleapp.utils.lampPlayable
import com.application.bibleapp.utils.pickLampWords
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.DEFAULT_VERSION
import com.application.bibleapp.data.model.MAX_MEMORY_LEVEL
import com.application.bibleapp.data.model.MemoryPassage
import com.application.bibleapp.data.model.MemorySort
import com.application.bibleapp.data.model.MemoryStatus
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.PRACTICE_LADDER
import com.application.bibleapp.data.model.PracticeChoice
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.data.model.PracticeOutcome
import com.application.bibleapp.data.model.PracticePage
import com.application.bibleapp.data.model.REFERENCE_DECOYS
import com.application.bibleapp.data.model.REVIEW_INTERVAL_DAYS
import com.application.bibleapp.data.model.ReferenceQuestion
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.FIRST_DAY_MAX_LEVEL
import com.application.bibleapp.data.model.buildPracticePages
import com.application.bibleapp.data.model.localEpochDay
import com.application.bibleapp.data.repository.dailyVerseDateKey
import com.application.bibleapp.data.model.daysUntilReview
import com.application.bibleapp.data.model.isDue
import com.application.bibleapp.data.model.startsFirstDay
import com.application.bibleapp.data.model.movesOnAfterPass
import com.application.bibleapp.data.model.nextGameAfterPass
import com.application.bibleapp.data.model.showsIntroduction
import com.application.bibleapp.data.model.playableGame
import com.application.bibleapp.data.model.practiceLadder
import com.application.bibleapp.data.model.passage
import com.application.bibleapp.data.model.referenceDecoys
import com.application.bibleapp.data.model.sortedFor
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.components.HowToPlaySheet
import com.application.bibleapp.components.gameHelp
import com.application.bibleapp.data.model.showsGameHint
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import com.application.bibleapp.utils.localeForLanguageCode
import com.application.bibleapp.utils.PracticeWord
import com.application.bibleapp.utils.TypedMark
import com.application.bibleapp.utils.bookNameInVersion
import com.application.bibleapp.utils.checkTypedVerse
import com.application.bibleapp.utils.joinWords
import com.application.bibleapp.utils.pickGaps
import com.application.bibleapp.utils.practiceWords
import com.application.bibleapp.utils.shuffledOrder
import com.application.bibleapp.utils.splitPhrases
import com.application.bibleapp.utils.LocalInAppReview
import com.application.bibleapp.utils.tapGamePassed
import com.application.bibleapp.utils.tabMovesFocus
import com.application.bibleapp.utils.verseRefsText
import com.application.bibleapp.utils.wordBank
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.viewmodel.VerseTextKey
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Memorize practice (#363): a full-screen feed with one passage per page, swiped up like short
 * videos, and a summary page at the end. Each passage's games sit side by side (#416): it opens
 * on the game for its level, and passing one moves on to the next. All on the device: no AI, no
 * server, so it works offline. Progress goes through [BibleViewModel.recordMemoryPractice] and
 * syncs like any other Memorize change.
 *
 * The pages and their results are kept in saved state, so turning the phone or coming back to
 * the app keeps the feed as it was, even though a passage's level (and so Mixed's game for it)
 * changes as it's played.
 *
 * [learn] is "Learn this verse" (#442): each passage starts at the first game, to play all six in
 * a row; on a passage's first day ([startsFirstDay]) each pass raises it, up to level 3. A new
 * passage, and every one in [learn], opens on "Read and listen" first ([showsIntroduction], #479).
 *
 * [daily] is today's verse to memorize (#502): [ids] start with it, and it plays one game, the
 * one for its level, then a page says it's done; the rest of the list follows as usual.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemorizePracticeView(
    bibleViewModel: BibleViewModel,
    ids: List<Long>,
    game: PracticeGame?,
    modifier: Modifier = Modifier,
    learn: Boolean = false,
    daily: Boolean = false,
    onOpenInBible: (MemoryVerse) -> Unit,
    onDone: () -> Unit
) {
    val loaded by bibleViewModel.libraryLoaded.collectAsState()
    val verses by bibleViewModel.libraryMemoryVerses.collectAsState()
    val textByKey by bibleViewModel.libraryVerseText.collectAsState()
    val bookNames by bibleViewModel.libraryBookNames.collectAsState()
    val missingVersions by bibleViewModel.libraryMissingVersionLabels.collectAsState()
    val catalog by bibleViewModel.availableVersions.collectAsState()
    val streakDays by bibleViewModel.practiceStreakDays.collectAsState()
    val gamePlays by bibleViewModel.gamePlays.collectAsState()
    val dailyPick by bibleViewModel.dailyMemoryPick.collectAsState()
    LaunchedEffect(Unit) { if (!loaded) bibleViewModel.loadLibrary() }

    val seed = rememberSaveable { Random.nextInt() }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var pageCodes by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var outcomeCodes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // One "page:GAME" per "Try again" (#416): how many times a game was started over, so its
    // new round keeps its place through a turn of the phone.
    var retryCodes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // Passages left out because their text isn't on the device (a licensed chapter not read yet, offline).
    var textMissing by rememberSaveable { mutableStateOf(false) }
    // Passages on their first day when the practice began (#442), kept through "Practice again"
    // (it's only one day either way: applyPracticeResult checks the day). The view model also
    // remembers them for the day, for a practice opened again later (#481).
    var firstDayIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    val pages = remember(pageCodes) { pageCodes?.map(::decodePage) }
    val outcomes = remember(outcomeCodes) { outcomeCodes.associate(::decodeOutcome) }
    val retries = remember(retryCodes) { retryCodes.groupingBy { it }.eachCount() }

    val textOf = { verse: MemoryVerse -> passageText(verse.versionId, verse.passage, textByKey) }
    LaunchedEffect(loaded, round) {
        if (!loaded || pageCodes != null) return@LaunchedEffect
        val byId = verses.associateBy { it.localId }
        val listed = ids.mapNotNull { byId[it] }
        val chosen = listed.filter { textOf(it).isNotBlank() }
        textMissing = chosen.size < listed.size
        val random = Random(seed + round)
        firstDayIds = (firstDayIds + bibleViewModel.startFirstDayPractice(chosen)).distinct()
        // Today's verse is first only while its text is there: otherwise the feed is an ordinary one.
        val dailyFeed = daily && chosen.firstOrNull()?.localId == ids.firstOrNull()
        pageCodes = buildPracticePages(
            chosen, PracticeChoice(game), random, learn, localEpochDay(System.currentTimeMillis()), dailyFeed
        ) { verse ->
            referenceDecoys(
                verse.passage, verses.map { it.passage }, chapterVerseCount(verse, textByKey), random
            ) { passageText(verse.versionId, it, textByKey).isNotBlank() }.size == com.application.bibleapp.data.model.REFERENCE_DECOYS
        }.map(::encodePage)
    }

    // Each page pads itself for the keyboard (PracticePageLayout), not the feed: a feed that
    // shrank with the keyboard scrolled on its own to keep the text field in view, onto the next
    // page, on a landscape phone.
    Column(modifier = modifier.fillMaxSize()) {
        val currentPages = pages
        when {
            currentPages == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            currentPages.isEmpty() -> NothingToPractice(onDone, textMissing)
            else -> {
                val pagerState = rememberPagerState { currentPages.size }
                val scope = rememberCoroutineScope()
                LaunchedEffect(round) { if (round > 0) pagerState.scrollToPage(0) }
                val gamePages = currentPages.count { it is PracticePage.Game }
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    key = { "$round-$it" }
                ) { index ->
                    PagerPage(pagerState, index) {
                        Box(Modifier.fillMaxSize().then(KeepPageInPlace)) {
                            when (val page = currentPages[index]) {
                                PracticePage.DailyDone -> {
                                    val today = (currentPages.firstOrNull() as? PracticePage.Game)?.verseLocalId
                                    val verse = verses.firstOrNull { it.localId == today }
                                    val next = (currentPages.getOrNull(index + 1) as? PracticePage.Game)?.takeIf { !it.bonus }
                                        ?.let { n -> verses.firstOrNull { it.localId == n.verseLocalId } }
                                    DailyDonePage(
                                        done = dailyPick?.let { it.localId == today && it.done && it.day == dailyVerseDateKey() } == true,
                                        verse = verse,
                                        text = verse?.let(textOf).orEmpty(),
                                        reference = verse?.let { v -> verseRefsText(v.verses) { bookNameInVersion(v.versionId, it, bookNames) } },
                                        streakDays = streakDays,
                                        nextReference = next?.let { v -> verseRefsText(v.verses) { bookNameInVersion(v.versionId, it, bookNames) } },
                                        onBackToToday = { scope.launch { pagerState.animateScrollToPage(0) } },
                                        onNext = { scope.launch { pagerState.animateScrollToPage(index + 1) } },
                                        onDone = onDone
                                    )
                                }
                                PracticePage.Summary -> {
                                    // Bonus rounds don't count; a passage played in several games counts once.
                                    val played = outcomes.filterKeys { (currentPages[it.page] as? PracticePage.Game)?.bonus == false }
                                    // A finished practice with a game passed: a good moment for Play's
                                    // rating card (#426). Only once the summary has settled on screen
                                    // (the pager also lays out a page being swiped toward), and after a
                                    // moment, so the result is seen first.
                                    if (pagerState.settledPage == index && played.values.any { it.passed }) {
                                        val review = LocalInAppReview.current
                                        LaunchedEffect(round) {
                                            delay(REVIEW_AFTER_SUMMARY_MS)
                                            review?.onPracticePassed()
                                        }
                                    }
                                    val playedVerses = played.keys.mapNotNull { (currentPages[it.page] as? PracticePage.Game)?.verseLocalId }
                                        .distinct().mapNotNull { id -> verses.firstOrNull { it.localId == id } }
                                    PracticeSummary(
                                        practiced = played.keys.map { it.page }.distinct().size,
                                        // By passage: a first day can move one up several times (#442), and it counts once.
                                        outcomes = played.entries.groupBy({ it.key.page }, { it.value }).values.toList(),
                                        verses = playedVerses.map { v ->
                                            verseRefsText(v.verses) { bookNameInVersion(v.versionId, it, bookNames) } to v
                                        },
                                        streakDays = streakDays,
                                        onDone = onDone,
                                        onAgain = {
                                            outcomeCodes = emptyList()
                                            retryCodes = emptyList()
                                            pageCodes = null
                                            round++
                                        }
                                    )
                                }
                                is PracticePage.Game -> {
                                    val verse = verses.firstOrNull { it.localId == page.verseLocalId }
                                    if (verse == null) {
                                        // Removed on another device while practicing.
                                        NothingToPractice(onDone)
                                        return@Box
                                    }
                                    val bookName = { bookId: Int -> bookNameInVersion(verse.versionId, bookId, bookNames) }
                                    val roundOf = { g: PracticeGame -> retries["$index:${g.name}"] ?: 0 }
                                    // Past today's done page (#502): it names what the swipe goes on to.
                                    val upNext = when (val next = currentPages.drop(index + 1).firstOrNull { it != PracticePage.DailyDone }) {
                                        is PracticePage.Game -> if (next.bonus) UpNext.Bonus else {
                                            val nextVerse = verses.firstOrNull { it.localId == next.verseLocalId }
                                            UpNext.Verse(nextVerse?.let { v -> verseRefsText(v.verses) { bookNameInVersion(v.versionId, it, bookNames) } })
                                        }
                                        else -> UpNext.Finish
                                    }
                                    // Today's verse plays one game (#502): a pass moves on to the page saying it's done.
                                    val today = index == 0 && currentPages.getOrNull(1) == PracticePage.DailyDone
                                    PracticePassagePage(
                                        verse = verse,
                                        page = page,
                                        mixed = game == null && !today,
                                        learn = learn,
                                        today = today,
                                        pageNumber = currentPages.take(index + 1).count { it is PracticePage.Game },
                                        pageCount = gamePages,
                                        upNext = upNext,
                                        text = textOf(verse),
                                        shownInKjv = verse.versionId in missingVersions,
                                        languageCode = languageCodeOf(verse.versionId, verse.versionId in missingVersions, catalog),
                                        seed = seed + round * 7919 + index * 31,
                                        roundOf = roundOf,
                                        playsOf = { g -> gamePlays[g] ?: 0 },
                                        outcomeOf = { g -> outcomes[PlayKey(index, g, roundOf(g))] },
                                        isFirst = index == 0,
                                        bookName = bookName,
                                        allPassages = verses.filter { it.versionId == verse.versionId }.map { it.passage },
                                        chapterVerses = chapterVerseCount(verse, textByKey),
                                        passageTextOf = { passageText(verse.versionId, it, textByKey) },
                                        onOpenInBible = { onOpenInBible(verse) },
                                        onFinished = { g, passed, lampOk ->
                                            val key = PlayKey(index, g, roundOf(g))
                                            if (outcomes[key] == null) {
                                                val outcome = bibleViewModel.recordMemoryPractice(
                                                    verse.localId, g, passed, firstDay = verse.localId in firstDayIds, lampPlayable = lampOk
                                                )
                                                if (outcome != null) {
                                                    outcomeCodes = outcomeCodes + encodeOutcome(key, outcome)
                                                }
                                            }
                                        },
                                        onTryAgain = { g -> retryCodes = retryCodes + "$index:${g.name}" },
                                        onNextVerse = { scope.launch { pagerState.animateScrollToPage(index + 1) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Keeps a result's "bring into view" inside its own page (#442): a result taller than a landscape
 * game's column, as one asking "Keep going with this verse?" can be, otherwise had the feed scroll
 * on to the next page to show the rest of it. The page's own column still scrolls to it.
 */
private data object KeepPageInPlace : ModifierNodeElement<KeepPageInPlaceNode>() {
    override fun create() = KeepPageInPlaceNode()
    override fun update(node: KeepPageInPlaceNode) = Unit
}

private class KeepPageInPlaceNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsInChild: () -> Rect?) = Unit
}

/** How long the practice summary is on screen before Play's rating card may open over it (#426). */
private const val REVIEW_AFTER_SUMMARY_MS = 1_500L

/** A finished game's result as the page shows it; [memorizedAfter] tells "still memorized" apart. */
internal data class PageOutcome(
    val passed: Boolean,
    val counted: Boolean,
    val levelBefore: Int,
    val levelAfter: Int,
    val newlyMemorized: Boolean,
    val memorizedAfter: Boolean,
    val bonus: Boolean,
    val reviewInDays: Int?,
    val firstDayCapped: Boolean
) {
    val movedUp: Boolean get() = counted && passed && (levelAfter > levelBefore || newlyMemorized)
}

private fun encodePage(page: PracticePage): String = when (page) {
    PracticePage.Summary -> "S"
    PracticePage.DailyDone -> "D"
    is PracticePage.Game -> "G:${page.verseLocalId}:${page.game.name}:${page.bonus}"
}

private fun decodePage(code: String): PracticePage {
    if (code == "S") return PracticePage.Summary
    if (code == "D") return PracticePage.DailyDone
    val (_, id, game, bonus) = code.split(':')
    return PracticePage.Game(id.toLong(), PracticeGame.valueOf(game), bonus.toBoolean())
}

/** What swiping up from a passage leads to, named at the bottom of its page (#416). */
internal sealed interface UpNext {
    /** Another passage; [reference] is null if it was just removed on another device. */
    data class Verse(val reference: String?) : UpNext
    data object Bonus : UpNext
    data object Finish : UpNext
}

/** One play of a game: the feed's [page], the [game] on it, and which [round] ("Try again" starts a new one, #416). */
private data class PlayKey(val page: Int, val game: PracticeGame, val round: Int)

private fun encodeOutcome(key: PlayKey, outcome: PracticeOutcome): String = listOf(
    key.page, key.game.name, key.round, outcome.passed, outcome.counted, outcome.levelBefore, outcome.levelAfter,
    outcome.newlyMemorized, outcome.progress?.status == MemoryStatus.MEMORIZED.name, key.game == PracticeGame.WHICH_REFERENCE,
    outcome.reviewInDays ?: -1, outcome.firstDayCapped
).joinToString(":")

private fun decodeOutcome(code: String): Pair<PlayKey, PageOutcome> {
    val p = code.split(':')
    return PlayKey(p[0].toInt(), PracticeGame.valueOf(p[1]), p[2].toInt()) to PageOutcome(
        passed = p[3].toBoolean(), counted = p[4].toBoolean(), levelBefore = p[5].toInt(), levelAfter = p[6].toInt(),
        newlyMemorized = p[7].toBoolean(), memorizedAfter = p[8].toBoolean(), bonus = p[9].toBoolean(),
        reviewInDays = p.getOrNull(10)?.toIntOrNull()?.takeIf { it >= 0 }, firstDayCapped = p.getOrNull(11).toBoolean()
    )
}

/** The passage's verses, without verse numbers (they'd be words to play with). */
private fun passageText(versionId: String, passage: MemoryPassage, textByKey: Map<VerseTextKey, String>): String {
    val texts = (passage.verseStart..passage.verseEnd).map {
        textByKey[VerseTextKey(versionId, VerseLocationDto(passage.bookId, passage.chapter, it))].orEmpty()
    }
    return if (texts.any { it.isBlank() }) "" else texts.joinToString(" ") { it.trim() }
}

/** How many verses the passage's chapter has, as far as the loaded text shows. */
private fun chapterVerseCount(verse: MemoryVerse, textByKey: Map<VerseTextKey, String>): Int =
    textByKey.keys.filter {
        it.versionId == verse.versionId && it.location.bookId == verse.bookId && it.location.chapter == verse.chapter
    }.maxOfOrNull { it.location.verse } ?: verse.verseEnd

/** The passage's language (ISO 639-3) for reading aloud: KJV's when it's shown in KJV (#78). */
internal fun languageCodeOf(versionId: String, shownInKjv: Boolean, catalog: List<BibleTranslation>): String? = when {
    shownInKjv || versionId == DEFAULT_VERSION.id -> "eng"
    else -> LicensedBibles.languageCode(versionId) ?: catalog.firstOrNull { it.id == versionId }?.languageCode
}

@Composable
private fun NothingToPractice(onDone: () -> Unit, textMissing: Boolean = false) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(if (textMissing) R.string.practice_text_unavailable else R.string.practice_nothing),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onDone) { Text(stringResource(R.string.practice_done)) }
    }
}

/**
 * One passage of the feed (#416): its header (where it is in the feed, the reference, the level),
 * then its games side by side, easiest first, with tabs naming them. It opens on [page]'s game;
 * a passed game moves on by itself after a moment ([nextGameAfterPass]): in Mixed to the
 * passage's next game, otherwise to the next passage. A bonus round, or a practice of "Which
 * reference?" alone, is a single game with no tabs. A passage never practiced, or one in "Learn
 * this verse", opens on "Read and listen" ([showsIntroduction], #479): not a game, so it has no
 * tab and no result, and Continue or Skip leads to the games.
 *
 * Portrait keeps the header above the tabs, since it's the same for every game; a landscape
 * phone has no height for that, so each game shows it on its left side instead.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PracticePassagePage(
    verse: MemoryVerse,
    page: PracticePage.Game,
    mixed: Boolean,
    learn: Boolean,
    today: Boolean,
    pageNumber: Int,
    pageCount: Int,
    upNext: UpNext,
    text: String,
    shownInKjv: Boolean,
    languageCode: String?,
    seed: Int,
    roundOf: (PracticeGame) -> Int,
    playsOf: (PracticeGame) -> Int,
    outcomeOf: (PracticeGame) -> PageOutcome?,
    isFirst: Boolean,
    bookName: (Int) -> String,
    allPassages: List<MemoryPassage>,
    chapterVerses: Int,
    passageTextOf: (MemoryPassage) -> String,
    onOpenInBible: () -> Unit,
    onFinished: (game: PracticeGame, passed: Boolean, lampPlayable: Boolean) -> Unit,
    onTryAgain: (PracticeGame) -> Unit,
    onNextVerse: () -> Unit
) {
    // Lamp needs letter keys: a Chinese or Korean passage plays Unscramble in its place (#478).
    val lampOk = remember(text, languageCode) { lampPlayable(practiceWords(text), languageCode) }
    val ladder = remember(lampOk) { practiceLadder(lampOk) }
    val pageGame = playableGame(page.game, lampOk)
    val games = if (pageGame in ladder) ladder else listOf(pageGame)
    val gamePager = rememberPagerState(initialPage = games.indexOf(pageGame)) { games.size }
    val scope = rememberCoroutineScope()
    val compact = isCompactHeight()
    val reference = verseRefsText(verse.verses, bookName)
    val goToGame = { g: PracticeGame -> scope.launch { gamePager.animateScrollToPage(games.indexOf(g)) }; Unit }
    val moveOn = { g: PracticeGame -> nextGameAfterPass(g, mixed, ladder)?.let(goToGame) ?: onNextVerse() }
    // Decided when the page first opens: its first game moves a new passage on, and the
    // introduction mustn't come back with it, or after a turn of the phone.
    var inIntro by rememberSaveable { mutableStateOf(showsIntroduction(verse, page.game, learn)) }

    // The game just passed, to move on from after a moment. Not saved: coming back to a played
    // game, or turning the phone, mustn't move on again.
    var justPassed by remember { mutableStateOf<PracticeGame?>(null) }
    // How far along the wait is, 0..1, shown as a bar in the result so moving on isn't a surprise.
    val moveOnProgress = remember { Animatable(0f) }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(justPassed) {
        moveOnProgress.snapTo(0f)
        val passed = justPassed ?: return@LaunchedEffect
        // Android's recommended time for a screen with buttons: longer when the user has set
        // "Time to take action", and never while TalkBack is on (Long.MAX_VALUE), which needs
        // the time to read the result out. Longer when it asks "Keep going with this verse?"
        // (#442), to leave time to answer.
        val baseWait = if (nextGameAfterPass(passed, mixed, ladder) != null) KEEP_GOING_DELAY_MS else MOVE_ON_DELAY_MS
        val wait = accessibility?.calculateRecommendedTimeoutMillis(
            baseWait, containsIcons = true, containsText = true, containsControls = true
        ) ?: baseWait
        if (wait == Long.MAX_VALUE) {
            justPassed = null
            return@LaunchedEffect
        }
        moveOnProgress.animateTo(1f, tween(wait.toInt(), easing = LinearEasing))
        justPassed = null
        // Not if they've swiped to another game meanwhile.
        if (games[gamePager.currentPage] == passed) moveOn(passed)
    }

    val gameLabel = when {
        inIntro -> stringResource(R.string.practice_game_read)
        page.bonus -> stringResource(R.string.practice_bonus)
        games.size == 1 -> stringResource(gameNameRes(pageGame))
        else -> null
    }
    // The game whose "How to play" sheet is open (#476). Opening it stops a pass from moving on
    // by itself, so the game is still there, as it was, when the sheet closes.
    var helpGame by rememberSaveable { mutableStateOf<PracticeGame?>(null) }
    helpGame?.let { g ->
        HowToPlaySheet(game = g, gameName = stringResource(gameNameRes(g)), onDismiss = { helpGame = null })
    }
    // The header with the `?` for [game]: in portrait the one open in the tabs, in landscape each
    // game's own, since each shows the header itself. Null for the introduction, which isn't a
    // game and has nothing to explain.
    val headerFor = { game: PracticeGame? ->
        val header: @Composable ColumnScope.() -> Unit = {
            PracticeHeader(
                verse = verse,
                reference = if (page.game == PracticeGame.WHICH_REFERENCE) null else reference,
                gameLabel = gameLabel,
                today = today,
                pageNumber = pageNumber,
                pageCount = pageCount,
                gameName = stringResource(game?.let(::gameNameRes) ?: R.string.practice_game_read),
                onOpenInBible = onOpenInBible,
                onHowToPlay = game?.let { { justPassed = null; helpGame = it } }
            )
            if (shownInKjv) ShownInKjvLabel()
        }
        header
    }
    // The verse's reading size, from the whole passage's length, so it doesn't change size as a
    // game fills it in.
    CompositionLocalProvider(LocalVerseSize provides verseSizeFor(text.length, compact)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!compact) {
                Column(
                    modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    content = headerFor(if (inIntro) null else games[gamePager.currentPage])
                )
            }
            val tabs: @Composable (Modifier) -> Unit = { tabsModifier ->
                GameTabs(
                    games = games,
                    selected = gamePager.currentPage,
                    passed = { outcomeOf(it)?.passed == true },
                    onSelect = goToGame,
                    modifier = tabsModifier
                )
            }
            when {
                // In landscape only ~110 dp is left above the keyboard while typing (#228).
                compact && WindowInsets.isImeVisible -> Unit
                // No height to spare for the bottom bar: "up next" is an arrow at the tabs' end.
                compact -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (games.size > 1 && !inIntro) tabs(Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                    IconButton(onClick = onNextVerse) {
                        Icon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = upNextLabel(upNext),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                games.size > 1 && !inIntro -> tabs(Modifier)
            }
            if (inIntro) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    ReadAndListen(
                        words = remember(text) { practiceWords(text) },
                        text = text,
                        languageCode = languageCode,
                        // The ESV is never spoken (#377); a verse shown in the KJV instead may be.
                        speechAllowed = shownInKjv || LicensedBibles.allowsSpeech(verse.versionId),
                        header = if (compact) headerFor(null) else ({}),
                        onContinue = { inIntro = false }
                    )
                }
            } else HorizontalPager(
                state = gamePager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                key = { games[it].name }
            ) { i ->
                PagerPage(gamePager, i) {
                    val game = games[i]
                    val round = roundOf(game)
                    val outcome = outcomeOf(game)
                    // A new round is a new game: its taps and its gaps start over.
                    key(round) {
                        PracticeGamePage(
                            verse = verse,
                            game = game,
                            keepGoing = outcome?.passed == true && nextGameAfterPass(game, mixed, ladder) != null,
                            text = text,
                            reference = reference,
                            languageCode = languageCode,
                            seed = seed + game.ordinal * 13 + round * 101,
                            outcome = outcome,
                            header = if (compact) headerFor(game) else null,
                            // Saved with the page, so the hint doesn't vanish the moment this play is counted.
                            showHint = rememberSaveable { showsGameHint(playsOf(game)) },
                            // Up and down are named by the bar below; sideways is said once, on the first passage.
                            swipeHint = if (isFirst && games.size > 1) stringResource(R.string.practice_swipe_hint_games) else null,
                            moveOnProgress = if (justPassed == game) moveOnProgress.value else null,
                            allPassages = allPassages,
                            chapterVerses = chapterVerses,
                            passageTextOf = passageTextOf,
                            bookName = bookName,
                            onFinished = { passed ->
                                if (outcome == null) {
                                    onFinished(game, passed, lampOk)
                                    if (passed && movesOnAfterPass(game)) justPassed = game
                                }
                            },
                            resultActions = {
                                val nextGame = nextGameAfterPass(game, mixed, ladder)
                                if (outcome?.passed == false && game != PracticeGame.WHICH_REFERENCE) {
                                    TextButton(onClick = onNextVerse) { Text(stringResource(R.string.practice_next)) }
                                    Button(onClick = { onTryAgain(game) }) { Text(stringResource(R.string.practice_try_again)) }
                                } else if (outcome?.passed == true && nextGame != null) {
                                    // "Keep going with this verse?" (#442), asked above these by the result.
                                    TextButton(onClick = { justPassed = null; onNextVerse() }) { Text(stringResource(R.string.practice_next_verse)) }
                                    // The arrow points the way the next game comes from: the next tab along.
                                    Button(onClick = { justPassed = null; goToGame(nextGame) }) {
                                        Text(stringResource(R.string.practice_next_game))
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.padding(start = Spacing.sm).size(18.dp)
                                        )
                                    }
                                } else {
                                    Button(onClick = { justPassed = null; onNextVerse() }) { Text(stringResource(R.string.practice_next)) }
                                }
                            }
                        )
                    }
                }
            }
            // Not while typing: it would sit behind the keyboard, and the game's own keyboard
            // padding would then count its height twice, pushing Check out of sight.
            if (!compact && !WindowInsets.isImeVisible) UpNextBar(upNext, onNextVerse)
        }
    }
}

/**
 * The bottom of every passage in portrait (#416): what swiping up leads to, with an arrow the way to swipe,
 * so the feed's direction is always on screen rather than learned once from a hint. A tap does
 * the same as the swipe, for anyone who can't or doesn't want to swipe.
 */
@Composable
private fun UpNextBar(upNext: UpNext, onNext: () -> Unit) {
    val label = upNextLabel(upNext)
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = label, onClick = onNext)
                .heightIn(min = 48.dp)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Two lines, so a long translation keeps the reference, the part worth reading.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

@Composable
private fun upNextLabel(upNext: UpNext): String = when (upNext) {
    is UpNext.Verse -> upNext.reference?.let { stringResource(R.string.practice_up_next_verse, it) }
        ?: stringResource(R.string.practice_up_next_verse_plain)
    UpNext.Bonus -> stringResource(R.string.practice_up_next_bonus)
    UpNext.Finish -> stringResource(R.string.practice_up_next_finish)
}

/** How long a new result waits, once the keyboard is down, for the page to settle before scrolling into view. */
private const val RESULT_SCROLL_DELAY_MS = 150L

/** How long a passed game's result shows before moving on (#416), before accessibility settings. */
private const val MOVE_ON_DELAY_MS = 1600L

/** The same, when the result asks "Keep going with this verse?" first (#442). */
private const val KEEP_GOING_DELAY_MS = 4000L

/**
 * The passage's games as tabs (#416), the pattern for pages that swipe sideways: the open one
 * underlined, a check on the ones passed. Scrollable, since some names are long in translation.
 */
@Composable
private fun GameTabs(
    games: List<PracticeGame>,
    selected: Int,
    passed: (PracticeGame) -> Boolean,
    onSelect: (PracticeGame) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    SecondaryScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier,
        containerColor = colors.background,
        contentColor = colors.primary,
        edgePadding = Spacing.lg,
        divider = { HorizontalDivider(color = colors.outlineVariant) }
    ) {
        games.forEachIndexed { i, game ->
            Tab(
                selected = i == selected,
                onClick = { onSelect(game) },
                selectedContentColor = colors.primary,
                unselectedContentColor = colors.onSurfaceVariant,
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        if (passed(game)) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = stringResource(R.string.practice_game_passed),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(stringResource(gameNameRes(game)), maxLines = 1)
                    }
                }
            )
        }
    }
}

/**
 * One game of a passage. [header] is the passage's header when the game shows it itself
 * (landscape), and [resultActions] the buttons under its result once it's played.
 */
@Composable
private fun PracticeGamePage(
    verse: MemoryVerse,
    game: PracticeGame,
    keepGoing: Boolean,
    text: String,
    reference: String,
    languageCode: String?,
    seed: Int,
    outcome: PageOutcome?,
    header: (@Composable ColumnScope.() -> Unit)?,
    showHint: Boolean,
    swipeHint: String?,
    moveOnProgress: Float?,
    allPassages: List<MemoryPassage>,
    chapterVerses: Int,
    passageTextOf: (MemoryPassage) -> String,
    bookName: (Int) -> String,
    onFinished: (Boolean) -> Unit,
    resultActions: @Composable RowScope.() -> Unit
) {
    val words = remember(text) { practiceWords(text) }
    val view = LocalView.current
    val finish = { passed: Boolean ->
        if (passed) view.confirmHaptic() else view.rejectHaptic()
        onFinished(passed)
    }
    val pageHeader: @Composable ColumnScope.() -> Unit = header ?: {}
    val result: @Composable ColumnScope.() -> Unit = {
        if (outcome != null) {
            PracticeResult(outcome, moveOnProgress, keepGoing, resultActions)
        }
        if (swipeHint != null) {
            Text(
                text = swipeHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
    val finished = outcome != null
    CompositionLocalProvider(LocalGameHint provides if (showHint) gameHelp(game).hint else null) {
        when (game) {
            PracticeGame.FILL_THE_GAPS -> FillTheGaps(words, seed, finished, pageHeader, result, finish)
            PracticeGame.PUT_IN_ORDER -> PutInOrder(words, seed, finished, pageHeader, result, finish)
            PracticeGame.UNSCRAMBLE -> Unscramble(words, seed, finished, pageHeader, result, finish)
            PracticeGame.LAMP -> Lamp(words, languageCode, hideAll = false, seed, finished, pageHeader, result, finish)
            PracticeGame.LAMP_ALL -> Lamp(words, languageCode, hideAll = true, seed, finished, pageHeader, result, finish)
            PracticeGame.TYPE_FROM_MEMORY -> TypeFromMemory(words, finished, pageHeader, result, finish)
            PracticeGame.WHICH_REFERENCE -> WhichReference(
                verse = verse,
                reference = reference,
                text = text,
                seed = seed,
                finished = finished,
                allPassages = allPassages,
                chapterVerses = chapterVerses,
                passageTextOf = passageTextOf,
                bookName = bookName,
                header = pageHeader,
                result = result,
                onFinished = finish
            )
        }
    }
}

/**
 * The game's frame. [verse] is the passage as the game shows it, [controls] what's tapped or
 * typed. [typing] marks the game with a text field, whose left side steps aside in landscape
 * while the keyboard is up.
 *
 * Portrait puts the verse at the top and the controls and result at the bottom, within thumb
 * reach, as quiz apps do (#416): the space between them is what's left over, and both stay put
 * as the game goes on (controls shrink downwards, the verse grows downwards). When it all doesn't
 * fit (a long passage, many phrases), the page scrolls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticePageLayout(
    header: @Composable ColumnScope.() -> Unit,
    verse: @Composable ColumnScope.() -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    typing: Boolean = false
) {
    val compact = isCompactHeight()
    if (compact) {
        val hideVerse = typing && WindowInsets.isImeVisible
        Row(
            modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(if (hideVerse) 0.dp else Spacing.xl)
        ) {
            // Narrowed to nothing rather than left out, so the text field next to it keeps its
            // place in the composition, and its focus, when the keyboard opens.
            Column(
                modifier = (if (hideVerse) Modifier.width(0.dp) else Modifier.weight(1f))
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                if (!hideVerse) {
                    header()
                    verse()
                }
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                controls()
                result()
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            // At least the page's height, so SpaceBetween can push the controls to the bottom;
            // taller when the content is, and then it scrolls.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    header()
                    verse()
                }
                Column(
                    modifier = Modifier.padding(top = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    controls()
                    result()
                }
            }
        }
    }
}

@Composable
private fun PracticeHeader(
    verse: MemoryVerse,
    reference: String?,
    gameLabel: String?,
    today: Boolean,
    pageNumber: Int,
    pageCount: Int,
    gameName: String,
    onOpenInBible: () -> Unit,
    onHowToPlay: (() -> Unit)?
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                // "Today's verse" in place of "1 of 6" on the daily verse (#502).
                text = (if (today) stringResource(R.string.practice_daily_header) else stringResource(R.string.practice_page_of, pageNumber, pageCount)) +
                    (gameLabel?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (reference != null) {
                Text(
                    text = reference,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
            }
            LevelDots(verse)
        }
        // Not on "Which reference?", which would give the answer away.
        if (reference != null) {
            IconButton(onClick = onOpenInBible) {
                Icon(Icons.Outlined.AutoStories, contentDescription = stringResource(R.string.practice_read_in_bible))
            }
        }
        // On every game, at the row's end (#476).
        if (onHowToPlay != null) {
            IconButton(onClick = onHowToPlay) {
                Icon(
                    Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = stringResource(R.string.practice_how_to_play, gameName)
                )
            }
        }
    }
}

/** One dot per level, filled up to the passage's; all filled once Memorized. */
@Composable
private fun LevelDots(verse: MemoryVerse) {
    val filled = if (verse.status == MemoryStatus.MEMORIZED) MAX_MEMORY_LEVEL else verse.level.coerceIn(0, MAX_MEMORY_LEVEL)
    val label = if (verse.status == MemoryStatus.MEMORIZED) stringResource(R.string.memorize_status_memorized)
    else stringResource(R.string.practice_level, filled, MAX_MEMORY_LEVEL)
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label }
    ) {
        repeat(MAX_MEMORY_LEVEL) { i ->
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .then(if (i < filled) Modifier.background(colors.primary) else Modifier.border(1.dp, colors.outline, CircleShape))
            )
        }
        if (verse.status == MemoryStatus.MEMORIZED) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                modifier = Modifier.padding(start = Spacing.xs)
            )
        }
    }
}

@StringRes
private fun gameNameRes(game: PracticeGame): Int = when (game) {
    PracticeGame.FILL_THE_GAPS -> R.string.practice_game_gaps
    PracticeGame.PUT_IN_ORDER -> R.string.practice_game_order
    PracticeGame.UNSCRAMBLE -> R.string.practice_game_unscramble
    PracticeGame.LAMP -> R.string.practice_game_lamp
    PracticeGame.LAMP_ALL -> R.string.practice_game_lamp_all
    PracticeGame.TYPE_FROM_MEMORY -> R.string.practice_game_type
    PracticeGame.WHICH_REFERENCE -> R.string.practice_game_reference
}

@StringRes
internal fun gameHintRes(game: PracticeGame): Int = when (game) {
    PracticeGame.FILL_THE_GAPS -> R.string.practice_game_gaps_hint
    PracticeGame.PUT_IN_ORDER -> R.string.practice_game_order_hint
    PracticeGame.UNSCRAMBLE -> R.string.practice_game_unscramble_hint
    PracticeGame.LAMP -> R.string.practice_game_lamp_hint
    PracticeGame.LAMP_ALL -> R.string.practice_game_lamp_all_hint
    PracticeGame.TYPE_FROM_MEMORY -> R.string.practice_game_type_hint
    PracticeGame.WHICH_REFERENCE -> R.string.practice_game_reference_hint
}

internal fun practiceGameName(game: PracticeGame): Int = gameNameRes(game)

/** How large a game shows its passage (#416): as large as it comfortably fits, by its length. */
internal enum class VerseSize { LARGE, MEDIUM, SMALL }

/** Up to about four lines at the largest size on a phone held upright. */
internal const val SHORT_PASSAGE_CHARS = 140

/** Up to about ten lines at the middle size. */
internal const val MEDIUM_PASSAGE_CHARS = 320

/**
 * The size for a passage of [length] characters. A landscape phone ([compactHeight]) has half
 * the width for the verse and little height, so it stays a step smaller.
 */
internal fun verseSizeFor(length: Int, compactHeight: Boolean): VerseSize = when {
    length <= SHORT_PASSAGE_CHARS -> if (compactHeight) VerseSize.MEDIUM else VerseSize.LARGE
    length <= MEDIUM_PASSAGE_CHARS && !compactHeight -> VerseSize.MEDIUM
    else -> VerseSize.SMALL
}

private val LocalVerseSize = staticCompositionLocalOf { VerseSize.SMALL }

/** The passage in the reading face, as the reader shows Scripture, at the passage's [VerseSize]. */
@Composable
private fun VerseText(text: AnnotatedString, modifier: Modifier = Modifier) {
    val typography = MaterialTheme.typography
    val style = when (LocalVerseSize.current) {
        VerseSize.LARGE -> typography.headlineMedium
        VerseSize.MEDIUM -> typography.headlineSmall
        VerseSize.SMALL -> typography.titleLarge
    }
    Text(
        text = text,
        style = style.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        modifier = modifier
    )
}

@Composable
private fun VerseText(text: String) = VerseText(AnnotatedString(text))

/**
 * The game's one-line hint (#476), or null once it's been played [GAME_HINT_PLAYS] times: then
 * its "How to play" button is enough.
 */
private val LocalGameHint = staticCompositionLocalOf<Int?> { null }

/** The game's one-line hint while it's new, above its controls (#476). Never in landscape, which has no room for it. */
@Composable
private fun GameHint() {
    val hint = LocalGameHint.current
    if (hint != null && !isCompactHeight()) Instructions(hint)
}

@Composable
private fun Instructions(@StringRes res: Int) {
    Text(
        text = stringResource(res),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Said out loud by TalkBack when it changes ("Not that one"), and shown under the verse. */
@Composable
private fun Feedback(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/** A blank's stand-in: as wide as the word, roughly, without giving its length away exactly. */
private fun blankFor(word: PracticeWord): String = if (word.isCharacter) "＿" else "_".repeat(word.core.length.coerceIn(3, 8))

// ---- Read and listen, the introduction (#479) ----

/**
 * A new passage's introduction (#479): the verse to read, or hear with Listen, before its first
 * game. Not a game: nothing is checked or counted. Continue, once it's read, and Skip, for a verse
 * already known, both lead to the games. Without [speechAllowed] (the ESV, #377) there's no Listen,
 * and a line says why.
 */
@Composable
private fun ReadAndListen(
    words: List<PracticeWord>,
    text: String,
    languageCode: String?,
    speechAllowed: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    onContinue: () -> Unit
) {
    // No text-to-speech engine is even started for a verse that may not be spoken.
    val speaker = rememberVerseSpeaker(languageCode.takeIf { speechAllowed })
    PracticePageLayout(
        header = header,
        verse = { VerseText(words.joinWords()) },
        controls = {
            Instructions(if (speechAllowed) R.string.practice_read_instructions else R.string.practice_read_no_speech)
            if (speaker?.available == true) {
                OutlinedButton(onClick = { if (speaker.speaking) speaker.stop() else speaker.speak(text) }) {
                    Icon(
                        if (speaker.speaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.padding(end = Spacing.sm)
                    )
                    Text(stringResource(if (speaker.speaking) R.string.practice_stop else R.string.practice_listen))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { speaker?.stop(); onContinue() }) {
                    Text(stringResource(R.string.practice_intro_skip))
                }
                Button(onClick = { speaker?.stop(); onContinue() }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.practice_intro_continue))
                }
            }
        },
        result = {}
    )
}

/**
 * Android's own text-to-speech (#363), free and on the device: only a voice that needs no
 * network is used, so the verse never leaves the phone. Null while there's no language to read
 * in; [VerseSpeaker.available] stays false when the phone has no such voice, and the Listen
 * button doesn't show.
 */
@Composable
private fun rememberVerseSpeaker(languageCode: String?): VerseSpeaker? {
    val context = LocalContext.current
    val locale = remember(languageCode) { ttsLocaleFor(languageCode) } ?: return null
    val speaker = remember(locale) { VerseSpeaker(context, locale) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    return speaker
}

@Stable
private class VerseSpeaker(context: Context, private val locale: Locale) {
    var available by mutableStateOf(false)
        private set
    var speaking by mutableStateOf(false)
        private set
    private var shutDown = false

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS && !shutDown) setUp()
    }

    private fun setUp() {
        val voice = runCatching { tts.voices }.getOrNull().orEmpty()
            .filter { v: Voice ->
                v.locale.language == locale.language && !v.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features
            }
            .sortedWith(compareByDescending<Voice> { it.locale.country == locale.country }.thenByDescending { it.quality })
            .firstOrNull() ?: return
        if (tts.setVoice(voice) != TextToSpeech.SUCCESS) return
        tts.setSpeechRate(0.9f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { speaking = true }
            override fun onDone(utteranceId: String?) { speaking = false }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { speaking = false }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { speaking = false }
        })
        available = true
    }

    fun speak(text: String) {
        if (!available) return
        speaking = true
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    fun stop() {
        if (available) tts.stop()
        speaking = false
    }

    fun shutdown() {
        shutDown = true
        tts.stop()
        tts.shutdown()
    }

    private companion object {
        const val UTTERANCE_ID = "memorize_verse"
    }
}

/** A catalog language code (ISO 639-3, like "spa") as a Locale for text-to-speech. */
internal fun ttsLocaleFor(languageCode: String?): Locale? = localeForLanguageCode(languageCode)

// ---- 1. Fill the gaps (level 0) ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillTheGaps(
    words: List<PracticeWord>,
    seed: Int,
    finished: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    val gaps = remember(words, seed) { pickGaps(words, Random(seed)) }
    val bank = remember(words, gaps, seed) { wordBank(words, gaps, Random(seed + 1)) }
    var filled by rememberSaveable { mutableIntStateOf(0) }
    var firstTryRight by rememberSaveable { mutableIntStateOf(0) }
    var missedCurrent by rememberSaveable { mutableStateOf(false) }
    var used by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var wrongTap by remember { mutableStateOf<Pair<Int, Int>?>(null) } // bank position, count
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val blank = stringResource(R.string.practice_gap_blank)
    val notThatOne = stringResource(R.string.practice_not_that_one)
    val done = finished || filled >= gaps.size

    val shown = remember(words, gaps, filled, done, colors) {
        buildAnnotatedString {
            words.forEachIndexed { i, word ->
                if (i > 0 && word.spaceBefore) append(' ')
                val gap = gaps.indexOf(i)
                when {
                    gap < 0 || done -> if (gap >= 0) {
                        append(word.leading)
                        withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) { append(word.core) }
                        append(word.trailing)
                    } else append(word.text)
                    gap < filled -> {
                        append(word.leading)
                        withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) { append(word.core) }
                        append(word.trailing)
                    }
                    gap == filled -> {
                        append(word.leading)
                        withStyle(SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer)) { append(blankFor(word)) }
                        append(word.trailing)
                    }
                    else -> append(word.leading + blankFor(word) + word.trailing)
                }
            }
        }
    }
    val spoken = remember(words, gaps, filled, done, blank) {
        words.indices.joinToString(" ") { i ->
            val gap = gaps.indexOf(i)
            if (gap >= 0 && !done && gap >= filled) blank else words[i].text
        }
    }
    PracticePageLayout(
        header = header,
        verse = {
            VerseText(shown, Modifier.semantics { contentDescription = spoken })
            if (!done && wrongTap != null) Feedback(notThatOne)
        },
        controls = {
            if (!done) {
                GameHint()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    bank.forEachIndexed { position, wordIndex ->
                        if (position in used) return@forEachIndexed
                        val shake = wrongTap?.takeIf { it.first == position }?.second ?: 0
                        AssistChip(
                            onClick = {
                                val expected = words[gaps[filled]].key
                                if (words[wordIndex].key == expected) {
                                    used = used + position
                                    val right = if (missedCurrent) firstTryRight else firstTryRight + 1
                                    firstTryRight = right
                                    missedCurrent = false
                                    wrongTap = null
                                    filled++
                                    if (filled >= gaps.size) onFinished(tapGamePassed(right, gaps.size))
                                    else view.tickHaptic()
                                } else {
                                    missedCurrent = true
                                    wrongTap = position to ((wrongTap?.second ?: 0) + 1)
                                    view.rejectHaptic()
                                }
                            },
                            label = { Text(words[wordIndex].core, style = MaterialTheme.typography.titleMedium) },
                            modifier = Modifier.shakeOn(shake)
                        )
                    }
                }
            }
        },
        result = result
    )
}

// ---- 2. Put it in order (level 1) ----

@Composable
private fun PutInOrder(
    words: List<PracticeWord>,
    seed: Int,
    finished: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    val phrases = remember(words) { splitPhrases(words) }
    val phraseText = remember(words, phrases) { phrases.map { words.subList(it.first, it.last + 1).joinWords() } }
    val phraseKey = remember(words, phrases) { phrases.map { r -> words.subList(r.first, r.last + 1).joinToString("") { it.key } } }
    val order = remember(phrases, seed) { shuffledOrder(phrases.size, Random(seed)) }
    var placed by rememberSaveable { mutableIntStateOf(0) }
    var firstTryRight by rememberSaveable { mutableIntStateOf(0) }
    var missedCurrent by rememberSaveable { mutableStateOf(false) }
    var used by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var wrongTap by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val view = LocalView.current
    val notThatOne = stringResource(R.string.practice_not_that_one)
    val done = finished || placed >= phrases.size

    PracticePageLayout(
        header = header,
        verse = {
            if (done) {
                VerseText(words.joinWords())
            } else {
                val soFar = phraseText.take(placed).joinToString(if (words.any { it.spaceBefore }) " " else "")
                VerseText(if (soFar.isEmpty()) "…" else "$soFar …")
                if (wrongTap != null) Feedback(notThatOne)
            }
        },
        controls = {
            if (!done) {
                GameHint()
                order.forEachIndexed { position, phrase ->
                    if (position in used) return@forEachIndexed
                    val shake = wrongTap?.takeIf { it.first == position }?.second ?: 0
                    OutlinedButton(
                        onClick = {
                            // Two phrases can read the same ("Holy, holy,"): either one is right.
                            if (phraseKey[phrase] == phraseKey[placed]) {
                                used = used + position
                                val right = if (missedCurrent) firstTryRight else firstTryRight + 1
                                firstTryRight = right
                                missedCurrent = false
                                wrongTap = null
                                placed++
                                if (placed >= phrases.size) onFinished(tapGamePassed(right, phrases.size))
                                else view.tickHaptic()
                            } else {
                                missedCurrent = true
                                wrongTap = position to ((wrongTap?.second ?: 0) + 1)
                                view.rejectHaptic()
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().shakeOn(shake)
                    ) {
                        Text(
                            text = phraseText[phrase],
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        result = result
    )
}

// ---- 3. Unscramble (level 2, #477) ----

/**
 * About half the words are hidden, the longest first, and rebuilt one at a time, in reading
 * order, from their own letters shuffled into tiles. A right tile fills the next slot; a wrong one
 * shakes and stays, and that word no longer counts as right the first time. Repeated letters: any
 * tile with the right letter will do. Korean shuffles a word's syllables; Chinese, which has no
 * spaces, shuffles the characters of short stretches between its punctuation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Unscramble(
    words: List<PracticeWord>,
    seed: Int,
    finished: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    val targets = remember(words, seed) { pickScrambleTargets(words, Random(seed + 2)) }
    val targetOf = remember(targets) { targets.flatMapIndexed { t, target -> target.words.map { it to t } }.toMap() }
    var current by rememberSaveable { mutableIntStateOf(0) }
    var placed by rememberSaveable { mutableIntStateOf(0) }
    var used by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var firstTryRight by rememberSaveable { mutableIntStateOf(0) }
    var missedCurrent by rememberSaveable { mutableStateOf(false) }
    var missed by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var wrongTap by remember { mutableStateOf<Pair<Int, Int>?>(null) } // tile position, count
    var solved by remember { mutableStateOf<Int?>(null) } // the word just solved, glowing
    val glow = remember { Animatable(0f) }
    val animate = rememberAnimationsEnabled()
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val blank = stringResource(R.string.practice_gap_blank)
    val missedMark = stringResource(R.string.practice_mark_missed)
    val notThatOne = stringResource(R.string.practice_not_that_one)
    val done = finished || current >= targets.size
    val target = targets.getOrNull(current)?.takeIf { !done }
    val tiles = remember(target, seed, current) { target?.let { scrambledTiles(it, Random(seed * 31 + current)) }.orEmpty() }
    // Letters shown in the current word's slots: the ones placed, and any apostrophe or hyphen.
    val shownLetters = remember(target, placed) {
        target?.let { t -> t.fixed + t.tilePositions.take(placed) }.orEmpty()
    }

    // A passage with nothing to unscramble (a word or two of one letter) has nothing to fail.
    LaunchedEffect(targets) { if (targets.isEmpty() && !finished) onFinished(true) }
    LaunchedEffect(solved) {
        if (solved == null) return@LaunchedEffect
        if (animate) {
            glow.snapTo(1f)
            glow.animateTo(0f, tween(900))
        } else glow.snapTo(0f)
    }

    val glowing = glow.value
    val shown = remember(words, targets, current, placed, done, missed, solved, glowing, colors) {
        buildAnnotatedString {
            words.forEachIndexed { i, word ->
                if (i > 0 && word.spaceBefore) append(' ')
                val t = targetOf[i]
                when {
                    t == null -> append(word.text)
                    done -> {
                        append(word.leading)
                        val style = if (t in missed) SpanStyle(color = colors.error, fontWeight = FontWeight.Bold)
                        else SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)
                        withStyle(style) { append(word.core) }
                        append(word.trailing)
                    }
                    t < current -> {
                        append(word.leading)
                        val style = if (t == solved && glowing > 0f) {
                            SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer.copy(alpha = glowing), fontWeight = FontWeight.SemiBold)
                        } else SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)
                        withStyle(style) { append(word.core) }
                        append(word.trailing)
                    }
                    t == current -> {
                        // A Chinese stretch is several words: its slots are drawn once, at its first.
                        val stretch = targets[t]
                        if (i == stretch.words.first) append(word.leading)
                        if (i == stretch.words.first) {
                            withStyle(SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer)) {
                                stretch.letters.forEachIndexed { k, letter ->
                                    append(if (k in shownLetters) letter else if (word.isCharacter) "＿" else "_")
                                }
                            }
                        }
                        if (i == stretch.words.last) append(word.trailing)
                    }
                    else -> append(word.leading + blankFor(word) + word.trailing)
                }
            }
        }
    }
    val spoken = remember(words, targets, current, done, missed, blank, missedMark) {
        words.indices.joinToString(" ") { i ->
            val t = targetOf[i]
            when {
                t == null -> words[i].text
                done -> if (t in missed) "${words[i].text} ($missedMark)" else words[i].text
                t < current -> words[i].text
                else -> blank
            }
        }
    }
    val solvedAnnouncement = solved?.let { t ->
        stringResource(R.string.practice_unscramble_solved, words.subList(targets[t].words.first, targets[t].words.last + 1).joinWords { it.core })
    }

    PracticePageLayout(
        header = header,
        verse = {
            VerseText(shown, Modifier.semantics { contentDescription = spoken })
            if (done) {
                if (missed.isNotEmpty()) Instructions(R.string.practice_unscramble_legend)
            } else if (wrongTap != null) {
                Feedback(notThatOne)
            } else if (solvedAnnouncement != null) {
                Text(
                    text = solvedAnnouncement,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        },
        controls = {
            if (target != null) {
                GameHint()
                // One slot per letter, underlined; a long word wraps onto a second row.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    target.letters.forEachIndexed { k, letter ->
                        val filled = k in shownLetters
                        val description = stringResource(
                            R.string.practice_unscramble_slot, k + 1, target.letters.size, if (filled) letter else blank
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(36.dp).semantics(mergeDescendants = true) { contentDescription = description }
                        ) {
                            Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.BottomCenter) {
                                // Keyed by the word, so a new word's slots start empty instead of fading out.
                                key(current) { SlotLetter(letter, filled, animate) }
                            }
                            Box(Modifier.fillMaxWidth().height(2.dp).background(colors.primary))
                        }
                    }
                }
                // The tiles, shuffled; a right one leaves for its slot, a wrong one shakes.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)
                ) {
                    tiles.forEachIndexed { position, letterIndex ->
                        if (position in used) return@forEachIndexed
                        val letter = target.letters[letterIndex]
                        val shake = wrongTap?.takeIf { it.first == position }?.second ?: 0
                        Surface(
                            onClick = {
                                if (isNextTile(target, placed, letter)) {
                                    used = used + position
                                    wrongTap = null
                                    placed++
                                    if (placed >= target.tilePositions.size) {
                                        val right = if (missedCurrent) firstTryRight else firstTryRight + 1
                                        firstTryRight = right
                                        if (missedCurrent) missed = missed + current
                                        missedCurrent = false
                                        solved = current
                                        used = emptyList()
                                        placed = 0
                                        current++
                                        if (current >= targets.size) onFinished(tapGamePassed(right, targets.size))
                                        else view.tickHaptic()
                                    } else view.tickHaptic()
                                } else {
                                    missedCurrent = true
                                    wrongTap = position to ((wrongTap?.second ?: 0) + 1)
                                    view.rejectHaptic()
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                            modifier = Modifier.shakeOn(shake)
                        ) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Text(letter, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif))
                            }
                        }
                    }
                }
            }
        },
        result = result
    )
}

/** A slot's letter: pops in when its tile is tapped, or just appears with animations off. */
@Composable
private fun SlotLetter(letter: String, filled: Boolean, animate: Boolean) {
    AnimatedVisibility(
        visible = filled,
        enter = if (animate) scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn() else fadeIn(tween(0))
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// ---- 4. Lamp (level 3 with half the words hidden, 4 with all, #478) ----

/** How long the room stays dark after the lamp goes out before the verse shows (#478). */
private const val LAMP_REVEAL_DELAY_MS = 1200L

/** How long the flame flares on a win before the result shows. */
private const val LAMP_WIN_DELAY_MS = 700L

/** Letter keys in a row: 26 or 27 keys take three rows. */
private const val LAMP_KEYS_PER_ROW = 9

/** How long the room takes to step darker or lighter. */
private const val LAMP_ROOM_MS = 500

private val LampStateSaver = listSaver<LampState, Any>(save = { it.toSaved() }, restore = { LampState.fromSaved(it) })

/**
 * Hangman with an oil lamp ("Thy word is a lamp unto my feet", Psalm 119:105). Hidden words are
 * guessed one at a time, in reading order, with on-screen letter keys; a wrong letter burns one of
 * six drops of oil, a word solved without one wins a drop back, and the room around the lamp darkens
 * with every drop lost. Only the room darkens: the verse and the keys sit on cards that keep their
 * contrast. The rules are in LampGame.kt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Lamp(
    words: List<PracticeWord>,
    languageCode: String?,
    hideAll: Boolean,
    seed: Int,
    finished: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    val hidden = remember(words, languageCode, hideAll, seed) { pickLampWords(words, languageCode, hideAll, Random(seed + 3)) }
    val hiddenOf = remember(hidden) { hidden.withIndex().associate { (t, w) -> w.word to t } }
    val alphabet = remember(languageCode) { lampAlphabet(languageCode) }
    var state by rememberSaveable(stateSaver = LampStateSaver) { mutableStateOf(LampState()) }
    // Counters that start an animation each time they go up: a drop burned, a drop won back.
    var burnedTick by remember { mutableIntStateOf(0) }
    var refillTick by remember { mutableIntStateOf(0) }
    // The line under the verse after a key: "No E in this word" (true: wrong) or the word solved.
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val animate = rememberAnimationsEnabled()
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val played = state.done(hidden)
    val done = finished || played
    val word = hidden.getOrNull(state.current)?.takeIf { !done }
    // A game left and come back to after it was played starts from a fresh state: nothing missed.
    val missed = if (played) state.missed(hidden) else emptySet()
    val won = played && !state.lost
    // On a loss the room stays dark a moment before the verse shows, then the result.
    var revealed by rememberSaveable { mutableStateOf(finished) }

    // A passage with no letters to guess has nothing to fail.
    LaunchedEffect(hidden) { if (hidden.isEmpty() && !finished) onFinished(true) }
    LaunchedEffect(played) {
        if (!played || finished) return@LaunchedEffect
        if (animate) delay(if (state.lost) LAMP_REVEAL_DELAY_MS else LAMP_WIN_DELAY_MS)
        revealed = true
        onFinished(state.passed(hidden))
    }

    val wrongLetter = stringResource(R.string.practice_lamp_not_in_word, "%s")
    val solvedText = stringResource(R.string.practice_unscramble_solved, "%s")
    val press = { key: Char ->
        val (guess, next) = state.guess(hidden, key)
        val shownKey = key.toString().uppercase(Locale.ROOT)
        when (guess) {
            LampGuess.ALREADY_TRIED -> Unit
            LampGuess.WRONG -> {
                burnedTick++
                feedback = wrongLetter.replace("%s", shownKey) to true
                view.rejectHaptic()
            }
            LampGuess.RIGHT -> {
                feedback = null
                view.tickHaptic()
            }
            LampGuess.SOLVED -> {
                if (next.drops > state.drops) refillTick++
                feedback = solvedText.replace("%s", words[hidden[state.current].word].core) to false
                view.tickHaptic()
            }
        }
        state = next
    }

    val palette = LocalThemePalette.current
    val night = palette.night(isSystemInDarkTheme())
    // A win fills the room with light; a loss leaves it dark.
    val roomDrops = if (won) LAMP_DROPS else state.drops
    val room by animateColorAsState(
        lampRoom(colors, night, roomDrops, LAMP_DROPS),
        if (animate) tween(LAMP_ROOM_MS) else snap(),
        label = "lamp room"
    )

    val blank = stringResource(R.string.practice_gap_blank)
    val missedMark = stringResource(R.string.practice_mark_missed)
    val shownText = remember(words, hidden, state, done, revealed, missed, colors) {
        buildAnnotatedString {
            words.forEachIndexed { i, w ->
                val t = hiddenOf[i]
                // Next to a word of slots, a wider space, so where one word ends and the next begins shows.
                val slotsNear = !(done && revealed) && listOf(t, hiddenOf[i - 1]).any { it != null && it >= state.current }
                if (i > 0 && w.spaceBefore) append(if (slotsNear) "\u2002" else " ")
                when {
                    t == null -> append(w.text)
                    (done && revealed) || t < state.current -> {
                        append(w.leading)
                        val style = if (t in missed) SpanStyle(color = colors.error, fontWeight = FontWeight.Bold)
                        else SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)
                        withStyle(style) { append(w.core) }
                        append(w.trailing)
                    }
                    else -> {
                        // One slot per letter; the word being guessed is highlighted, its found letters in.
                        val lampWord = hidden[t]
                        val current = t == state.current && !done
                        append(w.leading)
                        val slots = lampWord.letters.indices.joinToString("\u202F") { k ->
                            if (lampWord.keys[k] == null || (current && lampWord.shows(k, state.tried))) lampWord.letters[k] else "_"
                        }
                        if (current) withStyle(SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer)) { append(slots) }
                        else append(slots)
                        append(w.trailing)
                    }
                }
            }
        }
    }
    // TalkBack reads the word being guessed slot by slot: "Letter 3 of 5, blank".
    val slotFormat = stringResource(R.string.practice_unscramble_slot)
    val spoken = remember(words, hidden, state, done, revealed, missed, slotFormat) {
        words.indices.joinToString(" ") { i ->
            val t = hiddenOf[i]
            when {
                t == null -> words[i].text
                (done && revealed) -> if (t in missed) "${words[i].text} ($missedMark)" else words[i].text
                t < state.current -> words[i].text
                t == state.current && !done -> hidden[t].letters.indices.joinToString(", ", postfix = ".") { k ->
                    val letter = if (hidden[t].shows(k, state.tried)) hidden[t].letters[k] else blank
                    String.format(slotFormat, k + 1, hidden[t].letters.size, letter)
                }
                else -> blank
            }
        }
    }

    // Smaller than the other games: the lamp and the keys need the room.
    val verseSize = VerseSize.SMALL
    Box(Modifier.fillMaxSize().background(room)) {
        CompositionLocalProvider(LocalVerseSize provides verseSize) {
        PracticePageLayout(
            // The header goes on the verse's card, where it stays readable however dark the room.
            header = {},
            verse = {
                LampScene(drops = state.drops, lost = state.lost, won = won, burnedTick = burnedTick, animate = animate, room = room)
                LampCard {
                    header()
                    // The drops under the lamp, with "Show word" at the row's end to save a row.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            LampDrops(drops = state.drops, burnedTick = burnedTick, refillTick = refillTick, animate = animate)
                        }
                        if (word != null) {
                            TextButton(onClick = {
                                feedback = null
                                state = state.showWord(hidden)
                            }) { Text(stringResource(R.string.practice_lamp_show_word)) }
                        }
                    }
                    VerseText(shownText, Modifier.semantics { contentDescription = spoken })
                    when {
                        done && revealed -> LampEnding(state, hidden, won)
                        !done && feedback != null -> Text(
                            text = feedback?.first.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (feedback?.second == true) colors.error else colors.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            },
            controls = {
                if (word != null) {
                    LampCard {
                        GameHint()
                        LampKeys(alphabet, word, state.tried, press)
                        result()
                    }
                } else if (finished) {
                    LampCard { result() }
                }
            },
            result = {}
        )
        }
    }
}

/** A card the room can't darken: the verse, or the keys (surfaceContainerLow, the sheets' color). */
@Composable
private fun LampCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm), content = content)
    }
}

/**
 * The lamp, a clay oil lamp (#582): body in secondary (a lighter role once the room is too dark for
 * it, see [lampBody]), shaded from it; the flame in a fire's own colors with a warm halo. The
 * flame and the glow shrink with the oil left, dip at each drop lost, flicker low at the last drop,
 * flare on a win, and go out with a wisp of smoke on a loss. With "Remove animations" on it just
 * changes size.
 */
@Composable
private fun LampScene(drops: Int, lost: Boolean, won: Boolean, burnedTick: Int, animate: Boolean, room: Color) {
    val colors = MaterialTheme.colorScheme
    val oil = drops.coerceIn(0, LAMP_DROPS) / LAMP_DROPS.toFloat()
    val spec: AnimationSpec<Float> = if (animate) tween(LAMP_ROOM_MS) else snap()
    val flame by animateFloatAsState(
        when {
            lost -> 0f
            won -> 1.25f
            else -> 0.4f + 0.6f * oil
        },
        spec, label = "flame"
    )
    val glow by animateFloatAsState(if (lost) 0f else if (won) 1.2f else 0.15f + 0.85f * oil, spec, label = "glow")
    // A dip of the flame at each drop lost.
    val dip = remember { Animatable(1f) }
    LaunchedEffect(burnedTick) {
        if (burnedTick == 0 || !animate) return@LaunchedEffect
        dip.animateTo(0.6f, tween(120))
        dip.animateTo(1f, tween(380))
    }
    // At the last drop the flame flickers low.
    val flicker = if (animate && drops == 1 && !lost) {
        val transition = rememberInfiniteTransition(label = "flicker")
        transition.animateFloat(0.75f, 1f, infiniteRepeatable(tween(180, easing = LinearEasing), RepeatMode.Reverse), label = "flicker").value
    } else 1f
    // The wisp of smoke once it's out.
    val smoke = remember { Animatable(0f) }
    LaunchedEffect(lost) {
        if (!lost || !animate) return@LaunchedEffect
        smoke.snapTo(0f)
        smoke.animateTo(1f, tween(1400, easing = LinearEasing))
    }
    val body = lampBody(colors, room)
    val shade = lampShade(body, room)
    val hole = lampHole(body)
    val highlight = lampHighlight(body)
    val smokeColor = colors.outline
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clearAndSetSemantics {}
    ) {
        // Drawn on a 64-unit-high grid: the lamp's foot at 95, its spout's tip at 123, so the flame
        // (up to 37 units on a win) fits above it.
        val unit = size.height / 64f
        val ox = size.width / 2f - 80f * unit
        val oy = size.height - 96f * unit
        fun p(x: Float, y: Float) = Offset(ox + x * unit, oy + y * unit)
        fun Path.move(x: Float, y: Float) = moveTo(ox + x * unit, oy + y * unit)
        fun Path.line(x: Float, y: Float) = lineTo(ox + x * unit, oy + y * unit)
        fun Path.curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
            cubicTo(ox + x1 * unit, oy + y1 * unit, ox + x2 * unit, oy + y2 * unit, ox + x * unit, oy + y * unit)
        val wick = p(121f, 71f)
        val height = 30f * unit * flame * dip.value * flicker
        if (glow > 0f) {
            val center = Offset(wick.x, wick.y - height * 0.4f)
            val radius = 44f * unit * glow
            drawCircle(
                Brush.radialGradient(listOf(LampGlow.copy(alpha = LAMP_GLOW_ALPHA), LampGlow.copy(alpha = 0f)), center = center, radius = radius),
                radius = radius,
                center = center
            )
        }
        // A classic clay oil lamp (#582): ring handle, round body with a filling hole, the spout
        // the wick burns at, and a foot. Shaded underneath, lit along the shoulder.
        drawPath(
            Path().apply { move(47f, 75f); curve(35f, 74f, 33f, 62f, 42f, 61f) },
            body, style = Stroke(width = 4f * unit, cap = StrokeCap.Round)
        )
        drawRoundRect(body, topLeft = p(63f, 89f), size = Size(24f * unit, 6f * unit), cornerRadius = CornerRadius(2f * unit))
        drawPath(
            Path().apply {
                move(44f, 80f)
                curve(44f, 66f, 60f, 61f, 75f, 61f)
                curve(88f, 61f, 98f, 64f, 105f, 70f)
                line(119f, 70f)
                curve(124f, 70f, 126f, 74f, 123f, 77f)
                curve(120f, 80f, 111f, 81f, 104f, 83f)
                curve(97f, 89f, 88f, 91f, 75f, 91f)
                curve(57f, 91f, 44f, 87f, 44f, 80f)
                close()
            },
            body
        )
        drawPath(
            Path().apply {
                move(45f, 82f)
                curve(50f, 88f, 62f, 91f, 75f, 91f)
                curve(88f, 91f, 97f, 89f, 104f, 83f)
                curve(92f, 87f, 60f, 88f, 45f, 82f)
                close()
            },
            shade
        )
        drawPath(
            Path().apply { move(55f, 66f); curve(63f, 62f, 85f, 62f, 95f, 65f) },
            highlight.copy(alpha = 0.7f), style = Stroke(width = 1.5f * unit, cap = StrokeCap.Round)
        )
        drawOval(hole, topLeft = p(66f, 61.5f), size = Size(14f * unit, 4f * unit))
        // The flame: an amber teardrop with a deep orange edge and a pale core.
        if (height > 0.5f) {
            val half = height * 0.34f
            fun drop(base: Offset, h: Float, w: Float) = Path().apply {
                moveTo(base.x, base.y - h)
                cubicTo(base.x + w * 0.6f, base.y - h * 0.55f, base.x + w, base.y - h * 0.1f, base.x, base.y)
                cubicTo(base.x - w, base.y - h * 0.1f, base.x - w * 0.6f, base.y - h * 0.55f, base.x, base.y - h)
                close()
            }
            val outer = drop(wick, height, half)
            drawPath(outer, LampFlameOuter)
            drawPath(outer, LampFlameEdge, style = Stroke(width = 1f * unit))
            drawPath(drop(Offset(wick.x, wick.y - unit), height * 0.55f, half * 0.5f), LampFlameCore)
        }
        // Smoke: three puffs rising and fading.
        if (lost && smoke.value in 0.01f..0.99f) {
            for (k in 0 until 3) {
                val pr = (smoke.value * 1.4f - k * 0.2f).coerceIn(0f, 1f)
                if (pr <= 0f) continue
                drawCircle(
                    smokeColor.copy(alpha = 0.5f * (1f - pr)),
                    radius = (2f + 4f * pr) * unit,
                    center = Offset(wick.x + (if (k % 2 == 0) 3f else -3f) * unit * pr, wick.y - 26f * unit * pr)
                )
            }
        }
    }
}

/**
 * The lamp in every color theme, light and dark, at 6, 3 and 1 drops and on a win (#582), still
 * (no animation), for a quick look in Android Studio or on a device through PreviewActivity.
 */
@Preview(widthDp = 420, heightDp = 860)
@Composable
private fun LampScenePreview() {
    Column {
        ThemePalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                BibleAppTheme(darkTheme = dark, palette = palette) {
                    Row {
                        listOf(6, 3, 1, -1).forEach { drops ->
                            val won = drops < 0
                            val left = if (won) LAMP_DROPS else drops
                            val room = lampRoom(MaterialTheme.colorScheme, palette.night(dark), left, LAMP_DROPS)
                            Box(Modifier.weight(1f).background(room).padding(vertical = 6.dp)) {
                                LampScene(drops = left, lost = false, won = won, burnedTick = 0, animate = false, room = room)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The whole Lamp game in one color theme (#582), playable, to check the lamp in its screen on a
 * device through PreviewActivity (light/dark and the turn of the phone follow the device).
 */
@Preview
@Composable
private fun LampGamePreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface(Modifier.fillMaxSize()) {
            Lamp(
                words = practiceWords("Thy word is a lamp unto my feet, and a light unto my path."),
                languageCode = "en", hideAll = false, seed = 1, finished = false,
                header = {}, result = {}, onFinished = {}
            )
        }
    }
}

/**
 * The drops of oil, on the verse's card under the lamp: full ones in primary, burned ones outlined.
 * A burned drop falls out of the row; one won back fills in. TalkBack reads "4 of 6 drops left"
 * and announces a change.
 */
@Composable
private fun LampDrops(drops: Int, burnedTick: Int, refillTick: Int, animate: Boolean) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.practice_lamp_drops, drops, LAMP_DROPS)
    val fall = remember { Animatable(1f) }
    val fill = remember { Animatable(1f) }
    LaunchedEffect(burnedTick) {
        if (burnedTick == 0 || !animate) return@LaunchedEffect
        fall.snapTo(0f)
        fall.animateTo(1f, tween(600))
    }
    LaunchedEffect(refillTick) {
        if (refillTick == 0 || !animate) return@LaunchedEffect
        fill.snapTo(0f)
        fill.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = label
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        repeat(LAMP_DROPS) { i ->
            Canvas(Modifier.size(width = 14.dp, height = 20.dp)) {
                val w = size.width
                val h = size.height
                fun dropPath(dy: Float, scale: Float) = Path().apply {
                    val cx = w / 2f
                    val bottom = h * 0.95f
                    val r = w * 0.45f * scale
                    moveTo(cx, bottom - h * 0.9f * scale + dy)
                    cubicTo(cx + r * 0.4f, bottom - h * 0.6f * scale + dy, cx + r, bottom - r * 1.2f + dy, cx + r, bottom - r + dy)
                    cubicTo(cx + r, bottom - r * 0.2f + dy, cx + r * 0.5f, bottom + dy, cx, bottom + dy)
                    cubicTo(cx - r * 0.5f, bottom + dy, cx - r, bottom - r * 0.2f + dy, cx - r, bottom - r + dy)
                    cubicTo(cx - r, bottom - r * 1.2f + dy, cx - r * 0.4f, bottom - h * 0.6f * scale + dy, cx, bottom - h * 0.9f * scale + dy)
                    close()
                }
                if (i < drops) {
                    val scale = if (i == drops - 1) fill.value else 1f
                    drawPath(dropPath(0f, 1f), colors.outline, style = Stroke(1.5.dp.toPx()))
                    drawPath(dropPath(0f, scale.coerceIn(0f, 1.2f)), colors.primary)
                } else {
                    drawPath(dropPath(0f, 1f), colors.outline, style = Stroke(1.5.dp.toPx()))
                    // The drop just burned falls away.
                    if (i == drops && fall.value < 1f) {
                        drawPath(dropPath(h * fall.value, 1f), colors.primary.copy(alpha = 1f - fall.value))
                    }
                }
            }
        }
    }
}

/**
 * The letter keys, like classic hangman: no system keyboard, so nothing gets covered. A right
 * letter turns amber (tertiary), a wrong one is hollow and crossed out; both stay pressed until the
 * next word. Untried keys are surfaceContainerHighest, not secondaryContainer, which is "selected".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LampKeys(alphabet: List<Char>, word: LampWord, tried: Set<Char>, onPress: (Char) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Nine to a row, so the 26 or 27 keys take three rows, like a phone keyboard's.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A little under the exact share, so rounding never pushes the ninth key onto the next row.
        val keyWidth = ((maxWidth - Spacing.xs * LAMP_KEYS_PER_ROW) / LAMP_KEYS_PER_ROW).coerceAtMost(48.dp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            maxItemsInEachRow = LAMP_KEYS_PER_ROW,
            modifier = Modifier.fillMaxWidth()
        ) {
            alphabet.forEach { key ->
                val letter = key.toString().uppercase(Locale.ROOT)
                val pressed = key in tried
                val right = pressed && word.has(key)
                val description = when {
                    !pressed -> letter
                    right -> stringResource(R.string.practice_lamp_key_right, letter)
                    else -> stringResource(R.string.practice_lamp_key_wrong, letter)
                }
                // Not secondaryContainer: that's "selected", solid black in Ink.
                val (container, content) = when {
                    right -> lampRightKey(colors)
                    pressed -> colors.surfaceContainerLow to colors.onSurfaceVariant
                    else -> colors.surfaceContainerHighest to colors.onSurface
                }
                Surface(
                    onClick = { onPress(key) },
                    enabled = !pressed,
                    shape = MaterialTheme.shapes.small,
                    color = container,
                    contentColor = content,
                    // A wrong key is hollow, its letter crossed out.
                    border = if (pressed && !right) BorderStroke(1.dp, colors.outlineVariant) else null,
                    modifier = Modifier.size(width = keyWidth, height = 42.dp).clearAndSetSemantics {
                        contentDescription = description
                        if (!pressed) role = Role.Button
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (pressed && !right) TextDecoration.LineThrough else null
                        )
                    }
                }
            }
        }
    }
}

/** How the game ended, on the verse's card: "The lamp stayed lit" (and "Perfect"), or it went out. */
@Composable
private fun LampEnding(state: LampState, hidden: List<LampWord>, won: Boolean) {
    val colors = MaterialTheme.colorScheme
    val lines = buildList {
        if (won) {
            add(stringResource(R.string.practice_lamp_won, state.drops, LAMP_DROPS) to colors.primary)
            if (state.perfect(hidden)) add(stringResource(R.string.practice_lamp_perfect) to colors.primary)
            if (!state.passed(hidden)) add(stringResource(R.string.practice_lamp_too_many_shown) to colors.onSurfaceVariant)
        } else {
            add(stringResource(R.string.practice_lamp_lost) to colors.error)
        }
        if (state.missed(hidden).isNotEmpty()) add(stringResource(R.string.practice_lamp_legend) to colors.onSurfaceVariant)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        lines.forEachIndexed { i, (text, color) ->
            Text(
                text = text,
                style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
    }
}

// ---- 5. Type it from memory (level 5, the proof) ----

@Composable
internal fun TypeFromMemory(
    words: List<PracticeWord>,
    finished: Boolean,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    var typed by rememberSaveable { mutableStateOf("") }
    var checked by rememberSaveable { mutableStateOf(false) }
    val check = remember(words, typed, checked) { if (checked) checkTypedVerse(words, typed) else null }
    val colors = MaterialTheme.colorScheme
    val missed = stringResource(R.string.practice_mark_missed)
    val wrong = stringResource(R.string.practice_mark_wrong)
    val typo = stringResource(R.string.practice_mark_typo)
    PracticePageLayout(
        header = header,
        typing = true,
        verse = {
            if (check == null) {
                GameHint()
            } else {
                // Each word of the passage, marked: what was missed or wrong in red, a forgiven
                // typo underlined. TalkBack hears the mark after the word.
                val playable = words.indices.filter { words[it].key.isNotEmpty() }
                val markOf = playable.zip(check.marks).toMap()
                val shown = buildAnnotatedString {
                    words.forEachIndexed { i, word ->
                        if (i > 0 && word.spaceBefore) append(' ')
                        when (markOf[i]) {
                            TypedMark.MISSED, TypedMark.WRONG -> withStyle(SpanStyle(color = colors.error, fontWeight = FontWeight.Bold)) { append(word.text) }
                            TypedMark.TYPO -> withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(word.text) }
                            else -> append(word.text)
                        }
                    }
                }
                val spoken = words.withIndex().joinToString(" ") { (i, word) ->
                    when (markOf[i]) {
                        TypedMark.MISSED -> "${word.text} ($missed)"
                        TypedMark.WRONG -> "${word.text} ($wrong)"
                        TypedMark.TYPO -> "${word.text} ($typo)"
                        else -> word.text
                    }
                }
                Text(
                    text = stringResource(R.string.practice_type_score, (check.score * 100).toInt()),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (check.passed) colors.primary else colors.error
                )
                VerseText(shown, Modifier.semantics { contentDescription = spoken })
                Instructions(R.string.practice_type_legend)
            }
        },
        controls = {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(R.string.practice_type_label)) },
                enabled = !checked && !finished,
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                // Room for the label above the border when the field is scrolled to the top of
                // what the keyboard leaves.
                modifier = Modifier.fillMaxWidth().tabMovesFocus().padding(top = Spacing.sm)
            )
            if (!checked && !finished) {
                Button(
                    onClick = {
                        checked = true
                        onFinished(checkTypedVerse(words, typed).passed)
                    },
                    enabled = typed.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.practice_type_check)) }
            }
        },
        result = result
    )
}

// ---- 6. Which reference? (a bonus round) ----

@Composable
private fun WhichReference(
    verse: MemoryVerse,
    reference: String,
    text: String,
    seed: Int,
    finished: Boolean,
    allPassages: List<MemoryPassage>,
    chapterVerses: Int,
    passageTextOf: (MemoryPassage) -> String,
    bookName: (Int) -> String,
    header: @Composable ColumnScope.() -> Unit,
    result: @Composable ColumnScope.() -> Unit,
    onFinished: (Boolean) -> Unit
) {
    val target = verse.passage
    val question = remember(seed) { if (Random(seed).nextBoolean()) ReferenceQuestion.PICK_REFERENCE else ReferenceQuestion.PICK_TEXT }
    val choices = remember(seed, allPassages, chapterVerses) {
        val random = Random(seed + 2)
        (referenceDecoys(target, allPassages, chapterVerses, random) { passageTextOf(it).isNotBlank() } + target).shuffled(random)
    }
    var chosen by rememberSaveable { mutableIntStateOf(-1) }
    val colors = MaterialTheme.colorScheme
    PracticePageLayout(
        header = header,
        verse = {
            if (question == ReferenceQuestion.PICK_REFERENCE) {
                Text(stringResource(R.string.practice_reference_pick_ref), style = MaterialTheme.typography.titleMedium)
                VerseText(practiceWords(text).joinWords())
            } else {
                Text(
                    stringResource(R.string.practice_reference_pick_text, reference),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
            }
        },
        controls = {
            if (chosen < 0 && !finished) GameHint()
            choices.forEachIndexed { i, passage ->
                val isTarget = passage == target
                val answered = chosen >= 0 || finished
                val (container, content) = when {
                    answered && isTarget -> colors.primaryContainer to colors.onPrimaryContainer
                    answered && i == chosen -> colors.errorContainer to colors.onErrorContainer
                    else -> colors.surface to colors.onSurface
                }
                val label = if (question == ReferenceQuestion.PICK_REFERENCE) {
                    verseRefsText((passage.verseStart..passage.verseEnd).map { VerseLocationDto(passage.bookId, passage.chapter, it) }, bookName)
                } else {
                    passageTextOf(passage)
                }
                Surface(
                    onClick = {
                        if (!answered) {
                            chosen = i
                            onFinished(isTarget)
                        }
                    },
                    enabled = !answered,
                    color = container,
                    contentColor = content,
                    shape = MaterialTheme.shapes.medium,
                    border = if (answered && (isTarget || i == chosen)) null
                    else androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = label,
                            style = if (question == ReferenceQuestion.PICK_REFERENCE) MaterialTheme.typography.titleMedium
                            else MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (answered && (isTarget || i == chosen)) {
                            Icon(if (isTarget) Icons.Filled.Check else Icons.Filled.Close, contentDescription = null)
                        }
                    }
                }
            }
        },
        result = result
    )
}

// ---- Result, summary, and the feel of it ----

/**
 * What the game did, with a check that pops in on a pass, and [actions] (Next, Try again).
 * [moveOnProgress] fills a bar while the page is about to move on by itself (#416). [keepGoing]
 * asks "Keep going with this verse?" above the actions (#442): Next verse or Next game.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PracticeResult(outcome: PageOutcome, moveOnProgress: Float?, keepGoing: Boolean, actions: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        outcome.passed -> colors.primaryContainer to colors.onPrimaryContainer
        outcome.counted -> colors.errorContainer to colors.onErrorContainer
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    val message = when {
        outcome.bonus -> stringResource(if (outcome.passed) R.string.practice_right else R.string.practice_answer_marked)
        outcome.firstDayCapped -> stringResource(R.string.practice_result_first_day_top, FIRST_DAY_MAX_LEVEL)
        !outcome.counted -> stringResource(if (outcome.passed) R.string.practice_result_extra_pass else R.string.practice_result_extra_fail)
        !outcome.passed -> stringResource(R.string.practice_result_down)
        outcome.newlyMemorized -> stringResource(R.string.practice_result_memorized)
        outcome.memorizedAfter -> stringResource(R.string.practice_result_still_memorized)
        outcome.levelBefore == MAX_MEMORY_LEVEL -> stringResource(R.string.practice_result_one_more)
        else -> {
            val days = outcome.reviewInDays ?: REVIEW_INTERVAL_DAYS[outcome.levelBefore]
            pluralStringResource(R.plurals.practice_result_level, days, outcome.levelAfter, MAX_MEMORY_LEVEL, days)
        }
    }
    val movingOn = stringResource(R.string.practice_moving_on)
    var popped by rememberSaveable { mutableStateOf(false) }
    val inView = remember { BringIntoViewRequester() }
    val actionsInView = remember { BringIntoViewRequester() }
    val compact = isCompactHeight()
    val keyboardUp by rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(Unit) {
        if (popped) return@LaunchedEffect
        popped = true
        // A new result scrolls into sight with its buttons (#416): under a long passage, or once
        // Type it from memory's keyboard has gone down, it can land below the fold. Only once
        // the keyboard is down and the page has settled at its new height.
        snapshotFlow { keyboardUp }.first { !it }
        delay(RESULT_SCROLL_DELAY_MS)
        inView.bringIntoView()
        // Then its buttons, in case the result is taller than a landscape game's column.
        actionsInView.bringIntoView()
    }
    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(inView).shakeOn(if (!outcome.passed) 1 else 0)
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                val icon: ImageVector = if (outcome.passed) Icons.Filled.Check else Icons.Filled.Close
                AnimatedVisibility(
                    visible = popped,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(if (outcome.passed) colors.primary else content),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = if (outcome.passed) colors.onPrimary else container)
                    }
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            if (moveOnProgress != null) {
                LinearProgressIndicator(
                    progress = { moveOnProgress },
                    color = colors.primary,
                    trackColor = colors.outlineVariant,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = movingOn }
                )
            }
            // Not on a landscape phone, which has no height for it: the buttons say the same.
            if (keepGoing && !compact) {
                Text(
                    text = stringResource(R.string.practice_keep_going),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.align(Alignment.End)
                )
            }
            // A row while the buttons fit, wrapping in a long translation.
            FlowRow(
                modifier = Modifier.align(Alignment.End).bringIntoViewRequester(actionsInView),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) { actions() }
        }
    }
}

@Composable
private fun PracticeSummary(
    practiced: Int,
    outcomes: List<List<PageOutcome>>,
    verses: List<Pair<String, MemoryVerse>>,
    streakDays: Int,
    onDone: () -> Unit,
    onAgain: () -> Unit
) {
    val compact = isCompactHeight()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.md else Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.practice_summary_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        val movedUp = outcomes.count { page -> page.any { it.movedUp } }
        val memorized = outcomes.count { page -> page.any { it.newlyMemorized } }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(pluralStringResource(R.plurals.practice_summary_practiced, practiced, practiced), style = MaterialTheme.typography.titleMedium)
            Text(pluralStringResource(R.plurals.practice_summary_moved_up, movedUp, movedUp), style = MaterialTheme.typography.bodyLarge)
            if (memorized > 0) {
                Text(
                    pluralStringResource(R.plurals.practice_summary_memorized, memorized, memorized),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        // What happened to each passage (#442), as it stands now: its level and next practice.
        if (verses.isNotEmpty()) {
            val now = remember { System.currentTimeMillis() }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                verses.forEach { (reference, verse) ->
                    Text(
                        text = summaryLine(reference, verse, now),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (streakDays > 0) StreakLabel(streakDays)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedButton(onClick = onAgain) { Text(stringResource(R.string.practice_again)) }
            Button(onClick = onDone) { Text(stringResource(R.string.practice_done)) }
        }
    }
}

/**
 * "Psalm 23:1: level 3, next practice tomorrow", on the summary (#442). A passage still due
 * (#583) is still to practice today; one whose review date has come but isn't today's verse
 * waits for its turn to be.
 */
@Composable
internal fun summaryLine(reference: String, verse: MemoryVerse, nowMillis: Long): String {
    if (verse.status == MemoryStatus.MEMORIZED) return stringResource(R.string.practice_summary_verse_memorized, reference)
    if (verse.isDue()) return stringResource(R.string.practice_summary_verse_today, reference, verse.level)
    return when (val days = daysUntilReview(verse, nowMillis) ?: 0) {
        0 -> stringResource(R.string.practice_summary_verse_waiting, reference, verse.level)
        1 -> stringResource(R.string.practice_summary_verse_tomorrow, reference, verse.level)
        else -> pluralStringResource(R.plurals.practice_summary_verse_days, days, reference, verse.level, days)
    }
}

/** "3 days in a row", on the summary and the Memorize tab (#363). */
@Composable
internal fun StreakLabel(days: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            text = pluralStringResource(R.plurals.practice_streak, days, days),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/** A short side-to-side shake each time [trigger] goes up: a wrong tap. */
@Composable
private fun Modifier.shakeOn(trigger: Int): Modifier {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        for (x in listOf(10f, -10f, 6f, -6f, 3f, 0f)) offset.animateTo(x, tween(45))
    }
    return this.offset { IntOffset(offset.value.dp.roundToPx(), 0) }
}

/** A light tick on a right tap, a confirm on a passed game, a buzz on a wrong one. */
private fun View.tickHaptic() {
    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
}

private fun View.confirmHaptic() {
    performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
}

private fun View.rejectHaptic() {
    performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
}

/** The Memorize tab's passages in practice order: what most needs it first. */
internal fun practiceOrder(verses: List<MemoryVerse>): List<MemoryVerse> = verses.sortedFor(MemorySort.DUE)
