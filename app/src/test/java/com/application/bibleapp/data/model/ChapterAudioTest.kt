package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterAudioTest {

    private val john3 = ChapterAudioItem("BSB", bookId = 43, chapter = 3, narrator = AudioNarrator.SOUER)

    @Test
    fun `builds HelloAO's address for a BSB chapter`() {
        assertEquals("https://audio.bible.helloao.org/api/BSB/JHN/3/audio/souer.mp3", ChapterAudio.url(john3))
        assertEquals(
            "https://audio.bible.helloao.org/api/BSB/1SA/17/audio/hays.mp3",
            ChapterAudio.url(ChapterAudioItem("BSB", 9, 17, AudioNarrator.HAYS))
        )
    }

    @Test
    fun `Wordproject's recordings play for the versions they read, from HelloAO's copy`() {
        val kjvJohn3 = ChapterAudioItem("kjv", 43, 3, AudioNarrator.WORDPROJECT)
        assertEquals("https://audio.bible.helloao.org/api/eng_kjv/JHN/3/audio/wordproject.mp3", ChapterAudio.url(kjvJohn3))
        // The catalog's KJV is the same text as the bundled one.
        assertEquals(ChapterAudio.url(kjvJohn3), ChapterAudio.url(kjvJohn3.copy(versionId = "eng_kjv")))
        assertEquals(
            "https://audio.bible.helloao.org/api/spa_r09/PSA/23/audio/wordproject.mp3",
            ChapterAudio.url(ChapterAudioItem("spa_r09", 19, 23, AudioNarrator.WORDPROJECT))
        )
        assertEquals(listOf(AudioNarrator.WORDPROJECT), ChapterAudio.narrators("kor_old"))
    }

    @Test
    fun `both Chinese Union scripts play the same Mandarin and Cantonese files`() {
        for (version in listOf("cmn_cuv", "cmn_cu1")) {
            assertEquals(
                listOf(AudioNarrator.WORDPROJECT_MANDARIN, AudioNarrator.WORDPROJECT_CANTONESE),
                ChapterAudio.narrators(version)
            )
            // HelloAO names the Mandarin file "wordproject", not after the voice.
            assertEquals(
                "https://audio.bible.helloao.org/api/cmn_cuv/JHN/1/audio/wordproject.mp3",
                ChapterAudio.url(ChapterAudioItem(version, 43, 1, AudioNarrator.WORDPROJECT_MANDARIN))
            )
            assertEquals(
                "https://audio.bible.helloao.org/api/cmn_cuv/JHN/1/audio/wordproject_cantonese.mp3",
                ChapterAudio.url(ChapterAudioItem(version, 43, 1, AudioNarrator.WORDPROJECT_CANTONESE))
            )
        }
    }

    @Test
    fun `voices without a written license, or that don't match the text, stay out`() {
        // CUV Modern Punctuation (CC BY-NC-ND text), the pinyin CUV, licensed Bibles, and the
        // Luther 1912, whose recording splits chapters differently from its text.
        for (version in listOf("cmn_cuvmps", "cmn_cuvmpt", "cmn_wppy", "ESV", "spa_rvr", "deu_l12")) {
            assertFalse(version, ChapterAudio.hasAudio(version))
        }
        assertNull(AudioNarrator.byId("mandarin"))
        assertNull(AudioNarrator.byId("david"))
        assertNull(ChapterAudio.url(john3.copy(narrator = AudioNarrator.WORDPROJECT)))
        assertNull(ChapterAudio.url(john3.copy(versionId = "eng_kjv")))
    }

    @Test
    fun `refuses chapters outside the 66 books`() {
        assertNull(ChapterAudio.url(john3.copy(chapter = 22)))
        assertNull(ChapterAudio.url(john3.copy(chapter = 0)))
        assertNull(ChapterAudio.url(john3.copy(bookId = 67)))
    }

    @Test
    fun `next goes on to the following chapter, then the next book, and stops after Revelation`() {
        assertEquals(john3.copy(chapter = 4), ChapterAudio.next(john3))
        assertEquals(john3.copy(bookId = 44, chapter = 1), ChapterAudio.next(john3.copy(chapter = 21)))
        assertNull(ChapterAudio.next(john3.copy(bookId = 66, chapter = 22)))
    }

    @Test
    fun `a media id reads back as the same chapter, and anything else is refused`() {
        assertEquals(john3, ChapterAudio.parseMediaId(john3.mediaId))
        assertNull(ChapterAudio.parseMediaId(null))
        assertNull(ChapterAudio.parseMediaId("BSB:43:3:david"))
        assertNull(ChapterAudio.parseMediaId("eng_kjv:43:3:souer"))
        val cantonese = ChapterAudioItem("cmn_cu1", 19, 119, AudioNarrator.WORDPROJECT_CANTONESE)
        assertEquals(cantonese, ChapterAudio.parseMediaId(cantonese.mediaId))
        assertNull(ChapterAudio.parseMediaId("BSB:43:3"))
    }

    @Test
    fun `the remembered narrator is kept only when they read that version`() {
        assertEquals(AudioNarrator.HAYS, ChapterAudio.narratorFor("BSB", AudioNarrator.HAYS))
        assertEquals(AudioNarrator.SOUER, ChapterAudio.narratorFor("BSB", null))
        assertEquals(AudioNarrator.WORDPROJECT, ChapterAudio.narratorFor("kjv", AudioNarrator.HAYS))
        assertEquals(AudioNarrator.WORDPROJECT_CANTONESE, ChapterAudio.narratorFor("cmn_cuv", AudioNarrator.WORDPROJECT_CANTONESE))
        assertNull(ChapterAudio.narratorFor("ESV", AudioNarrator.HAYS))
    }
}
