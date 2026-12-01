package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The book picker's groups and Recent places (#440). */
class BookGroupsTest {

    @Test
    fun `every book of the 66 is in exactly one group`() {
        for (id in 1..66) {
            assertEquals("book $id", 1, BookGroup.entries.count { id in it.books })
        }
    }

    @Test
    fun `groups follow the usual table of contents`() {
        assertEquals(BookGroup.LAW, BookGroup.of(5))
        assertEquals(BookGroup.WISDOM, BookGroup.of(19))
        assertEquals(BookGroup.GOSPELS, BookGroup.of(43))
        assertEquals(BookGroup.NEW_HISTORY, BookGroup.of(44))
        assertEquals(BookGroup.GENERAL_LETTERS, BookGroup.of(58))
        assertEquals(BookGroup.PROPHECY, BookGroup.of(66))
    }

    @Test
    fun `a newer chapter of the same book replaces the older one and moves to the front`() {
        val list = listOf(RecentPlace(19, 23), RecentPlace(43, 2))
        assertEquals(listOf(RecentPlace(43, 5), RecentPlace(19, 23)), RecentPlaces.add(list, RecentPlace(43, 5)))
    }

    @Test
    fun `only the newest places are kept`() {
        var list = emptyList<RecentPlace>()
        for (book in 1..10) list = RecentPlaces.add(list, RecentPlace(book, 1))
        assertEquals(RecentPlaces.MAX, list.size)
        assertEquals(10, list.first().bookId)
    }

    @Test
    fun `saved places read back, and bad values are skipped`() {
        val list = listOf(RecentPlace(43, 3), RecentPlace(19, 23))
        assertEquals(list, RecentPlaces.decode(RecentPlaces.encode(list)))
        assertEquals(listOf(RecentPlace(1, 1)), RecentPlaces.decode("x,99:1,1:1,2:0,3"))
        assertTrue(RecentPlaces.decode(null).isEmpty())
    }
}
