package com.application.bibleapp.data.model

import com.application.bibleapp.utils.formatIsoTimestamp
import com.application.bibleapp.utils.parseIsoTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import kotlin.random.Random

/** The Memorize practice schedule, Mixed mode's games, the streak and "Which reference?" (#363). */
class MemoryPracticeTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 24 * 60 * 60 * 1000L
    private val now = parseIsoTimestamp("2026-11-22T15:30:00Z")!!

    private fun verse(
        id: Long = 1,
        status: MemoryStatus = MemoryStatus.NEW,
        level: Int = 0,
        nextReviewAt: String? = null,
        lastPracticedAt: String? = null,
        correctStreak: Int = 0,
        memorizedAt: String? = null
    ) = MemoryVerse(
        localId = id, remoteId = null, versionId = "kjv", bookId = 43, chapter = 3, verseStart = id.toInt(), verseEnd = id.toInt(),
        status = status, level = level, nextReviewAt = nextReviewAt, lastPracticedAt = lastPracticedAt,
        correctStreak = correctStreak, memorizedAt = memorizedAt,
        createdAt = "2026-11-01T00:00:00Z", updatedAt = "2026-11-01T00:00:00Z"
    )

    private fun play(v: MemoryVerse, passed: Boolean, at: Long, game: PracticeGame = gameForProgress(v)) =
        applyPracticeResult(v, game, passed, at, utc)

    @Test
    fun `Mixed gives each level its game, and a Memorized passage the typing proof`() {
        // The new ladder (#479): stored levels keep their meaning, only the game for each changes.
        val ladder = listOf(
            PracticeGame.FILL_THE_GAPS, PracticeGame.PUT_IN_ORDER, PracticeGame.UNSCRAMBLE,
            PracticeGame.LAMP, PracticeGame.LAMP_ALL, PracticeGame.TYPE_FROM_MEMORY
        )
        assertEquals(PracticeGame.FILL_THE_GAPS, gameForProgress(verse(level = 0)))
        (0..MAX_MEMORY_LEVEL).forEach { level ->
            assertEquals("$level", ladder[level], gameForProgress(verse(status = MemoryStatus.LEARNING, level = level)))
        }
        assertEquals(ladder, PRACTICE_LADDER)
        assertEquals(PracticeGame.TYPE_FROM_MEMORY, gameForProgress(verse(status = MemoryStatus.MEMORIZED, level = 5)))
    }

    @Test
    fun `a Memorized passage's games take turns by day, and level 5 keeps the typing proof (#502)`() {
        val memorized = verse(id = 1, status = MemoryStatus.MEMORIZED, level = 5)
        val today = localEpochDay(now, utc)
        // Three days in a row play the three top games, each once.
        val games = (0L..2L).map { gameForProgress(memorized, epochDay = today + it) }
        assertEquals(TOP_LEVEL_GAMES.toSet(), games.toSet())
        assertEquals(
            setOf(PracticeGame.UNSCRAMBLE, PracticeGame.LAMP_ALL, PracticeGame.TYPE_FROM_MEMORY),
            TOP_LEVEL_GAMES.toSet()
        )
        // The same all day.
        assertEquals(gameForProgress(memorized, epochDay = today), gameForProgress(memorized, epochDay = localEpochDay(now + 3 * 60 * 60 * 1000L, utc)))
        // Lamp can't be played: Unscramble in its place (#478).
        val lampDay = (0L..2L).map { today + it }.first { gameForProgress(memorized, epochDay = it) == PracticeGame.LAMP_ALL }
        assertEquals(PracticeGame.UNSCRAMBLE, gameForProgress(memorized, lampPlayable = false, epochDay = lampDay))
        // Not yet Memorized: Type it from memory, the way to Memorized, every day.
        (0L..2L).forEach { assertEquals(PracticeGame.TYPE_FROM_MEMORY, gameForProgress(verse(status = MemoryStatus.LEARNING, level = 5), epochDay = today + it)) }
    }

    @Test
    fun `any of a Memorized passage's games counts when it's due (#502)`() {
        val due = verse(status = MemoryStatus.MEMORIZED, level = 5, nextReviewAt = "2026-11-22T00:00:00Z", memorizedAt = "2026-10-01T00:00:00Z")
        TOP_LEVEL_GAMES.forEach { game ->
            val pass = play(due, passed = true, at = now, game = game)
            assertTrue("$game", pass.counted)
            assertEquals(MemoryStatus.MEMORIZED.name, pass.progress?.status)
            val fail = play(due, passed = false, at = now, game = game)
            assertTrue("$game", fail.counted)
            assertEquals(4, fail.levelAfter)
        }
        // Easier games still don't count.
        assertFalse(play(due, passed = true, at = now, game = PracticeGame.PUT_IN_ORDER).counted)
    }

    @Test
    fun `the daily feed puts a done page after today's passage, and its games take turns (#502)`() {
        val verses = listOf(verse(1), verse(2, status = MemoryStatus.MEMORIZED, level = 5))
        val pages = buildPracticePages(verses, PracticeChoice(null), Random(1), epochDay = 0L, daily = true) { false }
        assertEquals(PracticePage.Game(1, PracticeGame.FILL_THE_GAPS), pages[0])
        assertEquals(PracticePage.DailyDone, pages[1])
        assertEquals(PracticePage.Game(2, gameForProgress(verses[1], epochDay = 0L)), pages[2])
        assertEquals(PracticePage.Summary, pages.last())
        assertFalse(PracticePage.DailyDone in buildPracticePages(verses, PracticeChoice(null), Random(1)) { false })
    }

    @Test
    fun `Read and listen introduces a new passage and every one in Learn this verse, and isn't a game`() {
        assertTrue(showsIntroduction(verse(), PracticeGame.FILL_THE_GAPS, learn = false))
        // Whatever game was picked for the practice, but never before Which reference?
        assertTrue(showsIntroduction(verse(), PracticeGame.TYPE_FROM_MEMORY, learn = false))
        assertFalse(showsIntroduction(verse(), PracticeGame.WHICH_REFERENCE, learn = false))
        // Once practiced it's not new, even back at level 0 after a failed review.
        val practiced = verse(status = MemoryStatus.LEARNING, level = 0, lastPracticedAt = formatIsoTimestamp(now - day))
        assertFalse(showsIntroduction(practiced, PracticeGame.FILL_THE_GAPS, learn = false))
        assertFalse(showsIntroduction(verse(status = MemoryStatus.LEARNING, level = 3), PracticeGame.LAMP, learn = false))
        assertTrue(showsIntroduction(verse(status = MemoryStatus.LEARNING, level = 3), PracticeGame.FILL_THE_GAPS, learn = true))
        // No game checks itself any more (#479): every one on the ladder is a real check.
        assertEquals(6, PRACTICE_LADDER.size)
        assertEquals(setOf("FILL_THE_GAPS", "PUT_IN_ORDER", "UNSCRAMBLE", "LAMP", "LAMP_ALL", "TYPE_FROM_MEMORY", "WHICH_REFERENCE"),
            PracticeGame.entries.map { it.name }.toSet())
    }

    @Test
    fun `a stored game that no longer exists falls back to Mixed`() {
        assertNull(PracticeGame.fromStored("FIRST_LETTERS"))
        assertNull(PracticeGame.fromStored("FADING_WORDS"))
        assertNull(PracticeGame.fromStored("READ_AND_LISTEN"))
        assertNull(PracticeGame.fromStored(null))
        assertEquals(PracticeGame.LAMP_ALL, PracticeGame.fromStored("LAMP_ALL"))
    }

    @Test
    fun `a new passage is due, and a review date is due all of its day`() {
        assertTrue(isReviewDue(verse(), now, utc))
        assertTrue(isReviewDue(verse(nextReviewAt = "2026-11-22T23:00:00Z"), now, utc))
        assertTrue(isReviewDue(verse(nextReviewAt = "2026-11-20T00:00:00Z"), now, utc))
        assertFalse(isReviewDue(verse(nextReviewAt = "2026-11-23T00:00:00Z"), now, utc))
        assertFalse(isReviewDue(verse(status = MemoryStatus.MEMORIZED, level = 5), now, utc))
    }

    @Test
    fun `passing moves up a level with reviews after 1, 2, 4, 7, 14 then 30 days`() {
        var v = verse()
        var at = now
        val expectedDays = listOf(1, 2, 4, 7, 14, 30)
        for ((level, days) in expectedDays.withIndex()) {
            val outcome = play(v, passed = true, at = at)
            assertTrue("level $level counts", outcome.counted)
            val progress = outcome.progress!!
            assertEquals((level + 1).coerceAtMost(MAX_MEMORY_LEVEL), progress.level)
            // The next review is local midnight that many days on.
            val next = parseIsoTimestamp(progress.nextReviewAt!!)!!
            assertEquals(startOfDay(at, days, utc), next)
            v = v.withProgress(progress)
            at = next + 9 * 60 * 60 * 1000L // practiced at 9:00 on the day it's due
        }
        // Six passes: level 5, with one pass of the typing game there. Not Memorized yet.
        assertEquals(MemoryStatus.LEARNING, v.status)
        assertEquals(1, v.correctStreak)
    }

    @Test
    fun `a passage is Memorized after passing the typing game at level 5 on two different days`() {
        val atTop = verse(status = MemoryStatus.LEARNING, level = 5, nextReviewAt = formatIsoTimestamp(now - day))
        val first = play(atTop, passed = true, at = now)
        assertFalse(first.newlyMemorized)
        assertEquals(1, first.progress!!.correctStreak)

        val later = atTop.withProgress(first.progress!!)
        val dueAt = parseIsoTimestamp(later.nextReviewAt!!)!!
        val second = play(later, passed = true, at = dueAt + 1000)
        assertTrue(second.newlyMemorized)
        assertTrue(second.movedUp)
        assertEquals(MemoryStatus.MEMORIZED.name, second.progress!!.status)
        assertNotNull(second.progress!!.memorizedAt)
        // It still comes back in about a month.
        assertEquals(startOfDay(dueAt + 1000, 30, utc), parseIsoTimestamp(second.progress!!.nextReviewAt!!))
    }

    @Test
    fun `the same day's second pass at the top doesn't count as another day`() {
        val atTop = verse(status = MemoryStatus.LEARNING, level = 5, correctStreak = 1, lastPracticedAt = formatIsoTimestamp(now - 60_000))
        val outcome = play(atTop, passed = true, at = now)
        assertFalse(outcome.newlyMemorized)
        assertEquals(1, outcome.progress!!.correctStreak)
    }

    @Test
    fun `failing moves down a level and brings it back tomorrow`() {
        val v = verse(status = MemoryStatus.LEARNING, level = 3, correctStreak = 0, nextReviewAt = formatIsoTimestamp(now - day))
        val outcome = play(v, passed = false, at = now)
        assertTrue(outcome.counted)
        assertEquals(2, outcome.progress!!.level)
        assertEquals(startOfDay(now, 1, utc), parseIsoTimestamp(outcome.progress!!.nextReviewAt!!))
        assertFalse(outcome.movedUp)
    }

    @Test
    fun `a Memorized passage that fails its review is Learning again at level 4`() {
        val v = verse(status = MemoryStatus.MEMORIZED, level = 5, correctStreak = 2, memorizedAt = "2026-10-01T00:00:00Z", nextReviewAt = formatIsoTimestamp(now - day))
        val outcome = play(v, passed = false, at = now)
        assertEquals(MemoryStatus.LEARNING.name, outcome.progress!!.status)
        assertEquals(4, outcome.progress!!.level)
        assertNull(outcome.progress!!.memorizedAt)
    }

    @Test
    fun `practicing before it's due is extra practice that changes nothing`() {
        val v = verse(status = MemoryStatus.LEARNING, level = 2, nextReviewAt = formatIsoTimestamp(now + 3 * day))
        val pass = play(v, passed = true, at = now)
        val fail = play(v, passed = false, at = now)
        assertFalse(pass.counted)
        assertNull(pass.progress)
        assertFalse(fail.counted)
        assertNull(fail.progress)
    }

    @Test
    fun `a passage waiting for its turn as today's verse is extra practice, even past its review date (#583)`() {
        val v = verse(status = MemoryStatus.LEARNING, level = 2, nextReviewAt = formatIsoTimestamp(now - 2 * day))
        val waiting = applyPracticeResult(v, gameForProgress(v), passed = true, nowMillis = now, timeZone = utc, dailyDue = false)
        assertFalse(waiting.counted)
        assertNull(waiting.progress)
        assertFalse(applyPracticeResult(v, gameForProgress(v), passed = false, nowMillis = now, timeZone = utc, dailyDue = false).counted)
        // The same passage as today's verse (or a missed one) moves along the schedule.
        assertEquals(3, applyPracticeResult(v, gameForProgress(v), passed = true, nowMillis = now, timeZone = utc, dailyDue = true).levelAfter)
    }

    @Test
    fun `an easier game never counts, and a harder one moves up but never down`() {
        val v = verse(status = MemoryStatus.LEARNING, level = 3, nextReviewAt = formatIsoTimestamp(now - day))
        assertFalse(play(v, passed = true, at = now, game = PracticeGame.FILL_THE_GAPS).counted)
        val harder = play(v, passed = true, at = now, game = PracticeGame.TYPE_FROM_MEMORY)
        assertTrue(harder.counted)
        assertEquals(4, harder.progress!!.level)
        assertFalse(play(v, passed = false, at = now, game = PracticeGame.TYPE_FROM_MEMORY).counted)
        assertFalse(play(v, passed = true, at = now, game = PracticeGame.WHICH_REFERENCE).counted)
    }

    @Test
    fun `on a verse's first day each harder game passed raises it, up to level 3, reviewed tomorrow`() {
        var v = verse()
        assertTrue(startsFirstDay(v, now, utc))
        var at = now
        for ((game, expected) in PRACTICE_LADDER.zip(listOf(1, 2, 3, 3, 3, 3))) {
            val outcome = applyPracticeResult(v, game, passed = true, nowMillis = at, timeZone = utc, firstDay = true)
            assertEquals("$game", expected, outcome.levelAfter)
            outcome.progress?.let { progress ->
                assertTrue(outcome.movedUp)
                assertEquals(1, outcome.reviewInDays)
                assertEquals(startOfDay(at, 1, utc), parseIsoTimestamp(progress.nextReviewAt!!))
                v = v.withProgress(progress)
            }
            // Past level 3 it's extra practice, and says why.
            assertEquals("$game", expected == 3 && outcome.progress == null, outcome.firstDayCapped)
            at += 60_000
        }
        assertEquals(MemoryStatus.LEARNING, v.status)
        assertEquals(3, v.level)
        assertFalse(isReviewDue(v, at, utc))
        assertTrue(isReviewDue(v, now + day, utc))
    }

    @Test
    fun `a first day's easier games and fails change nothing after the first game`() {
        val first = play(verse(), passed = true, at = now)
        val v = verse().withProgress(first.progress!!)
        val easier = applyPracticeResult(v, PracticeGame.FILL_THE_GAPS, true, now + 60_000, utc, firstDay = true)
        assertNull(easier.progress)
        val failed = applyPracticeResult(v, PracticeGame.PUT_IN_ORDER, false, now + 60_000, utc, firstDay = true)
        assertNull(failed.progress)
        // A failed first game leaves it at 0, and the next pass still climbs that day.
        val down = verse().withProgress(play(verse(), passed = false, at = now).progress!!)
        val retry = applyPracticeResult(down, PracticeGame.FILL_THE_GAPS, true, now + 60_000, utc, firstDay = true)
        assertEquals(1, retry.levelAfter)
    }

    @Test
    fun `only a due verse at level 0 starts a first day, and only on that day`() {
        assertFalse(startsFirstDay(verse(status = MemoryStatus.LEARNING, level = 1, nextReviewAt = formatIsoTimestamp(now - day)), now, utc))
        assertFalse(startsFirstDay(verse(status = MemoryStatus.LEARNING, level = 0, nextReviewAt = formatIsoTimestamp(now + day)), now, utc))
        assertTrue(startsFirstDay(verse(status = MemoryStatus.LEARNING, level = 0, nextReviewAt = formatIsoTimestamp(now - day)), now, utc))
        // A due day that isn't a first day: one game moves it up, the rest is extra practice.
        val due = verse(status = MemoryStatus.LEARNING, level = 2, nextReviewAt = formatIsoTimestamp(now - day))
        val moved = due.withProgress(play(due, passed = true, at = now).progress!!)
        assertNull(play(moved, passed = true, at = now + 60_000).progress)
        // A first day left open past midnight plays by the usual rules.
        val started = verse().withProgress(play(verse(), passed = true, at = now).progress!!)
        val tomorrow = startOfDay(now, 1, utc) + 60_000
        val nextDay = applyPracticeResult(started, PracticeGame.TYPE_FROM_MEMORY, true, tomorrow, utc, firstDay = true)
        assertEquals(2, nextDay.levelAfter)
        assertEquals(2, nextDay.reviewInDays)
    }

    // #481: a practice left after two games on a verse's first day and opened again that day.
    private fun firstTwoGames(): Pair<MemoryVerse, FirstDayVerses> {
        val (ids, remembered) = FirstDayVerses(null, emptySet()).starting(listOf(verse()), "2026-11-22", now, utc)
        assertEquals(setOf(1L), ids)
        var v = verse()
        for (game in PRACTICE_LADDER.take(2)) {
            v = v.withProgress(applyPracticeResult(v, game, true, now, utc, firstDay = 1L in ids).progress!!)
        }
        assertEquals(2, v.level)
        return v to remembered
    }

    @Test
    fun `a first day left and opened again that day keeps climbing to level 3`() {
        val (v, remembered) = firstTwoGames()
        // It's no longer at level 0 nor due, so only the remembered day says it's a first day.
        assertFalse(startsFirstDay(v, now + 3_600_000, utc))
        val (ids, _) = remembered.starting(listOf(v), "2026-11-22", now + 3_600_000, utc)
        assertEquals(setOf(1L), ids)
        val outcome = applyPracticeResult(v, PRACTICE_LADDER[2], true, now + 3_600_000, utc, firstDay = 1L in ids)
        assertEquals(3, outcome.levelAfter)
    }

    @Test
    fun `the next day a remembered first day is forgotten and the usual rules apply`() {
        val (v, remembered) = firstTwoGames()
        val tomorrow = startOfDay(now, 1, utc) + 60_000
        val (ids, next) = remembered.starting(listOf(v), "2026-11-23", tomorrow, utc)
        assertTrue(ids.isEmpty())
        assertEquals(FirstDayVerses("2026-11-23", emptySet()), next)
        // Due tomorrow: one level for the day, then extra practice.
        val first = applyPracticeResult(v, PRACTICE_LADDER[2], true, tomorrow, utc, firstDay = false)
        assertEquals(3, first.levelAfter)
        val moved = v.withProgress(first.progress!!)
        assertNull(applyPracticeResult(moved, PRACTICE_LADDER[3], true, tomorrow + 60_000, utc, firstDay = false).progress)
    }

    @Test
    fun `a verse that dropped low after a failed review gets no first-day climb`() {
        val due = verse(status = MemoryStatus.LEARNING, level = 2, nextReviewAt = formatIsoTimestamp(now - day),
            lastPracticedAt = formatIsoTimestamp(now - 3 * day))
        val dropped = due.withProgress(play(due, passed = false, at = now).progress!!)
        assertEquals(1, dropped.level)
        // Another verse's first day is remembered; this one isn't on the list.
        val (ids, _) = FirstDayVerses("2026-11-22", setOf(7L)).starting(listOf(dropped), "2026-11-22", now + 60_000, utc)
        assertTrue(ids.isEmpty())
        assertNull(applyPracticeResult(dropped, PRACTICE_LADDER[1], true, now + 60_000, utc, firstDay = 1L in ids).progress)
    }

    @Test
    fun `a first day can't make a verse Memorized, and a not-due one stays put`() {
        val memorized = verse(status = MemoryStatus.MEMORIZED, level = 5, correctStreak = 2, nextReviewAt = formatIsoTimestamp(now + 20 * day),
            lastPracticedAt = formatIsoTimestamp(now - 60_000))
        assertNull(applyPracticeResult(memorized, PracticeGame.TYPE_FROM_MEMORY, true, now, utc, firstDay = true).progress)
        val notDue = verse(status = MemoryStatus.LEARNING, level = 2, nextReviewAt = formatIsoTimestamp(now + 3 * day))
        assertNull(applyPracticeResult(notDue, PracticeGame.TYPE_FROM_MEMORY, true, now, utc).progress)
        assertEquals(3, daysUntilReview(notDue, now, utc))
        assertEquals(0, daysUntilReview(verse(nextReviewAt = formatIsoTimestamp(now - day)), now, utc))
        assertNull(daysUntilReview(verse(), now, utc))
    }

    @Test
    fun `Mixed adds one Which reference bonus round, then the summary`() {
        val verses = listOf(verse(1), verse(2, MemoryStatus.LEARNING, level = 2), verse(3))
        val pages = buildPracticePages(verses, PracticeChoice(null), Random(1)) { true }
        assertEquals(5, pages.size)
        assertEquals(PracticePage.Game(1, PracticeGame.FILL_THE_GAPS), pages[0])
        assertEquals(PracticePage.Game(2, PracticeGame.UNSCRAMBLE), pages[1])
        // The bonus goes to a passage past the first level when there is one.
        assertEquals(PracticePage.Game(2, PracticeGame.WHICH_REFERENCE, bonus = true), pages[3])
        assertEquals(PracticePage.Summary, pages.last())
    }

    @Test
    fun `one chosen game is played on every passage, with no bonus`() {
        val verses = listOf(verse(1), verse(2, MemoryStatus.LEARNING, level = 4))
        val pages = buildPracticePages(verses, PracticeChoice(PracticeGame.LAMP), Random(1)) { true }
        assertEquals(
            listOf(PracticePage.Game(1, PracticeGame.LAMP), PracticePage.Game(2, PracticeGame.LAMP), PracticePage.Summary),
            pages
        )
        assertTrue(buildPracticePages(emptyList(), PracticeChoice(null), Random(1)) { true }.isEmpty())
    }

    @Test
    fun `Learn this verse starts every passage at the first game, with no bonus`() {
        val verses = listOf(verse(1, MemoryStatus.LEARNING, level = 4), verse(2))
        val pages = buildPracticePages(verses, PracticeChoice(null), Random(1), learn = true) { true }
        assertEquals(
            listOf(PracticePage.Game(1, PracticeGame.FILL_THE_GAPS), PracticePage.Game(2, PracticeGame.FILL_THE_GAPS), PracticePage.Summary),
            pages
        )
        // And a pass leads on through all six games.
        assertEquals(PRACTICE_LADDER.drop(1), PRACTICE_LADDER.dropLast(1).map { nextGameAfterPass(it, mixed = true) })
        assertNull(nextGameAfterPass(PracticeGame.TYPE_FROM_MEMORY, mixed = true))
    }

    @Test
    fun `no bonus round without enough choices for it`() {
        val pages = buildPracticePages(listOf(verse(1), verse(2)), PracticeChoice(null), Random(1)) { false }
        assertEquals(3, pages.size)
    }

    @Test
    fun `the streak counts days in a row and breaks after a missed day`() {
        val first = PracticeDays().practiced("2026-11-22")
        assertEquals(PracticeDays(pending = setOf("2026-11-22")), first)
        assertEquals(first, first.practiced("2026-11-22"))
        val second = first.practiced("2026-11-23")
        assertEquals(2, second.streak("2026-11-23"))
        assertEquals("yesterday still counts until today is done", 2, second.streak("2026-11-24"))
        assertEquals(0, second.streak("2026-11-25"))
        assertEquals(1, second.practiced("2026-11-26").streak("2026-11-26"))
    }

    @Test
    fun `the streak runs across month and year ends`() {
        val days = PracticeDays(synced = setOf("2025-12-30", "2025-12-31"), pending = setOf("2026-01-01", "2026-02-28", "2026-03-01"))
        assertEquals(3, days.streak("2026-01-01"))
        assertEquals(2, days.streak("2026-03-01"))
        assertEquals("2024-02-29", previousPracticeDay("2024-03-01"))
    }

    @Test
    fun `a sync keeps the account's days and only what was practiced during it stays unsent`() {
        val sent = setOf("2026-12-16")
        val during = PracticeDays(pending = sent).practiced("2026-12-17")
        val after = during.pushed(sent, serverDays = setOf("2026-12-14", "2026-12-15", "2026-12-16"))
        assertEquals(PracticeDays(synced = setOf("2026-12-14", "2026-12-15", "2026-12-16"), pending = setOf("2026-12-17")), after)
        assertEquals(4, after.streak("2026-12-17"))
        assertEquals(PracticeDays(pending = setOf("2026-12-17")), after.withoutAccountDays())
    }

    @Test
    fun `days older than the kept window are dropped`() {
        val old = practiceDayMinus("2026-12-22", PRACTICE_DAYS_KEPT + 1)
        val days = PracticeDays(synced = setOf(old)).practiced("2026-12-22")
        assertEquals(PracticeDays(pending = setOf("2026-12-22")), days)
    }

    @Test
    fun `the streak from before the sync becomes its days`() {
        // Day 356 of 2026 is December 22; a 3-day streak ending then.
        val days = PracticeDays.fromLegacyStreak("2026-356", 3)
        assertEquals(PracticeDays(pending = setOf("2026-12-20", "2026-12-21", "2026-12-22")), days)
        assertEquals(3, days.streak("2026-12-23"))
        assertEquals(2, PracticeDays.fromLegacyStreak("2026-1", 2).pending.size)
        assertTrue(PracticeDays.fromLegacyStreak("2026-1", 2).pending.contains("2025-12-31"))
        assertEquals(PracticeDays(), PracticeDays.fromLegacyStreak(null, 0))
        assertEquals(PracticeDays(), PracticeDays.fromLegacyStreak("garbage", 4))
    }

    @Test
    fun `the day key is the local ISO date`() {
        val calendar = java.util.Calendar.getInstance().apply { clear(); set(2026, java.util.Calendar.JANUARY, 5) }
        assertEquals("2026-01-05", practiceDayKey(calendar))
    }

    @Test
    fun `reference decoys come from the list first, then the same chapter without overlapping`() {
        val target = MemoryPassage(43, 3, 16, 17)
        val others = listOf(MemoryPassage(19, 23, 1, 1), target)
        val decoys = referenceDecoys(target, others, chapterVerses = 36, random = Random(3)) { true }
        assertEquals(REFERENCE_DECOYS, decoys.size)
        assertEquals(MemoryPassage(19, 23, 1, 1), decoys.first())
        decoys.drop(1).forEach {
            assertEquals(2, it.verseEnd - it.verseStart + 1)
            assertTrue(it.verseEnd < 16 || it.verseStart > 17)
        }
        assertFalse(target in decoys)
        // A two-verse chapter with nothing else on the list has no room for decoys.
        assertTrue(referenceDecoys(MemoryPassage(19, 117, 1, 1), emptyList(), 2, Random(1)) { true }.size < REFERENCE_DECOYS)
    }

    @Test
    fun `a passed game leads to the passage's next game in Mixed, and to the next passage otherwise`() {
        assertEquals(PracticeGame.entries.filter { it != PracticeGame.WHICH_REFERENCE }, PRACTICE_LADDER)
        assertEquals(PracticeGame.PUT_IN_ORDER, nextGameAfterPass(PracticeGame.FILL_THE_GAPS, mixed = true))
        assertEquals(PracticeGame.LAMP_ALL, nextGameAfterPass(PracticeGame.LAMP, mixed = true))
        assertEquals(PracticeGame.TYPE_FROM_MEMORY, nextGameAfterPass(PracticeGame.LAMP_ALL, mixed = true))
        // The top of the ladder, a bonus round, and one game for all go to the next passage (#416).
        assertNull(nextGameAfterPass(PracticeGame.TYPE_FROM_MEMORY, mixed = true))
        assertNull(nextGameAfterPass(PracticeGame.WHICH_REFERENCE, mixed = true))
        assertNull(nextGameAfterPass(PracticeGame.FILL_THE_GAPS, mixed = false))
    }

    @Test
    fun `Chinese or Korean passages play Unscramble at levels 3 and 4, and it counts there`() {
        val noLamp = practiceLadder(lampPlayable = false)
        assertEquals(listOf(PracticeGame.FILL_THE_GAPS, PracticeGame.PUT_IN_ORDER, PracticeGame.UNSCRAMBLE, PracticeGame.TYPE_FROM_MEMORY), noLamp)
        assertEquals(PracticeGame.TYPE_FROM_MEMORY, nextGameAfterPass(PracticeGame.UNSCRAMBLE, mixed = true, ladder = noLamp))
        assertEquals(PracticeGame.UNSCRAMBLE, playableGame(PracticeGame.LAMP, lampPlayable = false))
        assertEquals(PracticeGame.UNSCRAMBLE, playableGame(PracticeGame.LAMP_ALL, lampPlayable = false))
        assertEquals(PracticeGame.LAMP_ALL, playableGame(PracticeGame.LAMP_ALL, lampPlayable = true))
        for (level in 3..4) {
            val v = verse(status = MemoryStatus.LEARNING, level = level, nextReviewAt = formatIsoTimestamp(now - day))
            assertEquals(PracticeGame.UNSCRAMBLE, gameForProgress(v, lampPlayable = false))
            val outcome = applyPracticeResult(v, PracticeGame.UNSCRAMBLE, true, now, utc, lampPlayable = false)
            assertTrue("$level", outcome.counted)
            assertEquals(level + 1, outcome.levelAfter)
            // Where Lamp can be played, Unscramble is easier than these levels and doesn't count.
            assertFalse(applyPracticeResult(v, PracticeGame.UNSCRAMBLE, true, now, utc).counted)
        }
    }

    @Test
    fun `every pass moves on by itself except Type it from memory, whose marks are worth reading`() {
        PracticeGame.entries.forEach { assertEquals(it != PracticeGame.TYPE_FROM_MEMORY, movesOnAfterPass(it)) }
    }

    @Test
    fun `a game's one-line hint shows for its first three plays, then the How to play button is enough`() {
        assertTrue(showsGameHint(0))
        assertTrue(showsGameHint(GAME_HINT_PLAYS - 1))
        assertFalse(showsGameHint(GAME_HINT_PLAYS))
        assertFalse(showsGameHint(GAME_HINT_PLAYS + 10))
    }
}
