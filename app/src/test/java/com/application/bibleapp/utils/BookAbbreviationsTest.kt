package com.application.bibleapp.utils

import com.application.bibleapp.utils.BookAbbreviations.abbreviate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The arrow pills' short book names at a book's edge (#581), from each version's own names
 *  (helloao's book lists, checked 2026-12-24). Offline: just the names. */
class BookAbbreviationsTest {

    @Test
    fun `English names use the usual short forms`() {
        assertEquals("Gen", abbreviate(1, "Genesis"))
        assertEquals("Mal", abbreviate(39, "Malachi"))
        assertEquals("Matt", abbreviate(40, "Matthew"))
        assertEquals("Rom", abbreviate(45, "Romans"))
        assertEquals("1 Cor", abbreviate(46, "1 Corinthians"))
        assertEquals("1 Thess", abbreviate(52, "1 Thessalonians"))
        assertEquals("Song", abbreviate(22, "Song of Solomon"))
        assertEquals("Rev", abbreviate(66, "Revelation"))
    }

    @Test
    fun `Spanish names (RVG)`() {
        assertEquals("Gén", abbreviate(1, "Génesis"))
        assertEquals("Mal", abbreviate(39, "Malaquías"))
        assertEquals("Mat", abbreviate(40, "Mateo"))
        assertEquals("Rom", abbreviate(45, "Romanos"))
        assertEquals("1 Cor", abbreviate(46, "1 Corintios"))
        assertEquals("1 Tes", abbreviate(52, "1 Tesalonicenses"))
        assertEquals("Juan", abbreviate(43, "Juan"))
        assertEquals("Apo", abbreviate(66, "Apocalipsis"))
    }

    @Test
    fun `German names keep their numbering style (Luther 1912)`() {
        assertEquals("1. Mose", abbreviate(1, "1. Mose"))
        assertEquals("5. Mose", abbreviate(5, "5. Mose"))
        assertEquals("Röm", abbreviate(45, "Römer"))
        assertEquals("1. Kor", abbreviate(46, "1. Korinther"))
        assertEquals("1. Thes", abbreviate(52, "1. Thessalonicher"))
        assertEquals("Mal", abbreviate(39, "Maleachi"))
        assertEquals("Mat", abbreviate(40, "Matthäus"))
        assertEquals("Off", abbreviate(66, "Offenbarung"))
    }

    @Test
    fun `Filipino names drop their Mga and Ang`() {
        assertEquals("Roma", abbreviate(45, "Mga Taga-Roma"))
        assertEquals("1 Cor", abbreviate(46, "1 Mga Taga-Corinto"))
        assertEquals("Huk", abbreviate(7, "Mga Hukom"))
        assertEquals("Man", abbreviate(21, "Ang Mangangaral"))
        assertEquals("1 Hari", abbreviate(11, "1 Mga Hari"))
        assertEquals("Mal", abbreviate(39, "Malakias"))
        assertEquals("Mat", abbreviate(40, "Mateo"))
        assertEquals("Pah", abbreviate(66, "Pahayag"))
    }

    @Test
    fun `numbers written without a space or in Roman numerals`() {
        assertEquals("1 Sam", abbreviate(9, "1Samweli"))
        assertEquals("II Rey", abbreviate(12, "II Reyes"))
        // Not a number: Isaiah.
        assertEquals("Isa", abbreviate(23, "Isaías"))
    }

    @Test
    fun `names in other scripts stay whole`() {
        assertEquals("로마서", abbreviate(45, "로마서"))
        assertEquals("马太福音", abbreviate(40, "马太福音"))
        assertEquals("Рим", abbreviate(45, "Римлянам"))
    }

    @Test
    fun `Korean and Chinese names too long for the pill use their usual short forms (#661)`() {
        assertEquals("살전", abbreviate(52, "데살로니가전서"))
        assertEquals("계", abbreviate(66, "요한계시록"))
        assertEquals("林前", abbreviate(46, "哥林多前书"))
        assertEquals("帖後", abbreviate(53, "帖撒羅尼迦後書"))
    }

    @Test
    fun `odd spacing and empty names`() {
        assertEquals("1 Cor", abbreviate(46, "  1   Corintios "))
        assertEquals("", abbreviate(45, "   "))
    }
}
