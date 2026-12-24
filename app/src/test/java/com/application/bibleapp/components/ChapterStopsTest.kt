package com.application.bibleapp.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the chapter row's arrows go and what their pills say (#440). */
class ChapterStopsTest {

    // Genesis 50, Exodus 40, ... only the books these tests touch.
    private val counts = mapOf(1 to 50, 2 to 40, 42 to 24, 43 to 21, 44 to 28, 66 to 22)
    private val chapterCount: (Int) -> Int = { counts.getValue(it) }
    private val names = mapOf(1 to "Genesis", 2 to "Exodus", 42 to "Luke", 43 to "John", 44 to "Acts", 66 to "Revelation")
    private val bookName: (Int) -> String = { names.getValue(it) }

    @Test
    fun `inside a book the arrows go one chapter either way`() {
        assertEquals(ChapterStop(43, 2), previousStop(43, 3, chapterCount))
        assertEquals(ChapterStop(43, 4), nextStop(43, 3, chapterCount, 66))
    }

    @Test
    fun `at a book's edges the arrows cross into the neighbouring book`() {
        assertEquals(ChapterStop(42, 24), previousStop(43, 1, chapterCount))
        assertEquals(ChapterStop(44, 1), nextStop(43, 21, chapterCount, 66))
    }

    @Test
    fun `nothing before Genesis 1 or after Revelation 22`() {
        assertNull(previousStop(1, 1, chapterCount))
        assertNull(nextStop(66, 22, chapterCount, 66))
    }

    @Test
    fun `pills show the chapter number in the same book and the short book name over the chapter across books`() {
        assertEquals(StopLabel(null, "2"), stopLabel(43, ChapterStop(43, 2), bookName))
        assertEquals(StopLabel("Luke", "24"), stopLabel(43, ChapterStop(42, 24), bookName))
        assertEquals(StopLabel("Acts", "1"), stopLabel(43, ChapterStop(44, 1), bookName))
        assertEquals(StopLabel("Gen", "50"), stopLabel(2, ChapterStop(1, 50), bookName))
    }

    @Test
    fun `the two-line label stops growing where it would spill out of the pill`() {
        assertNull(twoLineStopFontScale(1f, 48f))
        assertNull(twoLineStopFontScale(1.3f, 40f))
        // 200%: capped so both lines fit 48 dp (portrait) and 40 dp (the landscape top bar).
        val portrait = twoLineStopFontScale(2f, 48f)!!
        val compact = twoLineStopFontScale(2f, 40f)!!
        assertTrue(STOP_LABEL_LINES_SP * portrait <= 46f)
        assertTrue(STOP_LABEL_LINES_SP * compact <= 38f)
        assertTrue(compact < portrait)
    }
}
