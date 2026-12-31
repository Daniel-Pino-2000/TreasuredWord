package com.application.bibleapp.server.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One Bible word in another language is searched as its English word (#671). */
class BibleWordsTest {

    @Test
    fun theReportedWordsAreFaithAndGrace() {
        for (word in listOf("foi", "Glaube", "fe", "fé", "iman", "pananampalataya", "imani", "믿음", "信心")) assertEquals("faith", BibleWords.english(word), word)
        for (word in listOf("biyaya", "neema", "gracia", "graça", "grâce", "Gnade", "anugerah", "은혜", "恩典")) assertEquals("grace", BibleWords.english(word), word)
    }

    @Test
    fun articlesCaseAccentsAndPunctuationDontMatter() {
        for (query in listOf("la foi", "Der Glaube", "FE", " la  fe ", "¿fe?")) assertEquals("faith", BibleWords.english(query), query)
        for (query in listOf("l'espérance", "L’espérance", "esperance", "a esperança")) assertEquals("hope", BibleWords.english(query), query)
        assertEquals("sin", BibleWords.english("peche"))
        assertEquals("sin", BibleWords.english("Su\u0308nde"), "a separate accent, as some keyboards send it")
        assertEquals("repentance", BibleWords.english("Busse"))
        assertEquals("the Holy Spirit", BibleWords.english("El Espiritu Santo"))
    }

    @Test
    fun anythingElseIsSearchedAsTyped() {
        for (query in listOf(
            "faith", "sin", "angel", "force", "patience", "la foi en Dieu", "mi fe", "하나님의 사랑", "나는 믿음이 없어요", "l'", "la", "", "???",
            "pêche" // fishing, not péché
        )) assertNull(BibleWords.english(query), query)
    }

    @Test
    fun noWordIsListedForTwoEnglishOnes() {
        val meanings = BibleWords.entries.flatMap { (english, words) -> words.map { BibleWords.plain(BibleWords.normalized(it)) to english } }
            .groupBy({ it.first }, { it.second }).filterValues { it.distinct().size > 1 }
        assertEquals(emptyMap(), meanings)
        assertTrue(BibleWords.entries.size >= 50)
        assertEquals(BibleWords.entries.size, BibleWords.entries.map { it.first }.distinct().size)
    }

    /** The crisis card is matched on what's embedded, so a cry for help must never be swapped for a word. */
    @Test
    fun nothingAboutDyingOrDespairIsListed() {
        val distress = Regex("\\b(death|dying|die|dead|kill|suicid|murder|despair|depress|hopeless|sad|sorrow|grief|suffer|pain|abuse|harm|alone|lonel)", RegexOption.IGNORE_CASE)
        assertEquals(emptyList(), BibleWords.entries.map { it.first }.filter { distress.containsMatchIn(it) })
        for (query in listOf("suicidio", "suicide", "Selbstmord", "bunuh diri", "자살", "自杀", "muerte", "mort", "Tod", "kifo")) assertNull(BibleWords.english(query), query)
    }
}
