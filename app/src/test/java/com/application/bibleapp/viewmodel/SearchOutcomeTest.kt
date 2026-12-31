package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What TalkBack is told about a search (#650). */
class SearchOutcomeTest {

    private val verse = VerseUI(id = 1, bookId = 43, chapter = 11, verse = 35, text = "Jesus wept.")
    private val found = SearchUiState(query = "wept", results = listOf(verse))

    private fun outcome(state: SearchUiState, typed: String = "wept") = wordsOutcome(state, typed)

    @Test
    fun `nothing is said before a search, or for the words typed before`() {
        assertNull(outcome(SearchUiState(), typed = ""))
        assertNull(outcome(SearchUiState(), typed = "w"))
        assertNull(outcome(found, typed = "wept over"))
    }

    @Test
    fun `a finished search is found, none or failed`() {
        assertEquals(SearchOutcome.FOUND, outcome(found))
        assertEquals(SearchOutcome.FOUND, outcome(found, typed = "wept "))
        assertEquals(SearchOutcome.NONE, outcome(SearchUiState(query = "wept")))
        assertEquals(SearchOutcome.FAILED, outcome(SearchUiState(query = "wept", hasError = true)))
    }

    @Test
    fun `a licensed version is searching from its first batch to its last`() {
        val batches = listOf(
            found.copy(isSearching = true),
            found.copy(results = emptyList(), canLoadMore = true),
            found.copy(canLoadMore = true),
            found.copy(canLoadMore = true, isLoadingMore = true, loadsDone = 1)
        )
        assertEquals(setOf(SearchOutcome.SEARCHING), batches.map { outcome(it) }.toSet())
        assertEquals(SearchOutcome.FOUND, outcome(found.copy(loadsDone = 2)))
        assertEquals(SearchOutcome.FOUND, outcome(found.copy(loadsDone = 2, truncated = true)))
    }

    @Test
    fun `a batch that fails ends it, without claiming there are none`() {
        val failed = found.copy(canLoadMore = true, moreFailed = true)
        assertEquals(SearchOutcome.FOUND, outcome(failed))
        assertEquals(SearchOutcome.FAILED, outcome(failed.copy(results = emptyList())))
    }

    @Test
    fun `by meaning`() {
        fun outcome(status: MeaningSearchStatus, results: Int = 0) =
            meaningOutcome(MeaningSearchState("I feel alone", status, List(results) { MeaningVerse(19, 23, 4, "", "kjv") }), moved = false)
        assertNull(outcome(MeaningSearchStatus.IDLE))
        assertEquals(SearchOutcome.SEARCHING, outcome(MeaningSearchStatus.WAKING))
        assertEquals(SearchOutcome.SEARCHING, outcome(MeaningSearchStatus.SEARCHING))
        assertEquals(SearchOutcome.FOUND, outcome(MeaningSearchStatus.DONE, results = 1))
        assertEquals(SearchOutcome.NONE, outcome(MeaningSearchStatus.DONE))
        assertEquals(SearchOutcome.FAILED, outcome(MeaningSearchStatus.OFFLINE))
        assertEquals(SearchOutcome.FAILED, outcome(MeaningSearchStatus.UNAVAILABLE))
    }

    @Test
    fun `a switch to By meaning by itself is said until the search runs, whatever is typed next`() {
        fun outcome(status: MeaningSearchStatus) = meaningOutcome(MeaningSearchState("I feel alone", status), moved = true)
        assertEquals(SearchOutcome.OFFERED, outcome(MeaningSearchStatus.IDLE))
        assertEquals(SearchOutcome.SEARCHING, outcome(MeaningSearchStatus.SEARCHING))
        fun key(query: String) = announcementKey(SearchOutcome.OFFERED, 0, SearchMode.MEANING, query, "kjv")
        assertEquals(key("I feel"), key("I feel alone"))
    }

    @Test
    fun `a search is one announcement while it runs, and its end is one per version`() {
        fun key(outcome: SearchOutcome, versionId: String?, asked: Int = 0, mode: SearchMode = SearchMode.WORDS) =
            announcementKey(outcome, asked, mode, "wept", versionId)
        // The version is only known once the first batch is there.
        assertEquals(key(SearchOutcome.SEARCHING, null), key(SearchOutcome.SEARCHING, "nasb"))
        assertNotEquals(key(SearchOutcome.FOUND, "kjv"), key(SearchOutcome.FOUND, "nasb"))
        assertEquals(key(SearchOutcome.FOUND, "kjv", mode = SearchMode.MEANING), key(SearchOutcome.FOUND, "nasb", mode = SearchMode.MEANING))
        assertNotEquals(key(SearchOutcome.FAILED, "kjv", asked = 0), key(SearchOutcome.FAILED, "kjv", asked = 1))
    }
}
