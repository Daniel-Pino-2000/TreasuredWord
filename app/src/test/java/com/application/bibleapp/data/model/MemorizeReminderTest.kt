package com.application.bibleapp.data.model

import com.application.bibleapp.utils.parseIsoTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

/** The Memorize reminder's decision (#464): only when today's passage is due and not practiced. */
class MemorizeReminderTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val now = parseIsoTimestamp("2026-12-22T19:00:00Z")!!
    private val today = "2026-356"
    private val practiceToday = "2026-12-22"

    private fun verse(id: Long, status: MemoryStatus = MemoryStatus.LEARNING, nextReviewAt: String? = "2026-12-22T08:00:00Z") =
        MemoryVerse(
            localId = id, remoteId = null, versionId = "kjv", bookId = 19, chapter = 119, verseStart = 105, verseEnd = 105,
            status = status, level = 2, nextReviewAt = nextReviewAt,
            createdAt = "2026-12-01T00:00:00Z", updatedAt = "2026-12-01T00:00:00Z"
        )

    private fun decide(
        verses: List<MemoryVerse>,
        pick: DailyMemoryPick? = DailyMemoryPick(today, 1, null),
        days: PracticeDays = PracticeDays()
    ) = memorizeReminderFor(verses, pick, today, days, practiceToday, now, utc)

    @Test
    fun `a due passage not practiced today gets a reminder naming it`() {
        val reminder = decide(listOf(verse(1)))
        assertEquals(1L, reminder?.verse?.localId)
        assertEquals(0, reminder?.streakDays)
    }

    @Test
    fun `the streak up to yesterday is named`() {
        val days = PracticeDays(synced = setOf("2026-12-20"), pending = setOf("2026-12-21"))
        assertEquals(2, decide(listOf(verse(1)), days = days)?.streakDays)
    }

    @Test
    fun `nothing with an empty list`() {
        assertNull(decide(emptyList(), pick = null))
    }

    @Test
    fun `nothing once today's passage is done`() {
        assertNull(decide(listOf(verse(1)), pick = DailyMemoryPick(today, 1, null, done = true)))
    }

    @Test
    fun `nothing when a practice already counted today`() {
        assertNull(decide(listOf(verse(1)), days = PracticeDays(pending = setOf(practiceToday))))
    }

    @Test
    fun `nothing when today's passage isn't due`() {
        assertNull(decide(listOf(verse(1, nextReviewAt = "2026-12-28T08:00:00Z"))))
        assertNull(decide(listOf(verse(1, status = MemoryStatus.MEMORIZED, nextReviewAt = "2027-02-01T00:00:00Z"))))
    }

    @Test
    fun `a passage never practiced is due`() {
        assertEquals(1L, decide(listOf(verse(1, status = MemoryStatus.NEW, nextReviewAt = null)))?.verse?.localId)
    }

    @Test
    fun `nothing for a pick from another day or a passage no longer on the list`() {
        assertNull(decide(listOf(verse(1)), pick = DailyMemoryPick("2026-355", 1, null)))
        assertNull(decide(listOf(verse(2)), pick = DailyMemoryPick(today, 1, null)))
    }
}
