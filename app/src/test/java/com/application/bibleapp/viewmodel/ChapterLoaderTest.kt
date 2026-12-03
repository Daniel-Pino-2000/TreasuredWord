package com.application.bibleapp.viewmodel

import com.application.bibleapp.components.nextStop
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseLocationDto
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** #466: a chapter is shown once, all of it together, and only the chapter asked for last. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChapterLoaderTest {

    /** A repository that takes [latencyMillis] (or [latencyFor]) to read a chapter. */
    private class FakeChapters(private val latencyMillis: Long = 0, private val latencyFor: (ChapterRef) -> Long? = { null }) {
        val reads = mutableListOf<ChapterRef>()

        suspend fun read(ref: ChapterRef): ChapterContent {
            reads += ref
            delay(latencyFor(ref) ?: latencyMillis)
            val verse = VerseUI(id = null, text = "${ref.bookId}:${ref.chapter}", bookId = ref.bookId, chapter = ref.chapter, verse = 1)
            return ChapterContent(
                bookId = ref.bookId,
                chapter = ref.chapter,
                verses = listOf(verse),
                highlights = listOf(highlightOn(ref))
            )
        }
    }

    private class Shown {
        val all = mutableListOf<ChapterContent>()
        val last get() = all.last()
        fun show(content: ChapterContent) { all += content }
    }

    private fun TestScope.loader(fake: FakeChapters, shown: Shown) = ChapterLoader(this, fake::read, shown::show)

    @Test
    fun `a chapter read quickly is shown once, with its text and highlights together`() = runTest {
        val shown = Shown()
        val loader = loader(FakeChapters(latencyMillis = 20), shown)

        loader.open(ChapterRef(43, 3))
        advanceUntilIdle()

        assertEquals(1, shown.all.size)
        assertEquals(ChapterRef(43, 3), shown.last.ref)
        assertEquals(listOf("43:3"), shown.last.verses.map { it.text })
        assertEquals(listOf(highlightOn(ChapterRef(43, 3))), shown.last.highlights)
        assertFalse(shown.last.isLoading)
    }

    @Test
    fun `nothing changes on screen until the new chapter is ready`() = runTest {
        val shown = Shown()
        val loader = loader(FakeChapters(latencyMillis = 100), shown)

        loader.open(ChapterRef(1, 1))
        advanceTimeBy(99)

        assertTrue(shown.all.isEmpty())
    }

    @Test
    fun `a slow chapter shows itself loading, never the old text, then the text`() = runTest {
        val shown = Shown()
        val loader = loader(FakeChapters(latencyFor = { if (it.bookId == 2) 2_000 else 0 }), shown)
        loader.open(ChapterRef(1, 50))
        advanceUntilIdle()

        loader.open(ChapterRef(2, 1))
        advanceTimeBy(ChapterLoader.LOADING_DELAY_MILLIS + 1)

        assertEquals(ChapterContent.loading(ChapterRef(2, 1)), shown.last)
        assertTrue(shown.last.verses.isEmpty())

        advanceUntilIdle()
        assertEquals(ChapterRef(2, 1), shown.last.ref)
        assertFalse(shown.last.isLoading)
        assertEquals(listOf("2:1"), shown.last.verses.map { it.text })
    }

    @Test
    fun `an older, slower load never replaces the chapter asked for after it`() = runTest {
        val shown = Shown()
        // The first book is slow (network), the second one quick (on the device).
        val loader = loader(FakeChapters(latencyFor = { if (it.bookId == 66) 3_000 else 10 }), shown)

        loader.open(ChapterRef(66, 1))
        advanceTimeBy(50)
        loader.open(ChapterRef(19, 23))
        advanceUntilIdle()

        assertEquals(ChapterRef(19, 23), shown.last.ref)
        assertTrue(shown.all.none { it.bookId == 66 })
    }

    @Test
    fun `tapping Next quickly several times ends on the right chapter`() = runTest {
        val shown = Shown()
        val fake = FakeChapters(latencyMillis = 80)
        val loader = loader(fake, shown)
        val chapterCount = { book: Int -> if (book == 1) 50 else 40 }
        loader.open(ChapterRef(1, 48))
        advanceUntilIdle()

        // As BibleViewModel.nextChapter does: from the chapter asked for last, not the one shown.
        fun next() {
            val from = loader.requested!!
            val stop = nextStop(from.bookId, from.chapter, chapterCount, bookCount = 66)!!
            loader.open(ChapterRef(stop.book, stop.chapter))
        }
        repeat(4) {
            next()
            advanceTimeBy(30)
        }
        advanceUntilIdle()

        // Genesis 48 → 49, 50, Exodus 1, Exodus 2.
        assertEquals(ChapterRef(2, 2), shown.last.ref)
        assertEquals(ChapterRef(2, 2), loader.requested)
        // Only the last one finished; the ones passed over never reached the screen.
        assertEquals(listOf(ChapterRef(1, 48), ChapterRef(2, 2)), shown.all.map { it.ref })
    }

    @Test
    fun `after-shown work runs only for the chapter that stayed`() = runTest {
        val shown = Shown()
        val loader = loader(FakeChapters(latencyMillis = 50), shown)
        val saved = mutableListOf<ChapterRef>()

        loader.open(ChapterRef(1, 1)) { saved += it.ref }
        runCurrent()
        loader.open(ChapterRef(1, 2)) { saved += it.ref }
        advanceUntilIdle()

        assertEquals(listOf(ChapterRef(1, 2)), saved)
    }

    private companion object {
        fun highlightOn(ref: ChapterRef) = Highlight(
            localId = ref.bookId * 1000L + ref.chapter,
            remoteId = null,
            versionId = "kjv",
            verses = listOf(VerseLocationDto(ref.bookId, ref.chapter, 1)),
            color = 0,
            createdAt = "2026-12-01T00:00:00Z",
            updatedAt = "2026-12-01T00:00:00Z"
        )
    }
}
