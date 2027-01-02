package com.application.bibleapp.utils

import com.application.bibleapp.utils.TextUtils.isWrittenWithoutSpaces
import com.application.bibleapp.utils.TextUtils.normalizeForSearch

/** Quotation marks a phrase search may start with, in the app's languages. */
internal const val OPENING_QUOTES = "\"“”„«»‹›「『"

/** Any of them may end one too („…“ in German, »…«), and these only end one. */
private const val CLOSING_QUOTES = "$OPENING_QUOTES」』"

/** Whether [query] keeps words together with quotation marks (#648). */
fun hasQuotes(query: String): Boolean = query.any { it in OPENING_QUOTES }

/** [query] to show inside quotation marks: without its own, when they're around all of it (#649). */
fun unquoted(query: String): String {
    val inside = query.drop(1).dropLast(1)
    return if (hasQuotes(query.take(1)) && query.last() in CLOSING_QUOTES && withoutQuotes(query) == inside) inside else query
}

/** [query] with its words free to be anywhere in the verse: the next try when a phrase finds nothing (#649). */
fun withoutQuotes(query: String): String =
    query.map { if (it in CLOSING_QUOTES) ' ' else it }.joinToString("").trim().replace("\\s+".toRegex(), " ")

/**
 * One thing an Exact words search looks for: a word, or words that must stand together, in order.
 * [parts] are normalized ([normalizeForSearch]). More than one is a phrase in quotation marks
 * (#648), or a word written with an apostrophe or a hyphen, which normalizing splits: "God's" is
 * `god s` (#644).
 *
 * A word must start a word of the verse (#95): "paz" finds "pazes" but not "capaz", "love" finds
 * "loved" but not "beloved", and Korean's endings still follow the stem (사랑하사). So only the last
 * part may be the start of a longer word, and not even that one if it [endsWhole]. Scripts written without spaces match
 * anywhere, as there's no word start to find.
 */
class SearchTerm(val parts: List<String>, val endsWhole: Boolean = false) {
    private val unspacedStart = parts.first().isWrittenWithoutSpaces()
    private val unspacedEnd = parts.last().isWrittenWithoutSpaces()

    /** Several parts of a script without spaces: a space typed or punctuated between them means nothing. */
    val ignoresSpaces: Boolean = parts.size > 1 && parts.all { it.isWrittenWithoutSpaces() }

    /** What to look for in a normalized verse with a space on each side (without any if [ignoresSpaces]). */
    val needle: String = needle(whole = endsWhole)

    /** Like [needle], but the last word whole too: such verses are listed first, so "amor" shows love
     *  before "amorreus" (Amorites), which starts the same way (#95). */
    val wholeNeedle: String = needle(whole = true)

    private fun needle(whole: Boolean): String =
        if (ignoresSpaces) parts.joinToString("")
        else (if (unspacedStart) "" else " ") + parts.joinToString(" ") + (if (whole && !unspacedEnd) " " else "")

    /** Whether [spaced], a normalized verse with a space on each side, has it. */
    fun isIn(spaced: String): Boolean = needle in if (ignoresSpaces) spaced.replace(" ", "") else spaced

    /** Whether the verse's word [word] can be this term's part number [index]. */
    fun partMatches(index: Int, word: String): Boolean {
        val part = parts[index]
        val open = index == parts.lastIndex && (unspacedEnd || !endsWhole)
        return when {
            word == part -> true
            open && word.startsWith(part) -> true
            else -> index == 0 && unspacedStart && word.endsWith(part)
        }
    }
}

/**
 * An Exact words search as typed, read once for everything that must agree on it: the phone's own
 * search (BibleDatabaseManager), the licensed versions' filter, the count, and the marks
 * ([searchMatchRanges]). A verse is found when it has every one of [terms].
 */
class SearchQuery private constructor(val terms: List<SearchTerm>, private val units: List<Unit>, private val hasQuotes: Boolean) {

    /** What was typed between two spaces: "God's" is one, of two parts. */
    private class Unit(val parts: List<String>) {
        /**
         * Whether its last part can't be the start of a longer word: the tail of a contraction or a
         * possessive. "God's" is `god s`, and would otherwise find "God said"; "you've", "you very".
         */
        val endsWhole = parts.size > 1 && (parts.last().length == 1 || parts.last() in CONTRACTION_TAILS)
    }

    /** The same words as one phrase, when several were typed without quotation marks (#648); null otherwise. */
    val asPhrase: SearchQuery? by lazy {
        if (hasQuotes || terms.size < 2) null else SearchQuery(listOf(phrase(units, finished = true)), units, hasQuotes = true)
    }

    /** Whether any word typed can also be the start of a longer one (#95): not in a finished phrase, nor "God's". */
    val findsLongerWords: Boolean get() = terms.any { !it.endsWhole }

    fun matches(text: String): Boolean {
        if (terms.isEmpty()) return false
        val spaced = " ${text.normalizeForSearch()} "
        return terms.all { it.isIn(spaced) }
    }

    /** Whether [text] has the words anywhere, together or not. */
    fun matchesWordsApart(text: String): Boolean {
        val words = terms.flatMap { it.parts }
        val spaced = " ${text.normalizeForSearch()} "
        return words.isNotEmpty() && words.all { SearchTerm(listOf(it)).isIn(spaced) }
    }

    companion object {
        private val CONTRACTION_TAILS = setOf("ll", "ve", "re")

        fun parse(query: String): SearchQuery {
            val terms = mutableListOf<SearchTerm>()
            val units = mutableListOf<Unit>()
            var hasQuotes = false
            for ((text, quoted, closed) in segments(query)) {
                val found = text.split(WHITESPACE).map { typed -> Unit(typed.normalizeForSearch().split(" ").filter { it.isNotEmpty() }) }
                    .filter { it.parts.isNotEmpty() }
                if (found.isEmpty()) continue
                units += found
                if (quoted) {
                    hasQuotes = true
                    terms += phrase(found, finished = closed)
                } else found.forEach { unit ->
                    // Chinese has no spaces to type: a comma between two words doesn't make them one.
                    if (unit.parts.all { it.isWrittenWithoutSpaces() }) unit.parts.mapTo(terms) { SearchTerm(listOf(it)) }
                    else terms += phrase(listOf(unit), finished = false)
                }
            }
            return SearchQuery(terms, units, hasQuotes)
        }

        /**
         * [units] together. A [finished] phrase means its last word as typed: "in the beginning" isn't
         * "in the beginnings", as in other search tools and Crossway's. Except in Korean, whose endings
         * are written onto the word (서로 사랑 is 서로 사랑하라 in the verse).
         */
        private fun phrase(units: List<Unit>, finished: Boolean): SearchTerm {
            val parts = units.flatMap { it.parts }
            return SearchTerm(parts, endsWhole = units.last().endsWhole || (finished && !parts.last().isHangul()))
        }

        private fun String.isHangul() = codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HANGUL }

        private data class Segment(val text: String, val quoted: Boolean, val closed: Boolean)

        /** [query] cut at its quotation marks. One left open runs to the end, as it does while it's being typed. */
        private fun segments(query: String): List<Segment> {
            val segments = mutableListOf<Segment>()
            var start = 0
            var quoted = false
            query.forEachIndexed { i, char ->
                if (char in if (quoted) CLOSING_QUOTES else OPENING_QUOTES) {
                    segments += Segment(query.substring(start, i), quoted, closed = quoted)
                    start = i + 1
                    quoted = !quoted
                }
            }
            segments += Segment(query.substring(start), quoted, closed = false)
            return segments
        }

        private val WHITESPACE = Regex("\\s+")
    }
}

/**
 * [query] as Crossway's ESV search reads it: it keeps words together only inside straight quotation
 * marks. Normalized, because `"God's"` also finds verses with only "God", and `"mercy-seat"` nothing,
 * while `"god s"` and `"mercy seat"` find exactly theirs (checked 2026-12-30).
 */
fun crosswayQuery(query: String): String {
    val terms = SearchQuery.parse(query).terms
    if (terms.none { it.parts.size > 1 }) return query
    return terms.joinToString(" ") { term ->
        if (term.parts.size > 1) "\"${term.parts.joinToString(" ")}\"" else term.parts.single()
    }
}
