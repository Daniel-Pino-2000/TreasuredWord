package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.data.repository.BibleOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exact words' results by book, their bar, and the empty screen's examples (#596). */
class SearchGroupsTest {

    private fun verse(book: Int, chapter: Int = 1, verse: Int = 1) =
        VerseUI(id = null, text = "Made-up", bookId = book, chapter = chapter, verse = verse)

    @Test
    fun `books come in Bible order, and keep search's best-first order inside`() {
        // Whole-word matches first (43, 1), then words that only start like it (1:1 again, 19).
        val groups = groupByBook(listOf(verse(1, 29), verse(43, 3), verse(1, 10), verse(19)), paged = false)

        assertEquals(listOf(1, 19, 43), groups.map { it.bookId })
        assertEquals(listOf(29, 10), groups.first().verses.map { it.chapter })
    }

    @Test
    fun `paged results stay in the order they came, so new ones are always below`() {
        val first = listOf(verse(45), verse(43), verse(43, 2))
        val more = first + verse(45, 8)

        val groups = groupByBook(more, paged = true)

        assertEquals(listOf(45, 43, 45), groups.map { it.bookId })
        assertEquals(groups.size, groups.map { it.key }.distinct().size)
        assertEquals(groupByBook(first, paged = true).map { it.key }, groups.take(2).map { it.key })
    }

    @Test
    fun `verses with the phrase come first, and no row's key is there twice (#648)`() {
        val found = listOf(verse(1), verse(1, 2), verse(43), verse(45))
        for (paged in listOf(false, true)) {
            val groups = groupByPhrase(found, setOf(VerseRef(1, 2, 1), VerseRef(45, 1, 1)), paged)

            assertEquals(listOf(true, false), groups.map { it.withPhrase })
            assertEquals(listOf(listOf(1, 45), listOf(1, 43)), groups.map { group -> group.books.map { it.bookId } })
            val keys = groups.flatMap { group -> group.books.map { it.key } }
            assertEquals(keys.size, keys.distinct().size)
        }
    }

    @Test
    fun `no headings when all of the results, or none, have the phrase`() {
        val found = listOf(verse(1), verse(43))
        assertNull(groupByPhrase(found, emptySet(), paged = false).single().withPhrase)
        assertFalse(groupByPhrase(found, emptySet(), paged = false).single().marksPhrase)
        val all = groupByPhrase(found, setOf(VerseRef(1, 1, 1), VerseRef(43, 1, 1)), paged = false).single()
        assertNull(all.withPhrase)
        assertTrue(all.marksPhrase) // so "the" elsewhere in the verse isn't marked
    }

    @Test
    fun `every book belongs to one part of the Bible`() {
        val counts = BiblePart.counts((1..66).map { verse(it) })

        assertEquals(BiblePart.entries, counts.map { it.first })
        assertEquals(66, counts.sumOf { it.second })
    }

    @Test
    fun `parts without results are left out`() {
        val counts = BiblePart.counts(listOf(verse(19), verse(23), verse(28), verse(66), verse(44)))

        assertEquals(listOf(BiblePart.HISTORY to 1, BiblePart.POETRY to 1, BiblePart.PROPHETS to 3), counts)
    }

    @Test
    fun `results count as complete only when no more can be found`() {
        assertTrue(SearchUiState().isComplete)
        assertFalse(SearchUiState(canLoadMore = true).isComplete)
        assertFalse(SearchUiState(truncated = true).isComplete)
        assertTrue(SearchUiState(loadsDone = 2).isComplete)
        assertTrue(SearchUiState(loadsDone = 2).isPaged)
    }

    @Test
    fun `a search that may have missed some keeps its counts and bar, as a minimum (#703)`() {
        val licensed = SearchUiState(mayMissSome = true)
        assertFalse(licensed.isComplete)
        assertTrue(licensed.isFinished)
        assertFalse(licensed.isFindingMore)
        assertTrue(licensed.canShowSpread(TestamentFilter.WHOLE_BIBLE))
        assertTrue(licensed.isCompleteFor(TestamentFilter.NEW_TESTAMENT)) // so an empty testament isn't a blank list
        assertTrue(SearchUiState().isComplete) // fully saved, or a free Bible
        assertFalse(SearchUiState(truncated = true).isFinished)
    }

    @Test
    fun `the count says more are being found until all are, or one try fails (#636)`() {
        assertTrue(SearchUiState(canLoadMore = true).isFindingMore)
        assertTrue(SearchUiState(canLoadMore = true, isLoadingMore = true, loadsDone = 3).isFindingMore)
        assertFalse(SearchUiState(canLoadMore = true, moreFailed = true).isFindingMore)
        assertFalse(SearchUiState(loadsDone = 3).isFindingMore)
        assertFalse(SearchUiState(truncated = true).isFindingMore)
    }

    @Test
    fun `a testament is said to have none only once all of it was searched (#645)`() {
        val old = TestamentFilter.OLD_TESTAMENT
        val new = TestamentFilter.NEW_TESTAMENT
        val inPsalms = SearchUiState(truncated = true, inBibleOrder = BibleOrder(VerseRef(19, 68, 2)))
        assertFalse(inPsalms.isCompleteFor(old))
        assertFalse(inPsalms.isCompleteFor(new))
        // Past Malachi, the whole Old Testament is there, whether more is coming, failed or was cut.
        val inMatthew = BibleOrder(VerseRef(40, 21, 31))
        for (state in listOf(SearchUiState(truncated = true), SearchUiState(canLoadMore = true), SearchUiState(canLoadMore = true, moreFailed = true))) {
            assertTrue(state.copy(inBibleOrder = inMatthew).isCompleteFor(old))
            assertFalse(state.copy(inBibleOrder = inMatthew).isCompleteFor(new))
            assertFalse(state.copy(inBibleOrder = inMatthew).isCompleteFor(TestamentFilter.WHOLE_BIBLE))
            assertFalse(state.isCompleteFor(old)) // best first: any book may still come
        }
        assertTrue(SearchUiState().isCompleteFor(new))
    }

    @Test
    fun `the bar is there only when it's whole, or sure to fill up (#645)`() {
        val whole = TestamentFilter.WHOLE_BIBLE
        val fits = BibleOrder(VerseRef(19, 68, 2), total = 245, fits = true)
        assertTrue(SearchUiState(canLoadMore = true, inBibleOrder = fits).canShowSpread(whole))
        assertTrue(SearchUiState(loadsDone = 2, inBibleOrder = fits).canShowSpread(whole))
        assertFalse(SearchUiState(canLoadMore = true, moreFailed = true, inBibleOrder = fits).canShowSpread(whole))
        val tooMany = BibleOrder(VerseRef(19, 68, 2), total = 551)
        assertFalse(SearchUiState(canLoadMore = true, inBibleOrder = tooMany).canShowSpread(whole))
        assertFalse(SearchUiState(truncated = true, loadsDone = 4, inBibleOrder = tooMany).canShowSpread(whole))
        // Best-first results keep theirs from the first batch (#636).
        assertTrue(SearchUiState(canLoadMore = true).canShowSpread(whole))
    }

    @Test
    fun `the examples are grace and a phrase, and the rest are more to try`() {
        val phrases = searchPhrasesFor("kjv", emptyList())
        val examples = searchExamples(searchSuggestionsFor("kjv", emptyList()) + phrases, phrases)

        assertEquals("grace", examples.word)
        assertEquals("love one another", examples.phrase)
        assertEquals(listOf("love", "faith", "hope", "peace", "joy", "forgiveness"), examples.more)
    }

    @Test
    fun `without grace another word stands in, and nothing found leaves nothing`() {
        assertEquals(SearchExamples("gozo", null, listOf("paz")), searchExamples(listOf("gozo", "paz"), listOf("amor de Dios")))
        assertNull(searchExamples(emptyList(), listOf("amor de Dios")).word)
    }
}
