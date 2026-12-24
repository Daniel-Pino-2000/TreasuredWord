package com.application.bibleapp.data.model

import com.application.bibleapp.utils.parseIsoTimestamp
import java.util.TimeZone
import kotlin.random.Random

/*
 * Today's verse to memorize (#502): one passage a day from the person's own Memorize list, with
 * one game for it, and the rest of the list below it in the practice feed. Kept free of Android
 * so the rules are unit-tested (DailyMemoryVerseTest).
 */

/**
 * Today's pick, saved so it's the same all day, also after a restart. [day] is a
 * [dailyVerseDateKey][com.application.bibleapp.data.repository.dailyVerseDateKey];
 * [previousLocalId] is the day before's, kept so a re-pick later the same day (today's passage
 * was removed) still avoids it. [done] is true once today's passage has passed a game today.
 */
data class DailyMemoryPick(val day: String, val localId: Long, val previousLocalId: Long?, val done: Boolean = false)

/**
 * Today's passage. [stored] is kept while it's from [today] and still on the list, whatever
 * practice has done to the schedule since. Otherwise a new pick, by the review schedule (#363),
 * since it's what makes verses stick:
 * 1. a passage due today or overdue: the oldest review day first, then the lowest level;
 * 2. if none is due, the nearest review day, then the lowest level, so there's always one;
 * 3. never the day before's when the list has another;
 * 4. a random pick, seeded by the day, only breaks ties.
 * Null for an empty list.
 */
fun pickDailyMemoryVerse(
    verses: List<MemoryVerse>,
    today: String,
    stored: DailyMemoryPick?,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): DailyMemoryPick? {
    if (verses.isEmpty()) return null
    if (stored != null && stored.day == today && verses.any { it.localId == stored.localId }) return stored
    // A new day: avoid the last one. The same day (its passage was removed): still avoid the one
    // before it, as the first pick today did.
    val previous = if (stored?.day == today) stored.previousLocalId else stored?.localId
    val candidates = verses.filter { it.localId != previous }.ifEmpty { verses }
    val due = candidates.filter { isDueToday(it, nowMillis, timeZone) }
    val pool = due.ifEmpty { candidates }
    // By day, not by the hour a review was set: two passages due the same day are a tie.
    val reviewDay = { v: MemoryVerse ->
        startOfDay(parseIsoTimestamp(v.nextReviewAt ?: v.createdAt) ?: 0L, 0, timeZone)
    }
    val first = pool.minWith(compareBy<MemoryVerse>(reviewDay).thenBy(::levelForOrder))
    val tied = pool.filter { reviewDay(it) == reviewDay(first) && levelForOrder(it) == levelForOrder(first) }
        .sortedBy { it.localId }
    val picked = tied[Random(today.hashCode()).nextInt(tied.size)]
    return DailyMemoryPick(today, picked.localId, previous)
}

/**
 * [this] pick, marked done when today already counts for the streak on another of the account's
 * devices (#559). The pick and its [DailyMemoryPick.done] flag are kept per device, but a day
 * only reaches [PracticeDays] when today's verse passes a game (#502), and those days sync
 * (#462), so [practiceToday] in them means the day's verse was done somewhere. Two devices can
 * pick different passages (ties are broken by local ids); the daily goal is one verse a day for
 * the account, as the shared streak counts it, so either pass marks both done. [today] is a
 * dailyVerseDateKey and [practiceToday] a [practiceDayKey] for the same local day.
 */
fun DailyMemoryPick.doneOnAnyDevice(today: String, practiceDays: PracticeDays, practiceToday: String): DailyMemoryPick =
    if (!done && day == today && practiceToday in practiceDays.all) copy(done = true) else this

/** A passage's level for ordering: Memorized counts as above the top level. */
private fun levelForOrder(verse: MemoryVerse): Int =
    if (verse.status == MemoryStatus.MEMORIZED) MAX_MEMORY_LEVEL + 1 else verse.level

/**
 * The daily feed (#502): today's passage first, then the other passages that are due (the one
 * that most needs it first, as Practice does), then the rest of the list, lowest level first.
 * The rest isn't due, so playing it is extra practice and leaves its level alone.
 */
fun dailyFeedOrder(
    verses: List<MemoryVerse>,
    todayLocalId: Long,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): List<MemoryVerse> {
    val today = verses.firstOrNull { it.localId == todayLocalId } ?: return emptyList()
    val others = verses.filter { it.localId != todayLocalId }
    val (due, rest) = others.partition { isDueToday(it, nowMillis, timeZone) }
    return listOf(today) + due.sortedFor(MemorySort.DUE) +
        rest.sortedWith(compareBy(::levelForOrder).thenBy { parseIsoTimestamp(it.nextReviewAt ?: it.createdAt) ?: 0L })
}

/**
 * The days since 1970 of the local day [millis] falls on: a day number for things that take
 * turns by day, such as a Memorized passage's game ([gameForProgress]).
 */
fun localEpochDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val midnight = startOfDay(millis, 0, timeZone)
    return Math.floorDiv(midnight + timeZone.getOffset(midnight), DAY_MILLIS)
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000

/**
 * Today's passage and whether it's done for today, for whoever shows it: the Memorize tab's
 * card (#502), the widget (#463) and Home's tile (#525), so all three show the same verse.
 */
data class TodaysMemoryVerse(val verse: MemoryVerse, val done: Boolean)

/** [pick]'s passage from [verses]; null with no pick, or once its passage is off the list. */
fun todaysMemoryVerse(verses: List<MemoryVerse>, pick: DailyMemoryPick?, today: String): TodaysMemoryVerse? {
    pick ?: return null
    val verse = verses.firstOrNull { it.localId == pick.localId } ?: return null
    return TodaysMemoryVerse(verse, done = pick.day == today && pick.done)
}

/** Where today's passage stands, as the widget's chip (#463) and Home's tile (#525) say it. */
enum class DailyVerseStatus { DONE, DUE, MEMORIZED, NEXT_REVIEW, NONE }

/**
 * Done for today once it has passed, else due today, Memorized, or the day of its next review;
 * [DailyVerseStatus.NONE] for a passage with no review set that isn't due.
 */
fun dailyVerseStatus(
    verse: MemoryVerse,
    done: Boolean,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): DailyVerseStatus = when {
    done -> DailyVerseStatus.DONE
    isDueToday(verse, nowMillis, timeZone) -> DailyVerseStatus.DUE
    verse.status == MemoryStatus.MEMORIZED -> DailyVerseStatus.MEMORIZED
    verse.nextReviewAt != null -> DailyVerseStatus.NEXT_REVIEW
    else -> DailyVerseStatus.NONE
}
