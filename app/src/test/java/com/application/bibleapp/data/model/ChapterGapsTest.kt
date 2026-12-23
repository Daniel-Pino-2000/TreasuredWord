package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reader's "Some verses of this chapter are missing" check (#538). Made-up verse lengths
 * only, no Bible text; the shapes copy what HelloAO's Korean 1910 and other versions do.
 */
class ChapterGapsTest {

    private val genesis = 1
    private val exodus = 2
    private val psalms = 19
    private val malachi = 39
    private val secondCorinthians = 47
    private val firstPeter = 60

    /** The KJV's own structure for [bookId] (chapter to verses), with [changes] applied. */
    private fun structure(bookId: Int, vararg changes: Pair<Int, Int?>): Map<Int, Int> {
        val usual = BibleBooks.getBookById(bookId)!!.chapters.associate { it.number to it.verses }.toMutableMap()
        changes.forEach { (chapter, verses) -> if (verses == null) usual.remove(chapter) else usual[chapter] = verses }
        return usual
    }

    /** Verses 1..[count], each [length] long, with [overrides] by verse number. */
    private fun lengths(count: Int, length: Int = 40, vararg overrides: Pair<Int, Int>): Map<Int, Int> =
        (1..count).associateWith { length } + overrides

    private fun kjv(bookId: Int, chapter: Int) = lengths(BibleBooks.getVerseCount(bookId, chapter))

    @Test
    fun `a chapter that stops early is flagged`() {
        // Korean 1910: Psalm 118 stops at verse 9 of 29.
        val gap = ChapterGaps.find(psalms, 118, lengths(9), kjv(psalms, 118), structure(psalms, 118 to 9))
        assertEquals(ChapterGap(versesMissing = true, missingChapter = null), gap)
    }

    @Test
    fun `one missing last verse is flagged`() {
        // Genesis 33:20.
        val gap = ChapterGaps.find(genesis, 33, lengths(19), kjv(genesis, 33), structure(genesis, 33 to 19))
        assertEquals(ChapterGap(versesMissing = true, missingChapter = null), gap)
    }

    @Test
    fun `the chapter before a missing one says so`() {
        // Korean 1910: 1 Peter has four chapters, and the fourth stops at verse 14 of 19.
        val gap = ChapterGaps.find(firstPeter, 4, lengths(14), kjv(firstPeter, 4), structure(firstPeter, 4 to 14, 5 to null))
        assertEquals(ChapterGap(versesMissing = true, missingChapter = 5), gap)
    }

    @Test
    fun `a whole chapter is fine`() {
        val book = structure(firstPeter, 4 to 14, 5 to null)
        assertNull(ChapterGaps.find(firstPeter, 2, kjv(firstPeter, 2), kjv(firstPeter, 2), book))
    }

    @Test
    fun `combined verses are not missing verses`() {
        // Verse 4 holds 4–5, so 5 is skipped, and the chapter ends with 19–20 as verse 19.
        val verses = lengths(19) - 5
        assertNull(ChapterGaps.find(genesis, 33, verses, kjv(genesis, 33), structure(genesis, 33 to 19)))
    }

    @Test
    fun `a last verse long enough for the rest is a combined verse`() {
        val verses = lengths(19, 40, 19 to 80)
        assertNull(ChapterGaps.find(genesis, 33, verses, kjv(genesis, 33), structure(genesis, 33 to 19)))
    }

    @Test
    fun `verses moved to the chapter before are not missing`() {
        // Hebrew numbering: KJV Exodus 8:1–4 are 7:26–29. Exodus 40 is short too, so the book's
        // total doesn't settle it.
        val book = structure(exodus, 7 to 29, 8 to 28, 40 to 30)
        assertNull(ChapterGaps.find(exodus, 8, lengths(28), kjv(exodus, 8), book))
    }

    @Test
    fun `a book with all its verses numbered differently is fine`() {
        // Hebrew Malachi: chapter 4 is 3:19–24.
        val book = structure(malachi, 3 to 24, 4 to null)
        assertNull(ChapterGaps.find(malachi, 3, lengths(24), kjv(malachi, 3), book))
    }

    @Test
    fun `known numbering differences are left alone`() {
        // 2 Corinthians 13 in 13 verses (KJV 13:12–13 as one).
        val book = structure(secondCorinthians, 13 to 13)
        assertNull(ChapterGaps.find(secondCorinthians, 13, lengths(13), kjv(secondCorinthians, 13), book))
    }

    @Test
    fun `nothing is said without the version's structure`() {
        assertNull(ChapterGaps.find(psalms, 118, lengths(9), kjv(psalms, 118), emptyMap()))
    }

    @Test
    fun `a lone short verse is flagged`() {
        val gap = ChapterGaps.find(psalms, 1, lengths(1), kjv(psalms, 1), structure(psalms, 1 to 1))
        assertEquals(ChapterGap(versesMissing = true, missingChapter = null), gap)
    }

    @Test
    fun `a whole psalm printed as verse 1 is fine`() {
        // ceb_wp prints some short psalms as one verse: Psalm 1's six verses as verse 1.
        val gap = ChapterGaps.find(psalms, 1, lengths(1, 240), kjv(psalms, 1), structure(psalms, 1 to 1))
        assertNull(gap)
    }

    @Test
    fun `an empty chapter of a version on the device is missing from it`() {
        // Korean 1910's 1 Peter 5, or a partial Bible downloaded before #548 (#552).
        assertTrue(ChapterGaps.wholeChapterMissing(versesEmpty = true, hasProblem = false, versionOnDevice = true))
    }

    @Test
    fun `a chapter that couldn't be fetched keeps its own message`() {
        // A licensed chapter offline or refused: the reader's offline / try-again state (#366).
        assertFalse(ChapterGaps.wholeChapterMissing(versesEmpty = true, hasProblem = true, versionOnDevice = true))
    }

    @Test
    fun `a version not on the device says nothing about its chapters`() {
        assertFalse(ChapterGaps.wholeChapterMissing(versesEmpty = true, hasProblem = false, versionOnDevice = false))
    }

    @Test
    fun `a chapter with verses isn't missing`() {
        assertFalse(ChapterGaps.wholeChapterMissing(versesEmpty = false, hasProblem = false, versionOnDevice = true))
    }
}
