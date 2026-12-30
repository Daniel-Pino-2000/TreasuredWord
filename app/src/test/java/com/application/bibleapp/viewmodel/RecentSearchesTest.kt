package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.utils.CrisisPhrases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search's Recent list and testament chips (#440). */
class RecentSearchesTest {

    private fun added(vararg queries: String): List<String> =
        queries.fold(emptyList()) { list, query -> RecentSearches.add(list, query) }

    @Test
    fun `newest first`() {
        assertEquals(listOf("grace", "love", "shepherd"), added("shepherd", "love", "grace"))
    }

    @Test
    fun `a search made again moves to the top instead of showing twice`() {
        assertEquals(listOf("shepherd", "grace", "love"), added("shepherd", "love", "grace", "shepherd"))
    }

    @Test
    fun `the same words in another case or spacing are one search, kept as last typed`() {
        assertEquals(listOf("The Lord is my shepherd"), added("the lord is  my shepherd", "  The Lord is my shepherd "))
    }

    @Test
    fun `blank searches change nothing`() {
        assertEquals(listOf("love"), added("love", "   ", ""))
    }

    @Test
    fun `keeps only the last eight`() {
        val list = added(*(1..12).map { "search $it" }.toTypedArray())
        assertEquals(RecentSearches.MAX, list.size)
        assertEquals("search 12", list.first())
        assertEquals("search 5", list.last())
    }

    @Test
    fun `stored and read back the same, line breaks inside a search become spaces`() {
        val list = added("love", "I feel\nanxious", "grace")
        assertEquals(listOf("grace", "I feel anxious", "love"), list)
        assertEquals(list, RecentSearches.decode(RecentSearches.encode(list)))
    }

    @Test
    fun `cleared or never saved reads as empty`() {
        assertEquals(emptyList<String>(), RecentSearches.decode(null))
        assertEquals(emptyList<String>(), RecentSearches.decode(RecentSearches.encode(emptyList())))
    }

    @Test
    fun `one search is removed whatever its case or spacing, the rest stay in order`() {
        assertEquals(listOf("grace", "love"), RecentSearches.remove(listOf("grace", "The Lord", "love"), " the  lord"))
        assertEquals(listOf("grace"), RecentSearches.remove(listOf("grace"), "love"))
    }

    // The list with the app's real crisis phrases, and what it last saved (#652).
    private var saved: List<String>? = null
    private fun recent(vararg stored: String) = RecentSearchList(stored.toList(), { saved = it }, CrisisPhrases::matches)

    @Test
    fun `a search the phone knows as a crisis is never kept, in any language`() {
        val recent = recent("grace")
        listOf("I want to die", "\"I want to die\"", "quiero morir", "죽고 싶어요").forEach(recent::add)
        assertEquals(listOf("grace"), recent.searches.value)
        assertNull(saved)
    }

    @Test
    fun `ordinary searches near a crisis phrase are still kept`() {
        val recent = recent()
        recent.add("die to self")
        recent.add("I feel alone")
        assertEquals(listOf("I feel alone", "die to self"), recent.searches.value)
        assertEquals(recent.searches.value, saved)
    }

    @Test
    fun `crisis searches kept before are removed when the list is loaded, from storage too`() {
        val recent = recent("grace", "I want to die", "love")
        assertEquals(listOf("grace", "love"), recent.searches.value)
        assertEquals(listOf("grace", "love"), saved)
    }

    @Test
    fun `a search the server calls a crisis is taken out and doesn't come back`() {
        val recent = recent("love")
        recent.add("Only the server knows")
        recent.onCrisis("Only the server knows")
        assertEquals(listOf("love"), saved)
        // Run again, or one of its verses opened.
        recent.add("only the  server knows")
        assertEquals(listOf("love"), recent.searches.value)
    }

    @Test
    fun `removing one and clearing all are saved`() {
        val recent = recent("grace", "love", "hope")
        recent.remove("love")
        assertEquals(listOf("grace", "hope"), recent.searches.value)
        assertEquals(listOf("grace", "hope"), saved)
        recent.clear()
        assertEquals(emptyList<String>(), saved)
    }

    private fun verse(bookId: Int) = VerseUI(id = bookId, text = "", bookId = bookId, chapter = 1, verse = 1)

    @Test
    fun `testament chips split at Malachi and Matthew`() {
        val verses = listOf(1, 19, 39, 40, 43, 66).map(::verse)
        assertEquals(verses, TestamentFilter.WHOLE_BIBLE.apply(verses))
        assertEquals(listOf(1, 19, 39), TestamentFilter.OLD_TESTAMENT.apply(verses).map { it.bookId })
        assertEquals(listOf(40, 43, 66), TestamentFilter.NEW_TESTAMENT.apply(verses).map { it.bookId })
    }

    @Test
    fun `a verse without a book shows only in the whole Bible`() {
        assertTrue(TestamentFilter.WHOLE_BIBLE.includes(null))
        assertFalse(TestamentFilter.OLD_TESTAMENT.includes(null))
        assertFalse(TestamentFilter.NEW_TESTAMENT.includes(null))
    }
}
