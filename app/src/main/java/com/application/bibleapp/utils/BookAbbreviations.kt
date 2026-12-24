package com.application.bibleapp.utils

import com.application.bibleapp.data.model.BibleBooks

/**
 * A short form of a book's name for the reader's arrow pills at a book's edge ("Rom" over "16",
 * #581), in the Bible version's own language and spelling.
 *
 * None of the book data the app keeps has usable abbreviations: helloao's `shortName` is missing
 * for some Bibles (RVG, LSG), a USFM code for others ("gen", "1CO"), the full name for German,
 * and not saved with a download anyway; YouVersion's book index isn't saved either. So the short
 * form comes from the version's own book name: a fixed table for the English names, and for
 * every other name its number ("1", "1.") and the first letters of its main word ("1 Corintios"
 * → "1 Cor", "Römer" → "Röm", "Mga Taga-Roma" → "Roma"). Names in scripts that aren't written
 * with letters that way (Chinese, Korean, ...) stay whole; the pill shrinks them to fit.
 */
object BookAbbreviations {

    /** The short form of [name], the version's own name for book [bookId] (1–66). */
    fun abbreviate(bookId: Int, name: String): String {
        val clean = name.trim().replace(WHITESPACE, " ")
        if (clean.isEmpty()) return clean
        if (BibleBooks.getBookById(bookId)?.name.equals(clean, ignoreCase = true)) {
            return ENGLISH[bookId - 1]
        }
        if (!isAbbreviableScript(clean)) return clean

        val number = ARABIC_NUMBER.find(clean) ?: ROMAN_NUMBER.find(clean)
        val prefix = number?.groupValues?.get(1)
        var rest = if (number != null) clean.substring(number.range.last + 1) else clean
        // "Mga Taga-Roma", "Ang Mangangaral": the book is the word after these (Filipino).
        var stripped = true
        while (stripped) {
            stripped = false
            for (filler in FILLERS) {
                if (rest.length > filler.length && rest.startsWith(filler, ignoreCase = true)) {
                    rest = rest.substring(filler.length)
                    stripped = true
                }
            }
        }
        val word = rest.takeWhile { it.isLetter() }.ifEmpty { rest.substringBefore(' ') }
        val short = when {
            word.length <= WHOLE_WORD_MAX -> word
            // "Thessalonians", "Philipper", "Chronik": "The"/"Phi" say less than "Thes"/"Phil".
            word[1] == 'h' || word[1] == 'H' -> word.take(4)
            else -> word.take(3)
        }
        return if (prefix != null) "$prefix $short" else short
    }

    private fun isAbbreviableScript(text: String): Boolean = text.all { ch ->
        !ch.isLetter() || Character.UnicodeScript.of(ch.code) in ABBREVIABLE_SCRIPTS
    }

    private val ABBREVIABLE_SCRIPTS = setOf(
        Character.UnicodeScript.LATIN,
        Character.UnicodeScript.GREEK,
        Character.UnicodeScript.CYRILLIC
    )

    private val WHITESPACE = Regex("\\s+")

    /** "1 ", "1. ", "1" right before a letter ("1Samweli"), or a Roman "II " (a space needed,
     *  so "Isaías" isn't read as book "I"). */
    private val ARABIC_NUMBER = Regex("^([1-5]\\.?)\\s*(?=\\p{L})")
    private val ROMAN_NUMBER = Regex("^(I{1,3}\\.?)\\s+")

    private val FILLERS = listOf("Mga Taga-", "Mga ", "Ang ", "Sulat ni ", "The ")

    /** Names this short or shorter stay whole: "Juan", "Roma", "Mose", "Hari". */
    private const val WHOLE_WORD_MAX = 4

    /** The English names' usual short forms (SBL style), Genesis to Revelation. */
    private val ENGLISH = listOf(
        "Gen", "Exod", "Lev", "Num", "Deut", "Josh", "Judg", "Ruth", "1 Sam", "2 Sam",
        "1 Kgs", "2 Kgs", "1 Chr", "2 Chr", "Ezra", "Neh", "Esth", "Job", "Ps", "Prov",
        "Eccl", "Song", "Isa", "Jer", "Lam", "Ezek", "Dan", "Hos", "Joel", "Amos",
        "Obad", "Jonah", "Mic", "Nah", "Hab", "Zeph", "Hag", "Zech", "Mal",
        "Matt", "Mark", "Luke", "John", "Acts", "Rom", "1 Cor", "2 Cor", "Gal", "Eph",
        "Phil", "Col", "1 Thess", "2 Thess", "1 Tim", "2 Tim", "Titus", "Phlm", "Heb", "Jas",
        "1 Pet", "2 Pet", "1 John", "2 John", "3 John", "Jude", "Rev"
    )
}
