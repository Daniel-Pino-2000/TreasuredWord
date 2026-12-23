package com.application.bibleapp.data.model

import kotlin.math.sqrt

/**
 * What a downloaded chapter lacks next to the usual (KJV) numbering (#538): [versesMissing] when
 * its text stops before the chapter's last verse, [missingChapter] when the version doesn't have
 * the chapter after it. The reader says so under the chapter, so nobody takes a short chapter
 * for the whole one (with audio playing, the recording reads on past where the text stops).
 * [chapterMissing] is the chapter itself not being in the version at all (#552): the reader says
 * so in place of an empty page.
 */
data class ChapterGap(val versesMissing: Boolean, val missingChapter: Int?, val chapterMissing: Boolean = false) {
    companion object {
        val CHAPTER_MISSING = ChapterGap(versesMissing = false, missingChapter = null, chapterMissing = true)
    }
}

/**
 * Finds chapters a downloaded version really lacks verses in, without flagging the many ways
 * Bibles number the same text differently. Checked against all 271 complete bible.helloao.org
 * versions on 2026-12-23 (#538): HelloAO's Korean 1910 loses 111 verses in 43 chapters, and
 * almost every gap is the end of a chapter. Most other "short" chapters weren't missing
 * anything. A chapter is left alone when:
 *
 * - its book has as many verses as the KJV's in all: the verses are only numbered elsewhere
 *   (Hebrew chapter breaks such as Malachi 3–4 or Joel 2–3, the Synodal's psalm numbering);
 * - it skips verse numbers inside: a translation that combines verses ("1–3" kept as verse 1)
 *   ends chapters the same way;
 * - the chapter before or after has more verses than usual: the verses moved there (Exodus 8,
 *   Job 41);
 * - its last verse is long enough to hold the missing ones, measured against the same verses
 *   in the KJV;
 * - it's in [KNOWN_DIFFERENCES].
 */
object ChapterGaps {

    /**
     * Whether a chapter that loaded with no verses is simply not in the version (#552), such as
     * Korean 1910's 1 Peter 5 or a partial HelloAO Bible downloaded before #548 hid them. Not
     * when the load had a [hasProblem] (a licensed chapter that couldn't be fetched says why
     * itself) or the version isn't on the device ([versionOnDevice] false: nothing could be
     * read, which says nothing about the version's text).
     */
    fun wholeChapterMissing(versesEmpty: Boolean, hasProblem: Boolean, versionOnDevice: Boolean): Boolean =
        versesEmpty && !hasProblem && versionOnDevice

    /**
     * Chapters that end early in many Bibles without missing text: other numbering (2 Cor 13's
     * 13 verses, Rom 16:25–27 after 14:23, 3 John's 15 verses, Acts 19:41 in 19:40, Isaiah 64's
     * first verse in 63, Nehemiah 7, Song of Songs 1, 2 Cor 11, Deut 12:32 as 13:1, Joshua 21:36–37,
     * the Hebrew Joel and Malachi), John 7:53 (left out with 8:1–11 in many), and closing lists
     * that are often printed as one verse (Ruth 4, Joshua 12, 2 Samuel 23, 1 Chronicles 11 and 25,
     * Zechariah 12). Book id to chapters.
     */
    private val KNOWN_DIFFERENCES: Map<Int, Set<Int>> = mapOf(
        5 to setOf(12),        // Deuteronomy
        6 to setOf(12, 21),    // Joshua
        8 to setOf(4),         // Ruth
        10 to setOf(23),       // 2 Samuel
        13 to setOf(11, 25),   // 1 Chronicles
        16 to setOf(7),        // Nehemiah
        22 to setOf(1),        // Song of Songs
        23 to setOf(64),       // Isaiah
        29 to setOf(2, 3),     // Joel
        38 to setOf(12),       // Zechariah
        39 to setOf(4),        // Malachi
        43 to setOf(7),        // John
        44 to setOf(19),       // Acts
        45 to setOf(16),       // Romans
        47 to setOf(11, 13),   // 2 Corinthians
        64 to setOf(1)         // 3 John
    )

    /**
     * The gap in [bookId] [chapter] of a downloaded version, or null when nothing is missing.
     *
     * @param verseLengths this version's chapter: verse number to its text's length.
     * @param kjvLengths the bundled KJV's same chapter, the same way; empty skips the length check.
     * @param structure this version's book: chapter to its highest verse number, as the download
     *   stored it. Empty (a version downloaded before that was kept) means nothing can be told.
     */
    fun find(
        bookId: Int,
        chapter: Int,
        verseLengths: Map<Int, Int>,
        kjvLengths: Map<Int, Int>,
        structure: Map<Int, Int>
    ): ChapterGap? {
        val usual = BibleBooks.getBookById(bookId)?.chapters?.associate { it.number to it.verses } ?: return null
        if (structure.isEmpty()) return null
        if (structure.values.sum() >= usual.values.sum()) return null
        val known = KNOWN_DIFFERENCES[bookId].orEmpty()

        val versesMissing = chapter !in known && versesMissing(chapter, verseLengths, kjvLengths, structure, usual)
        val next = chapter + 1
        val missingChapter = next.takeIf { it in usual && it !in structure && it !in known && chapter in structure }

        return if (versesMissing || missingChapter != null) ChapterGap(versesMissing, missingChapter) else null
    }

    private fun versesMissing(
        chapter: Int,
        verseLengths: Map<Int, Int>,
        kjvLengths: Map<Int, Int>,
        structure: Map<Int, Int>,
        usual: Map<Int, Int>
    ): Boolean {
        val expected = usual[chapter] ?: return false
        if (verseLengths.isEmpty()) return true
        val last = verseLengths.keys.max()
        if (last >= expected) return false
        if (verseLengths.size != last) return false
        if (movedToNeighbor(chapter - 1, structure, usual) || movedToNeighbor(chapter + 1, structure, usual)) return false
        return !lastVerseHoldsTheRest(last, expected, verseLengths, kjvLengths)
    }

    private fun movedToNeighbor(chapter: Int, structure: Map<Int, Int>, usual: Map<Int, Int>): Boolean {
        val has = structure[chapter] ?: return false
        val expected = usual[chapter] ?: return false
        return has > expected
    }

    /**
     * Whether the last verse is long enough to be the missing verses combined into one. Lengths
     * are compared with each chapter's own average, since languages differ in length: a combined
     * verse is about as long, next to its chapter, as the KJV's verses from [last] to [expected]
     * together, a lone verse as the KJV's verse [last] alone. The cut-off is midway (geometric).
     * Checked on 2026-12-23 against every complete HelloAO version (#538).
     */
    private fun lastVerseHoldsTheRest(
        last: Int,
        expected: Int,
        verseLengths: Map<Int, Int>,
        kjvLengths: Map<Int, Int>
    ): Boolean {
        if (kjvLengths.isEmpty()) return false
        val kjvAverage = kjvLengths.values.average()
        // A chapter that is one verse has nothing of its own to compare with, so it's measured
        // against the KJV's average (ceb_wp prints some whole psalms as verse 1).
        val others = verseLengths.filterKeys { it != last }.values
        val ownAverage = if (others.isEmpty()) kjvAverage else others.average()
        if (ownAverage <= 0.0 || kjvAverage <= 0.0) return false
        val lastRatio = (verseLengths.getValue(last)) / ownAverage
        val alone = (kjvLengths[last] ?: kjvAverage.toInt()) / kjvAverage
        val together = (last..expected).sumOf { kjvLengths[it] ?: kjvAverage.toInt() } / kjvAverage
        return lastRatio >= sqrt(alone * together)
    }
}
