package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        // CUV Modern Punctuation (CC BY-NC-ND text), the pinyin CUV and licensed Bibles.
        for (version in listOf("cmn_cuvmps", "cmn_cuvmpt", "cmn_wppy", "ESV", "spa_rvr")) {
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

    private fun luther(bookId: Int, chapter: Int) = ChapterAudioItem("deu_l12", bookId, chapter, AudioNarrator.WORDPROJECT)

    @Test
    fun `Luther 1912 plays from HelloAO's copy, except the chapters its recording splits differently`() {
        assertTrue(ChapterAudio.hasAudio("deu_l12"))
        assertEquals(listOf(AudioNarrator.WORDPROJECT), ChapterAudio.narrators("deu_l12"))
        assertEquals(
            "https://audio.bible.helloao.org/api/deu_l12/JHN/3/audio/wordproject.mp3",
            ChapterAudio.url(luther(43, 3))
        )
        // The breaks the #537 measurement found, and the one with no file at all (Joel 3).
        for ((book, chapter) in listOf(4 to 16, 4 to 17, 11 to 4, 11 to 5, 13 to 5, 13 to 6, 16 to 3, 16 to 4, 29 to 2, 29 to 3, 39 to 3, 39 to 4)) {
            val item = luther(book, chapter)
            assertNull("$book $chapter", ChapterAudio.url(item))
            assertFalse(ChapterAudio.isRecorded("deu_l12", book, chapter))
            assertTrue(ChapterAudio.isUnrecorded("deu_l12", book, chapter))
            // Its media id is refused too, so a stale notification can't bring it back.
            assertNull(ChapterAudio.parseMediaId(item.mediaId))
        }
        // Neighbours away from a break, and the whole New Testament but Revelation 12/13, play.
        for ((book, chapter) in listOf(4 to 15, 4 to 18, 29 to 1, 1 to 1, 19 to 23, 43 to 3, 45 to 16, 47 to 13, 64 to 1, 66 to 22)) {
            assertTrue("$book $chapter", ChapterAudio.isRecorded("deu_l12", book, chapter))
        }
        // The same chapters in other versions are untouched.
        assertTrue(ChapterAudio.isRecorded("kjv", 29, 3))
        assertFalse(ChapterAudio.isUnrecorded("kjv", 29, 3))
    }

    @Test
    fun `the Luther exception list names only real chapters, and leaves most of the Bible playing`() {
        var excluded = 0
        for ((code, chapters) in LutherChapterBreaks.unrecorded) {
            val bookId = UsfmBookCodes.bookId(code)
            assertTrue(code, bookId != null)
            for (chapter in chapters) assertTrue("$code $chapter", chapter in 1..BibleBooks.getChapterCount(bookId!!))
            excluded += chapters.size
        }
        assertEquals(76, excluded)
    }

    @Test
    fun `listening through a book stops before an unrecorded chapter instead of skipping it`() {
        // Numbers 15 ends: 16 and 17 aren't recorded, so nothing is queued and the player says so.
        assertNull(ChapterAudio.playableNext(luther(4, 15)))
        assertEquals(luther(4, 16), ChapterAudio.unrecordedNext(luther(4, 15)))
        // From 18 on it plays on as usual.
        assertEquals(luther(4, 19), ChapterAudio.playableNext(luther(4, 18)))
        assertNull(ChapterAudio.unrecordedNext(luther(4, 18)))
        // Joel 1 stops before 2, and Malachi 2 before 3.
        assertEquals(luther(29, 2), ChapterAudio.unrecordedNext(luther(29, 1)))
        assertEquals(luther(39, 3), ChapterAudio.unrecordedNext(luther(39, 2)))
        // Other versions go on through those chapters, and Revelation 22 is still the end.
        val kjvJoel1 = ChapterAudioItem("kjv", 29, 1, AudioNarrator.WORDPROJECT)
        assertEquals(kjvJoel1.copy(chapter = 2), ChapterAudio.playableNext(kjvJoel1))
        assertNull(ChapterAudio.unrecordedNext(kjvJoel1))
        assertNull(ChapterAudio.unrecordedNext(luther(66, 22)))
    }

    @Test
    fun `an ESV chapter plays through our server, read by Crossway (#422)`() {
        assertTrue(ChapterAudio.hasAudio(EsvBible.ID))
        assertEquals(listOf(AudioNarrator.CROSSWAY), ChapterAudio.narrators(EsvBible.ID))
        val esvJohn3 = ChapterAudioItem(EsvBible.ID, bookId = 43, chapter = 3, narrator = AudioNarrator.CROSSWAY)

        assertEquals("https://treasuredword.onrender.com/api/v1/esv/audio/43/3", ChapterAudio.url(esvJohn3))
        assertEquals(esvJohn3, ChapterAudio.parseMediaId(esvJohn3.mediaId))
        assertEquals(esvJohn3.copy(chapter = 4), ChapterAudio.playableNext(esvJohn3))
        assertNull("another version's narrator", ChapterAudio.url(esvJohn3.copy(narrator = AudioNarrator.SOUER)))
        assertNull("not a chapter", ChapterAudio.url(esvJohn3.copy(chapter = 22)))
        assertNull("Crossway didn't record the BSB", ChapterAudio.url(john3.copy(narrator = AudioNarrator.CROSSWAY)))
    }
}
