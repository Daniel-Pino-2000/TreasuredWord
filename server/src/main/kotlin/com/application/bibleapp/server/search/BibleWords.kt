package com.application.bibleapp.server.search

import java.text.Normalizer

/**
 * One Bible word typed in another language, as its English word (#671). A single word gives the
 * vectors little to go on: French "foi" (faith) is no closer than 0.45 to any verse, and listed
 * unclean birds. The keywords list and Nave's entries, which carry a one-word search, are in
 * English. So "foi" is searched as "faith", and gives the same verses.
 *
 * Only a whole search that is on the list ([PATH]), with or without an article ("la foi"); any
 * other is searched as it was typed. It costs nothing: the English word is embedded instead.
 */
object BibleWords {
    const val PATH = "search/bible_words.txt"

    /** es, pt, fr, de, id, fil, sw, ko, zh: the file's columns after the English word. */
    const val LANGUAGES = 9

    private val space = Regex("\\s+")
    private val marks = Regex("\\p{M}+")
    private val article = Regex("^(?:el|la|los|las|o|a|os|as|le|les|der|die|das|den|dem|ang|si) |^l'")

    /** English word to its words in the other languages, as written in the file. */
    internal val entries: List<Pair<String, List<String>>> by lazy {
        val text = requireNotNull(javaClass.classLoader.getResource(PATH)) { "$PATH is missing" }.readText()
        text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val cells = line.split('|').map { it.trim() }
            require(cells.size == LANGUAGES + 1) { "${cells[0]}: ${cells.size - 1} languages, not $LANGUAGES" }
            cells[0] to cells.drop(1).flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    private val byWord: Map<String, String> by lazy {
        entries.flatMap { (english, words) -> words.map { normalized(it) to english } }.toMap()
    }

    /** For "peche" typed without its accents. */
    private val byPlainWord: Map<String, String> by lazy { byWord.mapKeys { plain(it.key) } }

    /** What to search for instead of [query], or null to search it as typed. */
    fun english(query: String): String? {
        val word = normalized(query)
        return find(word) ?: article.find(word)?.let { find(word.substring(it.range.last + 1)) }
    }

    /** A word with other accents is another word: "pêche" (fishing) isn't "péché" (sin). */
    private fun find(word: String): String? = byWord[word] ?: if (plain(word) == word) byPlainWord[word] else null

    internal fun normalized(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }.replace(space, " ")

    internal fun plain(word: String): String =
        Normalizer.normalize(marks.replace(Normalizer.normalize(word, Normalizer.Form.NFD), ""), Normalizer.Form.NFC).replace("ß", "ss")
}
