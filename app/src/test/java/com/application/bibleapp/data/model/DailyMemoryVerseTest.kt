package com.application.bibleapp.data.model

import com.application.bibleapp.utils.parseIsoTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** Today's verse to memorize (#502): which passage, kept all day, the feed after it, and what's due (#583). */
class DailyMemoryVerseTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val now = parseIsoTimestamp("2026-12-22T10:00:00Z")!!
    private val today = "2026-356"
    private val tomorrow = "2026-357"
    private val tomorrowMillis = now + 24 * 60 * 60 * 1000L

    private fun verse(
        id: Long,
        status: MemoryStatus = MemoryStatus.LEARNING,
        level: Int = 1,
        nextReviewAt: String? = null,
        createdAt: String = "2026-12-01T00:00:00Z",
        dailyDay: String? = null,
        dailyPassed: Boolean = false,
        verseNumber: Int = id.toInt()
    ) = MemoryVerse(
        localId = id, remoteId = null, versionId = "kjv", bookId = 43, chapter = 3, verseStart = verseNumber, verseEnd = verseNumber,
        status = status, level = level, nextReviewAt = nextReviewAt, lastPracticedAt = null,
        createdAt = createdAt, updatedAt = createdAt, dailyDay = dailyDay, dailyPassed = dailyPassed
    )

    private fun pick(verses: List<MemoryVerse>, stored: DailyMemoryPick? = null, day: String = today, at: Long = now) =
        pickDailyMemoryVerse(verses, day, stored, at, utc)

    @Test
    fun `an empty list has no daily verse`() {
        assertNull(pick(emptyList()))
    }

    @Test
    fun `the most overdue passage is picked, then the lowest level`() {
        val verses = listOf(
            verse(1, level = 1, nextReviewAt = "2026-12-21T00:00:00Z"),
            verse(2, level = 4, nextReviewAt = "2026-12-18T00:00:00Z"),
            verse(3, level = 2, nextReviewAt = "2026-12-30T00:00:00Z")
        )
        assertEquals(2L, pick(verses)?.localId)
        // Due the same day: the lower level first, whatever hour the review was set for.
        val sameDay = listOf(
            verse(1, level = 3, nextReviewAt = "2026-12-20T01:00:00Z"),
            verse(2, level = 1, nextReviewAt = "2026-12-20T23:00:00Z")
        )
        assertEquals(2L, pick(sameDay)?.localId)
    }

    @Test
    fun `a passage never practiced is due from the day it was added`() {
        val verses = listOf(
            verse(1, status = MemoryStatus.NEW, level = 0, createdAt = "2026-12-10T00:00:00Z"),
            verse(2, level = 2, nextReviewAt = "2026-12-21T00:00:00Z")
        )
        assertEquals(1L, pick(verses)?.localId)
    }

    @Test
    fun `with nothing due, the nearest review is picked, so there's always one`() {
        val verses = listOf(
            verse(1, level = 2, nextReviewAt = "2026-12-28T00:00:00Z"),
            verse(2, status = MemoryStatus.MEMORIZED, level = 5, nextReviewAt = "2027-01-15T00:00:00Z"),
            verse(3, level = 3, nextReviewAt = "2026-12-24T00:00:00Z")
        )
        assertEquals(3L, pick(verses)?.localId)
    }

    @Test
    fun `the pick stays the same all day, also after practice changes the schedule or a restart`() {
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-18T00:00:00Z"),
            verse(2, nextReviewAt = "2026-12-20T00:00:00Z")
        )
        val first = pick(verses)!!
        assertEquals(1L, first.localId)
        // Passed: its review moves weeks away, and 2 is now the most overdue. Still 1 today.
        val practiced = listOf(verse(1, level = 2, nextReviewAt = "2027-01-05T00:00:00Z"), verses[1])
        val done = first.copy(done = true)
        assertEquals(done, pick(practiced, stored = done, at = now + 5 * 60 * 60 * 1000L))
    }

    @Test
    fun `a new day picks again, and never yesterday's when the list has another`() {
        // 1 stays the most overdue, but it was yesterday's.
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-10T00:00:00Z"),
            verse(2, nextReviewAt = "2026-12-30T00:00:00Z")
        )
        val yesterday = DailyMemoryPick("2026-355", 1L, null, done = true)
        val next = pick(verses, stored = yesterday)!!
        assertEquals(DailyMemoryPick(today, 2L, previousLocalId = 1L, done = false), next)
        // Tomorrow 1 is allowed again.
        assertEquals(1L, pick(verses, stored = next, day = tomorrow, at = tomorrowMillis)?.localId)
    }

    @Test
    fun `a one-passage list has it every day`() {
        val verses = listOf(verse(1, nextReviewAt = "2027-01-10T00:00:00Z"))
        val first = pick(verses)!!
        assertEquals(1L, first.localId)
        assertEquals(1L, pick(verses, stored = first, day = tomorrow, at = tomorrowMillis)?.localId)
    }

    @Test
    fun `when today's passage is removed, another is picked, still not yesterday's`() {
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-10T00:00:00Z"),
            verse(3, nextReviewAt = "2026-12-29T00:00:00Z")
        )
        val stored = DailyMemoryPick(today, 2L, previousLocalId = 1L, done = true)
        assertEquals(DailyMemoryPick(today, 3L, previousLocalId = 1L, done = false), pick(verses, stored = stored))
    }

    @Test
    fun `ties are broken by a pick seeded by the day, the same each time`() {
        val verses = (1L..6L).map { verse(it, level = 1, nextReviewAt = "2026-12-20T00:00:00Z") }
        val picks = (1..5).map { pick(verses.shuffled())?.localId }
        assertTrue(picks.all { it == picks.first() })
        // Over many days, more than one passage gets its turn.
        val overDays = (1..30).mapNotNull { pickDailyMemoryVerse(verses, "2026-$it", null, now, utc)?.localId }.toSet()
        assertTrue(overDays.size > 1)
    }

    @Test
    fun `the feed is today's passage, then missed daily ones, then the rest by level`() {
        val verses = listOf(
            verse(1, level = 4, nextReviewAt = "2027-01-02T00:00:00Z"),
            verse(2, level = 2, nextReviewAt = "2026-12-21T00:00:00Z", dailyDay = "2026-12-22"),
            verse(3, status = MemoryStatus.MEMORIZED, level = 5, nextReviewAt = "2027-01-20T00:00:00Z"),
            verse(4, level = 1, nextReviewAt = "2026-12-28T00:00:00Z"),
            // Its review date has come, but it was never today's verse (#583): it waits, not due.
            verse(5, level = 3, nextReviewAt = "2026-12-19T00:00:00Z"),
            // Today's verse on the 20th, never passed: still due.
            verse(6, level = 4, nextReviewAt = "2026-12-20T00:00:00Z", dailyDay = "2026-12-20"),
            // The 21st's, passed: not due.
            verse(7, level = 2, nextReviewAt = "2026-12-23T00:00:00Z", dailyDay = "2026-12-21", dailyPassed = true)
        )
        assertEquals(listOf(2L, 6L, 4L, 7L, 5L, 1L, 3L), dailyFeedOrder(verses, 2L, now, utc).map { it.localId })
        assertEquals(emptyList<MemoryVerse>(), dailyFeedOrder(verses, 99L, now, utc))
    }

    @Test
    fun `only today's verse and missed daily verses are due`() {
        assertTrue(verse(1, dailyDay = "2026-12-22").isDue())
        assertTrue(verse(2, dailyDay = "2026-12-15").isDue())
        assertFalse(verse(3, dailyDay = "2026-12-22", dailyPassed = true).isDue())
        // Never picked: not due, however long ago its review date was.
        assertFalse(verse(4, nextReviewAt = "2026-11-01T00:00:00Z").isDue())
        assertFalse(verse(5, status = MemoryStatus.NEW, level = 0).isDue())
    }

    @Test
    fun `the due sort puts due passages first, the oldest day first, then the order they come up`() {
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-19T00:00:00Z"),
            verse(2, nextReviewAt = "2026-12-30T00:00:00Z", dailyDay = "2026-12-22"),
            verse(3, nextReviewAt = "2026-12-25T00:00:00Z"),
            verse(4, nextReviewAt = "2026-12-21T00:00:00Z", dailyDay = "2026-12-18")
        )
        assertEquals(listOf(4L, 2L, 1L, 3L), verses.sortedFor(MemorySort.DUE).map { it.localId })
    }

    @Test
    fun `a verse another device made today's is today's here too`() {
        // This device would pick 1 (most overdue); the account's other device picked 2 today and it synced in.
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-10T00:00:00Z"),
            verse(2, nextReviewAt = "2026-12-20T00:00:00Z", dailyDay = "2026-12-22")
        )
        assertEquals(DailyMemoryPick(today, 2L, null, done = false), pick(verses))
        // Already passed there: done here.
        val passed = listOf(verses[0], verses[1].copy(dailyPassed = true))
        assertEquals(DailyMemoryPick(today, 2L, null, done = true), pick(passed))
        // The pick kept from this morning turns done once its pass syncs in.
        assertEquals(true, pick(passed, stored = DailyMemoryPick(today, 2L, null))?.done)
    }

    @Test
    fun `a missed daily verse isn't today's verse when the list has another`() {
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-10T00:00:00Z", dailyDay = "2026-12-20"),
            verse(2, nextReviewAt = "2026-12-28T00:00:00Z")
        )
        assertEquals(2L, pick(verses)?.localId)
        // Only missed ones on the list: one of them is today's, so there's always one.
        assertEquals(1L, pick(listOf(verses[0]))?.localId)
    }

    @Test
    fun `yesterday's verse from another device isn't picked again today`() {
        val verses = listOf(
            verse(1, nextReviewAt = "2026-12-10T00:00:00Z", dailyDay = "2026-12-21", dailyPassed = true),
            verse(2, nextReviewAt = "2026-12-28T00:00:00Z")
        )
        assertEquals(2L, pick(verses)?.localId)
    }

    @Test
    fun `two devices with the same list pick the same verse, whatever their local ids`() {
        val phone = (1L..6L).map { verse(it, nextReviewAt = "2026-12-20T00:00:00Z") }
        // The tablet stored the same passages in another order, so other local ids.
        val tablet = phone.mapIndexed { i, v -> v.copy(localId = 100L - i) }.shuffled()
        repeat(20) { day ->
            val key = "2026-${300 + day}"
            val onPhone = pickDailyMemoryVerse(phone, key, null, now, utc)!!.localId
            val onTablet = pickDailyMemoryVerse(tablet, key, null, now, utc)!!.localId
            assertEquals(phone.first { it.localId == onPhone }.verseStart, tablet.first { it.localId == onTablet }.verseStart)
        }
    }

    @Test
    fun `the pick is recorded on its passage, once`() {
        val fresh = verse(1)
        val pick = DailyMemoryPick(today, 1L, null)
        assertEquals("2026-12-22" to false, dailyMarkFor(fresh, pick, "2026-12-22"))
        // Missed on the 20th and picked again today: today's now, still not passed.
        assertEquals("2026-12-22" to false, dailyMarkFor(verse(1, dailyDay = "2026-12-20"), pick, "2026-12-22"))
        assertNull(dailyMarkFor(verse(1, dailyDay = "2026-12-22"), pick, "2026-12-22"))
        // Done on another device (#559): passed here too, so it isn't missed tomorrow.
        assertEquals("2026-12-22" to true, dailyMarkFor(verse(1, dailyDay = "2026-12-22"), pick.copy(done = true), "2026-12-22"))
        assertNull(dailyMarkFor(verse(1, dailyDay = "2026-12-22", dailyPassed = true), pick, "2026-12-22"))
    }

    @Test
    fun `the day is the local date`() {
        val tz = TimeZone.getTimeZone("America/New_York")
        assertEquals("2026-12-22", dailyDayOf(parseIsoTimestamp("2026-12-23T04:30:00Z")!!, tz))
        assertEquals("2026-12-23", dailyDayOf(parseIsoTimestamp("2026-12-23T05:30:00Z")!!, tz))
    }

    @Test
    fun `the day number changes at local midnight`() {
        val tz = TimeZone.getTimeZone("America/New_York")
        val lateEvening = parseIsoTimestamp("2026-12-23T04:30:00Z")!! // 23:30 on Dec 22 in New York
        val justAfter = parseIsoTimestamp("2026-12-23T05:30:00Z")!! // 00:30 on Dec 23
        assertEquals(localEpochDay(lateEvening, tz) + 1, localEpochDay(justAfter, tz))
        assertNotEquals(localEpochDay(lateEvening, utc), localEpochDay(lateEvening, tz))
    }

    @Test
    fun `Home, the card and the widget read the same saved pick, all day and after a restart`() {
        val verses = listOf(
            verse(1, level = 1, nextReviewAt = "2026-12-21T00:00:00Z"),
            verse(2, level = 3, nextReviewAt = "2026-12-30T00:00:00Z")
        )
        val saved = pick(verses)!!
        // A restart later today reads the saved pick back: the same passage, not done yet.
        val again = pick(verses, stored = saved)
        assertEquals(saved, again)
        assertEquals(TodaysMemoryVerse(verses[0], done = false), todaysMemoryVerse(verses, again, today))
        // Once it has passed today it's done, until tomorrow's pick.
        assertEquals(true, todaysMemoryVerse(verses, saved.copy(done = true), today)?.done)
        assertEquals(false, todaysMemoryVerse(verses, saved.copy(done = true), tomorrow)?.done)
    }

    @Test
    fun `no verse for Home with no pick or once its passage is removed`() {
        val verses = listOf(verse(1))
        assertNull(todaysMemoryVerse(verses, null, today))
        assertNull(todaysMemoryVerse(verses, DailyMemoryPick(today, localId = 9, previousLocalId = null), today))
    }

    @Test
    fun `today's verse is due until it's done, whatever its review date`() {
        assertEquals(DailyVerseStatus.DONE, dailyVerseStatus(done = true))
        assertEquals(DailyVerseStatus.DUE, dailyVerseStatus(done = false))
    }

    // #559: the pick and its done flag are per device; synced practice days say the day's verse passed somewhere.
    private val practiceToday = "2026-12-22"

    @Test
    fun `today's verse passed on another device is done here once the day syncs in`() {
        val here = DailyMemoryPick(today, 1L, null)
        val synced = PracticeDays(synced = setOf("2026-12-21", practiceToday))
        val done = here.doneOnAnyDevice(today, synced, practiceToday)
        assertEquals(here.copy(done = true), done)
        assertEquals(true, todaysMemoryVerse(listOf(verse(1)), done, today)?.done)
        assertEquals(2, synced.streak(practiceToday))
    }

    @Test
    fun `not passed on any device stays to play`() {
        val here = DailyMemoryPick(today, 1L, null)
        assertEquals(here, here.doneOnAnyDevice(today, PracticeDays(synced = setOf("2026-12-21")), practiceToday))
        assertEquals(here, here.doneOnAnyDevice(today, PracticeDays(), practiceToday))
    }

    @Test
    fun `passed here stays done`() {
        val here = DailyMemoryPick(today, 1L, null, done = true)
        val days = PracticeDays(pending = setOf(practiceToday))
        assertEquals(here, here.doneOnAnyDevice(today, days, practiceToday))
        assertEquals(here, here.doneOnAnyDevice(today, PracticeDays(), practiceToday))
    }

    @Test
    fun `a pick from yesterday isn't marked done by today's day`() {
        val yesterday = DailyMemoryPick("2026-355", 1L, null)
        assertEquals(yesterday, yesterday.doneOnAnyDevice(today, PracticeDays(synced = setOf(practiceToday)), practiceToday))
    }
}
