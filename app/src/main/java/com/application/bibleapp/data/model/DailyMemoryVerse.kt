package com.application.bibleapp.data.model

import com.application.bibleapp.utils.parseIsoTimestamp
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/*
 * Today's verse to memorize (#502): one passage a day from the person's own Memorize list, with
 * one game for it, and the rest of the list below it in the practice feed. Kept free of Android
 * so the rules are unit-tested (DailyMemoryVerseTest).
 *
 * One verse is due a day (#583): today's, until it passes a game, and an earlier day's that
 * never did. The rest of the list waits for its turn to be today's verse, in the schedule's
 * order (#363); playing it is extra practice. Each passage keeps the last day it was today's
 * verse and whether it passed since ([MemoryVerse.dailyDay], [MemoryVerse.dailyPassed]), synced
 * with its progress, so the account's devices agree on what's due. The server merges the pair
 * on its own: the later day wins, and on the same day a pass (api_contract.md decision 23).
 */

/**
 * Whether [this] passage is due (#583): it was today's verse on some day ([MemoryVerse.dailyDay])
 * and hasn't passed a game since. Today's verse is due until it passes; one missed on its day
 * stays due until it does. Everywhere that says "due" goes by this: the practice feed, the
 * counts, Home's badge, Library's sort, the widget and the reminder.
 */
fun MemoryVerse.isDue(): Boolean = dailyDay != null && !dailyPassed

/** [nowMillis]'s local day as [MemoryVerse.dailyDay] keeps it: an ISO [practiceDayKey]. */
fun dailyDayOf(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
    practiceDayKey(Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis })

/** The order two devices agree on for the same passages: by book, chapter and verses. */
private val passageOrder = compareBy<MemoryVerse>({ it.bookId }, { it.chapter }, { it.verseStart }, { it.verseEnd })

/**
 * Today's pick, saved so it's the same all day, also after a restart. [day] is a
 * [dailyVerseDateKey][com.application.bibleapp.data.repository.dailyVerseDateKey];
 * [previousLocalId] is the day before's, kept so a re-pick later the same day (today's passage
 * was removed) still avoids it. [done] is true once today's passage has passed a game today.
 */
data class DailyMemoryPick(val day: String, val localId: Long, val previousLocalId: Long?, val done: Boolean = false)

/**
 * Today's passage. [stored] is kept while it's from [today] and still on the list, whatever
 * practice has done to the schedule since; it's done once its passage has passed today on any
 * device ([MemoryVerse.dailyPassed], #583). Next, a passage another of the account's devices
 * already made today's verse, synced in (#583), so both show the same one. Otherwise a new pick,
 * by the review schedule (#363), since it's what makes verses stick:
 * 1. a passage whose review date has come: the oldest review day first, then the lowest level;
 * 2. if none has, the nearest review day, then the lowest level, so there's always one;
 * 3. never one still due from an earlier day ([isDue]): it's due anyway, so today's is another
 *    when the list has one;
 * 4. never the day before's when the list has another;
 * 5. a random pick, seeded by the day, only breaks ties, among the passages in [passageOrder],
 *    so two devices with the same list pick the same one.
 * Null for an empty list. The caller records the pick on its passage ([dailyMarkFor]).
 */
fun pickDailyMemoryVerse(
    verses: List<MemoryVerse>,
    today: String,
    stored: DailyMemoryPick?,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): DailyMemoryPick? {
    if (verses.isEmpty()) return null
    val day = dailyDayOf(nowMillis, timeZone)
    if (stored != null && stored.day == today) {
        val kept = verses.firstOrNull { it.localId == stored.localId }
        if (kept != null) return if (!stored.done && kept.dailyDay == day && kept.dailyPassed) stored.copy(done = true) else stored
    }
    // A new day: avoid the last one. The same day (its passage was removed): still avoid the one
    // before it, as the first pick today did.
    val previous = if (stored?.day == today) stored.previousLocalId else stored?.localId
    verses.filter { it.dailyDay == day }.minWithOrNull(passageOrder)?.let { pickedElsewhere ->
        return DailyMemoryPick(today, pickedElsewhere.localId, previous, done = pickedElsewhere.dailyPassed)
    }
    val yesterday = practiceDayMinus(day, 1)
    val notOwed = verses.filterNot { it.isDue() }.ifEmpty { verses }
    val candidates = notOwed.filter { it.localId != previous && it.dailyDay != yesterday }.ifEmpty { notOwed }
    val due = candidates.filter { isReviewDue(it, nowMillis, timeZone) }
    val pool = due.ifEmpty { candidates }
    // By day, not by the hour a review was set: two passages due the same day are a tie.
    val reviewDay = { v: MemoryVerse ->
        startOfDay(parseIsoTimestamp(v.nextReviewAt ?: v.createdAt) ?: 0L, 0, timeZone)
    }
    val first = pool.minWith(compareBy<MemoryVerse>(reviewDay).thenBy(::levelForOrder))
    val tied = pool.filter { reviewDay(it) == reviewDay(first) && levelForOrder(it) == levelForOrder(first) }
        .sortedWith(passageOrder)
    val picked = tied[Random(today.hashCode()).nextInt(tied.size)]
    return DailyMemoryPick(today, picked.localId, previous)
}

/**
 * What [verse], today's passage by [pick], should record (#583): today as its [MemoryVerse.dailyDay],
 * and passed once the pick is done (passed here, or on another device, [doneOnAnyDevice]).
 * Null when it already says so. [day] is today's [dailyDayOf].
 */
fun dailyMarkFor(verse: MemoryVerse, pick: DailyMemoryPick, day: String): Pair<String, Boolean>? {
    val passed = (verse.dailyDay == day && verse.dailyPassed) || pick.done
    return if (verse.dailyDay == day && verse.dailyPassed == passed) null else day to passed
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
 * The daily feed (#502): today's passage first, then the earlier days' that are still due
 * ([isDue], #583), the oldest first, then the rest of the list, lowest level first. The rest
 * isn't due, so playing it is extra practice and leaves its level alone.
 */
fun dailyFeedOrder(
    verses: List<MemoryVerse>,
    todayLocalId: Long,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): List<MemoryVerse> {
    val today = verses.firstOrNull { it.localId == todayLocalId } ?: return emptyList()
    val others = verses.filter { it.localId != todayLocalId }
    val (due, rest) = others.partition { it.isDue() }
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
enum class DailyVerseStatus { DONE, DUE }

/**
 * Done for today once it has passed, else due: today's verse is always due until then (#583),
 * whatever its review date, since it's the one verse a day.
 */
fun dailyVerseStatus(done: Boolean): DailyVerseStatus = if (done) DailyVerseStatus.DONE else DailyVerseStatus.DUE
