package com.application.bibleapp.data.model

import com.application.bibleapp.data.remote.MemoryProgressDto
import com.application.bibleapp.utils.formatIsoTimestamp
import com.application.bibleapp.utils.parseIsoTimestamp
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/*
 * The Memorize practice games (#363): which game a passage gets, the review schedule, and the
 * daily streak. Kept free of Android so the rules are unit-tested (MemoryPracticeTest).
 */

/**
 * The practice games, easiest first. [level] is the passage level a game belongs to, which
 * Mixed mode picks by; [WHICH_REFERENCE] is a bonus round with no level of its own.
 * [UNSCRAMBLE] (#477) shares level 2 with [PUT_IN_ORDER] until the new ladder (#479) gives it the
 * level: [gameForProgress] still picks the first game of a level, so no passage's game changes yet,
 * and it plays from the ladder's tabs, after Put it in order in Mixed, and from the game picker.
 * [LAMP] (#478) shares level 3 with [FIRST_LETTERS] the same way, hiding half the words, or all of
 * them for a passage at level 4 or above, until #479 gives it levels 3 and 4.
 */
enum class PracticeGame(val level: Int) {
    READ_AND_LISTEN(0),
    FILL_THE_GAPS(1),
    PUT_IN_ORDER(2),
    UNSCRAMBLE(2),
    FIRST_LETTERS(3),
    LAMP(3),
    FADING_WORDS(4),
    TYPE_FROM_MEMORY(5),
    WHICH_REFERENCE(-1);

    companion object {
        fun fromStored(value: String?): PracticeGame? = entries.firstOrNull { it.name == value }
    }
}

/** What a practice runs: [game] for every passage, or null for Mixed (each passage's own level). */
data class PracticeChoice(val game: PracticeGame?)

/**
 * The games a passage's page swipes through sideways, easiest first (#416): every game with a
 * level. "Which reference?" isn't one of them; it gets a page of its own.
 */
val PRACTICE_LADDER: List<PracticeGame> = PracticeGame.entries.filter { it.level >= 0 }

/**
 * Where a passed game leads (#416). In Mixed, the passage's next game, so a passage climbs the
 * ladder in one go; null means the next passage instead: the top of the ladder, a bonus round, or
 * a practice of one game for every passage, where that game was picked on purpose.
 */
fun nextGameAfterPass(game: PracticeGame, mixed: Boolean, ladder: List<PracticeGame> = PRACTICE_LADDER): PracticeGame? =
    if (!mixed) null else ladder.getOrNull(ladder.indexOf(game) + 1)?.takeIf { game in ladder }

/**
 * A passage's ladder (#478): [PRACTICE_LADDER], without Lamp when the passage can't be played with
 * letter keys (Chinese, Korean, any other script). Unscramble, already on the ladder, stands in.
 */
fun practiceLadder(lampPlayable: Boolean): List<PracticeGame> =
    if (lampPlayable) PRACTICE_LADDER else PRACTICE_LADDER - PracticeGame.LAMP

/** The game a passage really plays for [game]: Unscramble in place of Lamp where Lamp can't be played (#478). */
fun playableGame(game: PracticeGame, lampPlayable: Boolean): PracticeGame =
    if (game == PracticeGame.LAMP && !lampPlayable) PracticeGame.UNSCRAMBLE else game

/** Whether Lamp hides every word of [verse] rather than about half (#478): from level 4 up. */
fun lampHidesAll(verse: MemoryVerse): Boolean = verse.status == MemoryStatus.MEMORIZED || verse.level >= 4

/**
 * Whether a pass moves on by itself after a moment (#416). Not after "Type it from memory": its
 * result marks the words that were missed, and that's worth reading before going on.
 */
fun movesOnAfterPass(game: PracticeGame): Boolean = game != PracticeGame.TYPE_FROM_MEMORY

/** The game for a passage's level; a Memorized passage keeps proving itself by typing it. */
fun gameForProgress(verse: MemoryVerse): PracticeGame =
    if (verse.status == MemoryStatus.MEMORIZED) PracticeGame.TYPE_FROM_MEMORY
    else PracticeGame.entries.first { it.level == verse.level.coerceIn(0, MAX_MEMORY_LEVEL) }

/**
 * Days until the next review after passing at each level (0..5): 1, 2, 4, 7, 14, then 30, the
 * Leitner schedule the developer accepted for #363. A Memorized passage comes back after 30 too.
 */
val REVIEW_INTERVAL_DAYS = listOf(1, 2, 4, 7, 14, 30)

/** A failed review comes back the next day. */
const val RETRY_INTERVAL_DAYS = 1

/** The highest level a verse reaches on its first day (#442), and when its first review is then. */
const val FIRST_DAY_MAX_LEVEL = 3
const val FIRST_REVIEW_DAYS = 1

/** Passes of "Type it from memory" at the top level, on different days, that make a passage Memorized. */
const val PASSES_TO_MEMORIZE = 2

/**
 * Whether [verse] is due for practice today: its review date is today or earlier, or it has
 * never been practiced (a Memorized one with no date can't happen, and isn't due). Compared by
 * day, so a review set for "tomorrow" is due all of tomorrow, whatever time it was practiced.
 */
fun isDueToday(verse: MemoryVerse, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
    val next = verse.nextReviewAt?.let(::parseIsoTimestamp) ?: return verse.status != MemoryStatus.MEMORIZED
    return next < startOfDay(nowMillis, 1, timeZone)
}

/** What one finished game did to a passage. [progress] is null when nothing changed. */
data class PracticeOutcome(
    val passed: Boolean,
    /** Whether the result moved the schedule: only a due passage, played at its level or above, does. */
    val counted: Boolean,
    val levelBefore: Int,
    val levelAfter: Int,
    val newlyMemorized: Boolean,
    val progress: MemoryProgressDto?,
    /** Days until the next review when the result [counted]: 1 after a fail or a first-day climb. */
    val reviewInDays: Int? = null,
    /** A pass on a verse's first day that's already at [FIRST_DAY_MAX_LEVEL] (#442): extra practice, said as such. */
    val firstDayCapped: Boolean = false
) {
    val movedUp: Boolean get() = counted && passed && (levelAfter > levelBefore || newlyMemorized)
}

/**
 * The schedule (#363). Only a passage that's due counts, so practicing early or "again" can't
 * skip the spacing; the rest is extra practice. A game easier than the passage's level never
 * counts, and one harder than it can move the passage up but never down.
 *
 * - Pass: up one level (to at most [MAX_MEMORY_LEVEL]), next review after [REVIEW_INTERVAL_DAYS].
 * - Fail: down one level, back tomorrow. A Memorized passage that fails is Learning again, at 4.
 * - Memorized: "Type it from memory" passed at the top level on [PASSES_TO_MEMORIZE] different
 *   days. [MemoryVerse.correctStreak] counts those passes: it starts again at 0 whenever the level
 *   changes, so it's the passes at the current level.
 * - First day (#442): when [firstDay] (the verse was [startsFirstDay] when the practice began),
 *   each game passed that's at least as hard as its level raises it one more, up to
 *   [FIRST_DAY_MAX_LEVEL], even though it's no longer due; its first review is then tomorrow.
 *   A lot of practice at first helps learn a verse, and spacing the reviews out makes it stay,
 *   so the climb stops well short of Memorized, which still needs the typing passes above.
 */
fun applyPracticeResult(
    verse: MemoryVerse,
    game: PracticeGame,
    passed: Boolean,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
    firstDay: Boolean = false
): PracticeOutcome {
    val levelGame = gameForProgress(verse)
    val level = verse.level.coerceIn(0, MAX_MEMORY_LEVEL)
    val counts = game != PracticeGame.WHICH_REFERENCE && isDueToday(verse, nowMillis, timeZone) &&
        (game == levelGame || (passed && game.level > levelGame.level))
    val now = formatIsoTimestamp(nowMillis)
    if (!counts) {
        // Only on the day it started: a practice left open past midnight plays by the usual rules.
        val climbs = firstDay && passed && verse.status != MemoryStatus.MEMORIZED && game.level >= level &&
            verse.lastPracticedAt?.let(::parseIsoTimestamp)
                ?.let { startOfDay(it, 0, timeZone) == startOfDay(nowMillis, 0, timeZone) } == true
        if (!climbs || level >= FIRST_DAY_MAX_LEVEL) {
            return PracticeOutcome(passed, counted = false, level, level, newlyMemorized = false, progress = null, firstDayCapped = climbs)
        }
        val progress = MemoryProgressDto(
            status = MemoryStatus.LEARNING.name,
            level = level + 1,
            nextReviewAt = formatIsoTimestamp(startOfDay(nowMillis, FIRST_REVIEW_DAYS, timeZone)),
            lastPracticedAt = now,
            correctStreak = 0,
            memorizedAt = null,
            progressAt = now
        )
        return PracticeOutcome(passed, counted = true, level, level + 1, newlyMemorized = false, progress, reviewInDays = FIRST_REVIEW_DAYS)
    }

    val wasMemorized = verse.status == MemoryStatus.MEMORIZED
    val progress = if (passed) {
        val newLevel = (level + 1).coerceAtMost(MAX_MEMORY_LEVEL)
        val atTop = level == MAX_MEMORY_LEVEL && game == PracticeGame.TYPE_FROM_MEMORY
        // Another day's pass at the top: the same day's can't happen (a pass sets the next
        // review weeks away), but a clock change could, so it's checked.
        val newDay = verse.lastPracticedAt?.let(::parseIsoTimestamp)
            ?.let { startOfDay(it, 0, timeZone) != startOfDay(nowMillis, 0, timeZone) } ?: true
        val streak = when {
            newLevel != level -> 0
            atTop && newDay -> verse.correctStreak + 1
            else -> verse.correctStreak
        }
        val memorized = wasMemorized || (atTop && streak >= PASSES_TO_MEMORIZE)
        MemoryProgressDto(
            status = (if (memorized) MemoryStatus.MEMORIZED else MemoryStatus.LEARNING).name,
            level = newLevel,
            nextReviewAt = formatIsoTimestamp(startOfDay(nowMillis, REVIEW_INTERVAL_DAYS[level], timeZone)),
            lastPracticedAt = now,
            correctStreak = streak,
            memorizedAt = if (memorized) verse.memorizedAt ?: now else null,
            progressAt = now
        )
    } else {
        val newLevel = (if (wasMemorized) MAX_MEMORY_LEVEL else level) - 1
        MemoryProgressDto(
            status = MemoryStatus.LEARNING.name,
            level = newLevel.coerceAtLeast(0),
            nextReviewAt = formatIsoTimestamp(startOfDay(nowMillis, RETRY_INTERVAL_DAYS, timeZone)),
            lastPracticedAt = now,
            correctStreak = 0,
            memorizedAt = null,
            progressAt = now
        )
    }
    return PracticeOutcome(
        passed = passed,
        counted = true,
        levelBefore = level,
        levelAfter = progress.level,
        newlyMemorized = !wasMemorized && progress.status == MemoryStatus.MEMORIZED.name,
        progress = progress,
        reviewInDays = if (passed) REVIEW_INTERVAL_DAYS[level] else RETRY_INTERVAL_DAYS
    )
}

/**
 * Whether a practice starting now is [verse]'s first day (#442): it's due and still at level 0,
 * new or back at the start. Decided when the practice begins, since its first game moves it up.
 */
fun startsFirstDay(verse: MemoryVerse, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
    verse.status != MemoryStatus.MEMORIZED && verse.level == 0 && isDueToday(verse, nowMillis, timeZone)

/** Days from today until [verse]'s next review (0 when it's due), or null if it has none. */
fun daysUntilReview(verse: MemoryVerse, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int? {
    val next = verse.nextReviewAt?.let(::parseIsoTimestamp) ?: return null
    val days = (startOfDay(next, 0, timeZone) - startOfDay(nowMillis, 0, timeZone)) / (24 * 60 * 60 * 1000.0)
    // Rounded: a day with a clock change is an hour shorter or longer.
    return Math.round(days).toInt().coerceAtLeast(0)
}

/** [verse] with [progress] applied, as the database now has it. */
fun MemoryVerse.withProgress(progress: MemoryProgressDto): MemoryVerse = copy(
    status = MemoryStatus.fromStored(progress.status),
    level = progress.level,
    nextReviewAt = progress.nextReviewAt,
    lastPracticedAt = progress.lastPracticedAt,
    correctStreak = progress.correctStreak,
    memorizedAt = progress.memorizedAt,
    progressAt = progress.progressAt
)

/** Local midnight [plusDays] days after the day [millis] falls on. */
internal fun startOfDay(millis: Long, plusDays: Int, timeZone: TimeZone): Long =
    Calendar.getInstance(timeZone).apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, plusDays)
    }.timeInMillis

/** One page of the practice feed: a passage and its game, or the summary at the end. */
sealed interface PracticePage {
    data class Game(val verseLocalId: Long, val game: PracticeGame, val bonus: Boolean = false) : PracticePage
    data object Summary : PracticePage
}

/**
 * The feed for [verses] (already in the order to practice them). Mixed gives each passage its
 * level's game and adds one "Which reference?" bonus round at the end, on a passage already past
 * the first level when there is one, if [canAskReference] says there are enough choices for it.
 * [learn] is "Learn this verse" (#442): every passage starts at the first game, to play all six
 * in a row, with no bonus round.
 */
fun buildPracticePages(
    verses: List<MemoryVerse>,
    choice: PracticeChoice,
    random: Random,
    learn: Boolean = false,
    canAskReference: (MemoryVerse) -> Boolean
): List<PracticePage> {
    val pages = mutableListOf<PracticePage>()
    verses.forEach { verse ->
        pages += PracticePage.Game(verse.localId, if (learn) PRACTICE_LADDER.first() else choice.game ?: gameForProgress(verse))
    }
    if (choice.game == null && !learn && verses.size >= 2) {
        val candidates = verses.filter(canAskReference)
        val bonus = candidates.filter { it.level > 0 || it.status == MemoryStatus.MEMORIZED }.ifEmpty { candidates }
        if (bonus.isNotEmpty()) {
            pages += PracticePage.Game(bonus[random.nextInt(bonus.size)].localId, PracticeGame.WHICH_REFERENCE, bonus = true)
        }
    }
    if (pages.isNotEmpty()) pages += PracticePage.Summary
    return pages
}

/**
 * The daily streak (#363): days in a row with at least one game played. [lastDay] and [today]/
 * [yesterday] are day keys ([com.application.bibleapp.data.repository.dailyVerseDateKey]).
 */
data class PracticeStreak(val lastDay: String?, val days: Int) {
    /** The streak as of [today]: still running if the last practice was today or yesterday. */
    fun current(today: String, yesterday: String): Int = if (lastDay == today || lastDay == yesterday) days else 0

    /** After practicing on [today]. */
    fun practiced(today: String, yesterday: String): PracticeStreak = when (lastDay) {
        today -> this
        yesterday -> PracticeStreak(today, days + 1)
        else -> PracticeStreak(today, 1)
    }
}

/**
 * The passages that began their first day ([startsFirstDay]) on [day], a day key (#481). A
 * practice decides the first day when it starts, but its first game moves the passage off level 0,
 * so a practice opened again later that day couldn't tell it from a passage that dropped a level
 * after a failed review. Kept on the device for that one day; [applyPracticeResult] still checks
 * the day and stops at [FIRST_DAY_MAX_LEVEL].
 */
data class FirstDayVerses(val day: String?, val ids: Set<Long>) {
    /** The passages on their first day as of [today]: none once the day has changed. */
    fun on(today: String): Set<Long> = if (day == today) ids else emptySet()

    /**
     * A practice starting [nowMillis] on [today] with [verses]: the ones on their first day
     * (remembered, or [startsFirstDay] now), and this record with the new ones added.
     */
    fun starting(
        verses: List<MemoryVerse>,
        today: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Set<Long>, FirstDayVerses> {
        val remembered = on(today)
        val started = verses.filter { startsFirstDay(it, nowMillis, timeZone) }.map { it.localId }.toSet()
        val now = verses.map { it.localId }.filter { it in remembered || it in started }.toSet()
        return now to FirstDayVerses(today, remembered + started)
    }
}

/** "Which reference?" asks one of two ways round. */
enum class ReferenceQuestion { PICK_REFERENCE, PICK_TEXT }

/** How many wrong choices "Which reference?" shows next to the right one. */
const val REFERENCE_DECOYS = 3

/**
 * The wrong choices for "Which reference?" on [target]: other passages on the Memorize list
 * first, then passages of the same length elsewhere in its chapter (not overlapping it, so their
 * text differs), up to [REFERENCE_DECOYS]. [usable] says whether a passage can be shown (its text
 * is on the device). [chapterVerses] is how many verses the target's chapter has. Fewer than
 * [REFERENCE_DECOYS] means the round can't be played.
 */
fun referenceDecoys(
    target: MemoryPassage,
    others: List<MemoryPassage>,
    chapterVerses: Int,
    random: Random,
    usable: (MemoryPassage) -> Boolean
): List<MemoryPassage> {
    val fromList = others
        .filter { it != target && usable(it) }
        .distinct()
        .shuffled(random)
    val length = target.verseEnd - target.verseStart + 1
    val nearby = (1..(chapterVerses - length + 1))
        .map { start -> MemoryPassage(target.bookId, target.chapter, start, start + length - 1) }
        .filter { it.verseEnd < target.verseStart || it.verseStart > target.verseEnd }
        .filter { it !in fromList && usable(it) }
        .shuffled(random)
    return (fromList + nearby).take(REFERENCE_DECOYS)
}

val MemoryVerse.passage: MemoryPassage get() = MemoryPassage(bookId, chapter, verseStart, verseEnd)

/**
 * How many finished plays of a game still show its one-line hint (#476). After that the game's
 * "How to play" button is enough: a hint you no longer need is in the way.
 */
const val GAME_HINT_PLAYS = 3

/** Whether a game played [plays] times before still shows its one-line hint (#476). */
fun showsGameHint(plays: Int): Boolean = plays < GAME_HINT_PLAYS
