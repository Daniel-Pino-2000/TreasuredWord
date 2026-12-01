package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
