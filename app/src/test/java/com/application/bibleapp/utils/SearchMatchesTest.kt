package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/** The words Exact words' result cards mark (#440), found the way word search finds them. */
class SearchMatchesTest {

    private fun marked(text: String, query: String): List<String> =
        searchMatchRanges(text, SearchQuery.parse(query)).map { text.substring(it) }

    @Test
    fun `marks every word that starts with a searched word, whole`() {
        assertEquals(
            listOf("shepherd", "shepherd"),
            marked("I am the good shepherd: the good shepherd giveth his life for the sheep.", "shepherd")
        )
        assertEquals(listOf("loved", "love"), marked("For God so loved the world, love", "love"))
    }

    @Test
    fun `not inside a word, as search does not find it there`() {
        assertEquals(emptyList<String>(), marked("my beloved Son", "love"))
    }

    @Test
    fun `case and accents don't matter, the verse keeps its own`() {
        assertEquals(listOf("LORD"), marked("The LORD is my shepherd", "lord"))
        assertEquals(listOf("gracia"), marked("Por gracia sois salvos", "Grácia"))
        assertEquals(listOf("Graça"), marked("Graça e paz", "graca"))
    }

    @Test
    fun `each word of the search is marked`() {
        assertEquals(listOf("faith", "hope", "love"), marked("And now abideth faith, hope, charity: love", "love hope faith"))
    }

    @Test
    fun `punctuation ends a word`() {
        assertEquals(listOf("Lord"), marked("the Lord's day", "lord"))
    }

    @Test
    fun `Chinese marks just the match, in either script`() {
        assertEquals(listOf("爱"), marked("神爱世人", "爱"))
        assertEquals(listOf("愛"), marked("神愛世人", "爱"))
        assertEquals(listOf("世人"), marked("神爱世人，甚至", "世人"))
    }

    @Test
    fun `Korean marks the word the stem starts`() {
        assertEquals(listOf("사랑하사"), marked("하나님이 세상을 이처럼 사랑하사", "사랑"))
    }

    @Test
    fun `nothing to mark for an empty search`() {
        assertEquals(emptyList<String>(), marked("In the beginning", "  "))
    }

    @Test
    fun `a word with an apostrophe or a hyphen is marked as one piece, and stray letters aren't (#644)`() {
        assertEquals(listOf("God’s"), marked("God’s house shall stand, God said", "God's"))
        assertEquals(listOf("pag-ibig"), marked("Ang pag-ibig ay ibigay pag may ibig", "pag-ibig"))
        assertEquals(listOf("l'amour"), marked("Où est l'amour, le mois d'amour", "l’amour"))
    }

    @Test
    fun `a phrase in quotation marks is marked as one piece, its words elsewhere aren't (#648)`() {
        assertEquals(
            listOf("In the beginning"),
            marked("In the beginning was the word, in the day beginning", "\"in the beginning\"")
        )
        assertEquals(listOf("서로 사랑하라"), marked("너희는 서로 사랑하라 사랑은", "“서로 사랑”"))
        assertEquals(listOf("相爱"), marked("你们彼此相爱", "「相爱」"))
        assertEquals(listOf("彼此相愛"), marked("你們彼此相愛", "「彼此 相爱」"))
    }
}
