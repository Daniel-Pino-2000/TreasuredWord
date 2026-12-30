package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What an Exact words search finds: words with apostrophes and hyphens (#644) and phrases (#648). */
class SearchQueryTest {

    private fun finds(query: String, verse: String) = SearchQuery.parse(query).matches(verse)

    @Test
    fun `God's finds only God's, with either apostrophe on either side`() {
        for (query in listOf("God's", "God’s", "god's")) {
            assertTrue(finds(query, "the hill of God's house"))
            assertTrue(finds(query, "the hill of God’s house"))
            assertFalse(finds(query, "And God said, he shall send"))
            assertFalse(finds(query, "the gods sing"))
        }
    }

    @Test
    fun `the end of a contraction isn't the start of a longer word`() {
        assertFalse(finds("you've", "you very man"))
        assertFalse(finds("they're", "they received him"))
        assertTrue(finds("you've", "you’ve heard"))
    }

    @Test
    fun `French and Filipino words with an apostrophe or a hyphen are one word`() {
        assertTrue(finds("l'amour", "car l’amour est de Dieu"))
        assertFalse(finds("l'amour", "l'homme sans amour"))
        assertFalse(finds("d'amour", "Dieu est amour"))
        assertTrue(finds("pag-ibig", "Ang Dios ay pag-ibig"))
        assertFalse(finds("pag-ibig", "pag ang ibig niya"))
        assertTrue(finds("anak-anak", "hai anak-anakku"))
        assertFalse(finds("anak-anak", "anak itu dan anaknya"))
    }

    @Test
    fun `its last part can still be the start of a longer word, and its first must start one`() {
        assertTrue(finds("l'am", "l'amour"))
        assertFalse(finds("man's", "the woman's seed"))
    }

    @Test
    fun `a phrase in quotation marks needs its words together, in order`() {
        assertTrue(finds("\"in the beginning\"", "In the beginning God created"))
        assertFalse(finds("\"in the beginning\"", "the beginning in the land"))
        assertFalse(finds("\"in the beginning\"", "in the beginnings of your months"))
        assertTrue(finds("in the beginning", "the beginning in the land"))
    }

    @Test
    fun `every language's quotation marks work, and one still open is a phrase too`() {
        for (query in listOf("\"fear not\"", "“fear not”", "„fear not“", "«fear not»", "« fear not »", "»fear not«", "‹fear not›", "「fear not」", "『fear not』", "\"fear no", "“fear not")) {
            assertTrue(query, finds(query, "Fear not, little flock"))
            assertFalse(query, finds(query, "not one shall fear"))
        }
    }

    @Test
    fun `quoted and loose words together are all needed`() {
        assertTrue(finds("\"kingdom of God\" come", "come into the kingdom of God"))
        assertFalse(finds("\"kingdom of God\" come", "the kingdom of God"))
        assertFalse(finds("\"kingdom of God\" come", "God shall come, of a kingdom"))
    }

    @Test
    fun `a stray quotation mark or only punctuation finds nothing of its own`() {
        assertTrue(finds("love\"", "love"))
        assertTrue(SearchQuery.parse("\"\"").terms.isEmpty())
        assertFalse(finds("\"?!\"", "anything"))
    }

    @Test
    fun `Korean and Chinese phrases`() {
        assertTrue(finds("“서로 사랑”", "너희도 서로 사랑하라"))
        assertFalse(finds("“서로 사랑”", "사랑으로 서로"))
        assertTrue(finds("“彼此相爱”", "你們要彼此相愛"))
        assertTrue(finds("「彼此 相爱」", "你们要彼此相爱"))
        assertFalse(finds("「彼此 相爱」", "相爱的人彼此"))
        // Not in quotation marks: as before, two words that can be anywhere.
        assertTrue(finds("甚至，世人", "神爱世人甚至"))
    }

    @Test
    fun `several words without quotation marks can be read as a phrase, for the ones to list first`() {
        val phrase = SearchQuery.parse("in the beginning").asPhrase!!
        assertTrue(phrase.matches("In the beginning was the Word"))
        assertFalse(phrase.matches("the beginning in the land"))
        assertNotNull(SearchQuery.parse("서로 사랑").asPhrase!!.takeIf { it.matches("서로 사랑하라") })
        assertNull(SearchQuery.parse("grace").asPhrase)
        assertNull(SearchQuery.parse("God's").asPhrase)
        assertNull(SearchQuery.parse("\"in the beginning\"").asPhrase)
    }

    @Test
    fun `the ESV's search is asked for words together in straight quotation marks`() {
        assertEquals("in the beginning", crosswayQuery("in the beginning"))
        assertEquals("\"in the beginning\"", crosswayQuery("“in the beginning”"))
        assertEquals("\"god s\" love", crosswayQuery("God’s love"))
        assertEquals("\"mercy seat\"", crosswayQuery("mercy-seat"))
    }

    @Test
    fun `the same words without their quotation marks (#649)`() {
        assertEquals("love one another", withoutQuotes("\"love one another\""))
        assertEquals("amor de Dios", withoutQuotes("«amor de Dios»"))
        assertEquals("Liebe Gottes", withoutQuotes("„Liebe Gottes“"))
        assertEquals("彼此 相爱", withoutQuotes("「彼此」 相爱"))
        assertEquals("love one another", withoutQuotes("love \"one another\""))
        assertTrue(hasQuotes("love \"one"))
        assertEquals("love one another", unquoted("\"love one another\""))
        for (query in listOf("love \"one another\"", "\"love\" \"one\"", "\"love", "love", "")) assertEquals(query, unquoted(query))
        assertFalse(hasQuotes("God's love"))
    }
}
