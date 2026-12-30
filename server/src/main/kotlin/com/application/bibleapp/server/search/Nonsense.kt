package com.application.bibleapp.server.search

import java.text.Normalizer

/**
 * Whether a search is keys hit at random ("asdfgh", "qwerty 12345"), which no verse fits (#653). Some
 * verse is always the closest, so those listed 20 verses of names.
 *
 * It's read off the letters, because closeness can't tell: "foi" (French faith) and "Glaube" (German)
 * are farther from every verse, Nave's entry and guide phrase than "aaaaaaa" is, so any limit that
 * stopped nonsense lost real one-word searches in other languages. Every word must be nonsense, and
 * when unsure it says no: made-up words that could be a name ("wug snarfle") still list verses.
 */
object Nonsense {
    /** QWERTY's rows, and where QWERTZ and AZERTY differ. */
    private val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm", "qwertzuiop", "yxcvbnm", "azertyuiop", "qsdfghjklm", "wxcvbn")
        .flatMap { listOf(it, it.reversed()) }

    private const val VOWELS = "aeiouyæœøı"
    private val space = Regex("\\s+")
    private val marks = Regex("\\p{M}+")

    fun matches(query: String): Boolean {
        val tokens = query.trim().lowercase().split(space).filter { it.isNotEmpty() }
        // An emoji can mean something; punctuation can't.
        if (tokens.isEmpty() || query.any { !it.isLetterOrDigit() && !it.isWhitespace() && !isPunctuation(it) }) return false
        val words = tokens.map { token -> token.filter { it.isLetter() } }.filter { it.isNotEmpty() }
        if (words.isNotEmpty()) return words.all(::isMash)
        val numbers = tokens.map { token -> token.filter { it.isDigit() } }.filter { it.isNotEmpty() }
        return numbers.all(::isRandomNumber)
    }

    private fun isMash(word: String): Boolean =
        isOneLetter(word) || word.all { it in '\u3131'..'\u318E' } || isKeyboardRun(word) || hasNoVowel(word)

    /** "aaaa", "ㅋㅋㅋ"; "iii" may be a Roman numeral. */
    private fun isOneLetter(word: String) = word.length >= 3 && word.all { it == word[0] } && word[0] != 'i'

    /**
     * Five keys in a row, or a whole word of four from the end of a row ("asdf"). Four anywhere is too
     * few: "liberty" and "poverty" have e-r-t-y, and "Wert" is German for worth.
     */
    private fun isKeyboardRun(word: String): Boolean =
        word.windowed(RUN).any { run -> rows.any { run in it } } ||
            (word.length == RUN - 1 && rows.any { it.startsWith(word) || it.endsWith(word) })

    /** Only for the Latin alphabet, without its accents: Hebrew and Arabic don't write their vowels. */
    private fun hasNoVowel(word: String): Boolean {
        val plain = marks.replace(Normalizer.normalize(word, Normalizer.Form.NFD), "")
        return plain.length >= RUN && plain.all { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN } &&
            plain.none { it in VOWELS }
    }

    /** "12345", but not the Bible's own: 666, 144000, or the 603550 of Israel's census. */
    private fun isRandomNumber(number: String) = number.length >= RUN && !number.endsWith('0')

    private fun isPunctuation(c: Char): Boolean = when (Character.getType(c).toByte()) {
        Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
        Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION,
        // Accents: in decomposed text, "é" is an "e" and one of these.
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK -> true
        else -> false
    }

    private const val RUN = 5
}
