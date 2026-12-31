package com.application.bibleapp.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which of "Exact words" and "By meaning" a search runs in (#435). */
class SearchModeTest {

    private val references = setOf("John 3:16", "Juan 3:16", "Psalm 23")
    private fun wordsOnly(query: String) = isWordsOnly(query) { it in references }
    private fun mode(query: String, choice: SearchMode? = null) = searchModeFor(query, choice, ::wordsOnly)

    @Test
    fun `the app guesses from the words`() {
        assertEquals(SearchMode.WORDS, mode("shepherd"))
        assertEquals(SearchMode.MEANING, mode("I feel anxious"))
        assertEquals(SearchMode.MEANING, mode("what does the Bible say about worry"))
        assertEquals(SearchMode.WORDS, mode(""))
    }

    @Test
    fun `a verse reference always goes to the verse`() {
        assertEquals(SearchMode.WORDS, mode("John 3:16"))
        assertEquals(SearchMode.WORDS, mode("Juan 3:16", choice = SearchMode.MEANING))
        assertEquals(SearchMode.WORDS, mode(" Psalm 23 ", choice = SearchMode.MEANING))
    }

    @Test
    fun `a quoted phrase is exact words`() {
        assertEquals(SearchMode.WORDS, mode("\"I feel\"", choice = SearchMode.MEANING))
        assertEquals(SearchMode.WORDS, mode("«je me sens seul»"))
    }

    @Test
    fun `the person's choice wins over the guess`() {
        assertEquals(SearchMode.MEANING, mode("shepherd", choice = SearchMode.MEANING))
        assertEquals(SearchMode.WORDS, mode("I feel anxious", choice = SearchMode.WORDS))
        // Kept while typing starts, so the switch doesn't flicker on the first letter.
        assertEquals(SearchMode.MEANING, mode("I", choice = SearchMode.MEANING))
        // And on the empty screen, which shows that mode's examples.
        assertEquals(SearchMode.MEANING, mode("", choice = SearchMode.MEANING))
    }

    @Test
    fun `typing that moves the switch to By meaning counts until it moves back`() {
        fun typing(vararg queries: String, choice: SearchMode? = null): Boolean {
            var shown = mode("", choice)
            var moved = false
            for (query in queries) {
                val next = mode(query, choice)
                moved = movedToMeaning(shown, next, already = moved)
                shown = next
            }
            return moved
        }
        assertEquals(false, typing("shepherd"))
        assertEquals(true, typing("I", "I feel", "I feel alone"))
        assertEquals(false, typing("I feel alone", "John 3:16"))
        // Already there by the person's own tap: nothing moved.
        assertEquals(false, typing("I feel alone", choice = SearchMode.MEANING))
    }
}
