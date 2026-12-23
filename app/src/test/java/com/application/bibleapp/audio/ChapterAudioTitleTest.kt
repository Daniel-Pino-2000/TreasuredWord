package com.application.bibleapp.audio

import com.application.bibleapp.data.model.AudioNarrator
import com.application.bibleapp.data.model.ChapterAudioItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** The notification's title uses the version's own book name (#540). Offline: names are given. */
class ChapterAudioTitleTest {

    @Test
    fun `non-English versions use their own book name`() {
        assertEquals(
            "Salmos 23",
            chapterAudioTitle(ChapterAudioItem("spa_r09", 19, 23, AudioNarrator.WORDPROJECT), mapOf(19 to "Salmos"))
        )
        assertEquals(
            "시편 23",
            chapterAudioTitle(ChapterAudioItem("kor_old", 19, 23, AudioNarrator.WORDPROJECT), mapOf(19 to "시편"))
        )
        assertEquals(
            "詩篇 23",
            chapterAudioTitle(ChapterAudioItem("cmn_cuv", 19, 23, AudioNarrator.WORDPROJECT_MANDARIN), mapOf(19 to "詩篇"))
        )
    }

    @Test
    fun `falls back to the English name when the version has none`() {
        // KJV keeps no names in the database, so the map is empty.
        assertEquals("Psalms 23", chapterAudioTitle(ChapterAudioItem("kjv", 19, 23, AudioNarrator.WORDPROJECT), emptyMap()))
        // A version whose names don't include this book.
        assertEquals("John 3", chapterAudioTitle(ChapterAudioItem("BSB", 43, 3, AudioNarrator.SOUER), mapOf(1 to "Genesis")))
    }
}
