package com.application.bibleapp.utils

import com.application.bibleapp.utils.TextUtils.isWrittenWithoutSpaces
import com.application.bibleapp.utils.TextUtils.normalizeForSearch

/**
 * Where [query]'s words are in [text], as character ranges of [text], for Exact words' result
 * cards to mark them (#440). Found the way word search finds them ([SearchQuery]): accents, case
 * and Chinese script ignored, and a word must start a word of the verse, which is then marked whole
 * ("love" marks "loved"). A phrase in quotation marks (#648), or "God's" (#644), is marked as one
 * piece. Scripts written without spaces mark just the match. Ranges are sorted and never overlap.
 */
fun searchMatchRanges(text: String, query: SearchQuery): List<IntRange> {
    if (query.terms.isEmpty() || text.isEmpty()) return emptyList()
    val tokens = wordTokens(text)
    if (tokens.isEmpty()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    for (term in query.terms) when {
        term.ignoresSpaces -> ranges += Token(tokens.flatMap { it.pieces }).rangesOf(term.needle)
        term.parts.size == 1 && term.parts.single().isWrittenWithoutSpaces() ->
            tokens.forEach { ranges += it.rangesOf(term.needle) }
        else -> for (first in 0..tokens.size - term.parts.size) {
            if (term.parts.indices.all { term.partMatches(it, tokens[first + it].normalized) }) {
                ranges += tokens[first].start until tokens[first + term.parts.lastIndex].end
            }
        }
    }
    return merge(ranges)
}

/** One code point of a word, and what it is once normalized for search (often itself, lowercased). */
private class Piece(val start: Int, val end: Int, val normalized: String)

private class Token(val pieces: List<Piece>) {
    val start get() = pieces.first().start
    val end get() = pieces.last().end
    val normalized = pieces.joinToString("") { it.normalized }

    /** Everywhere [part] is in it, starting at any character. */
    fun rangesOf(part: String): List<IntRange> = buildList {
        var from = normalized.indexOf(part)
        while (from >= 0) {
            originalRange(from, from + part.length)?.let { add(it) }
            from = normalized.indexOf(part, from + part.length)
        }
    }

    /** The original characters behind normalized characters [from] until [to]. */
    fun originalRange(from: Int, to: Int): IntRange? {
        var offset = 0
        var startChar = -1
        var endChar = -1
        for (piece in pieces) {
            val next = offset + piece.normalized.length
            if (startChar < 0 && next > from) startChar = piece.start
            if (next >= to && piece.normalized.isNotEmpty()) {
                endChar = piece.end
                break
            }
            offset = next
        }
        return if (startChar >= 0 && endChar > startChar) startChar until endChar else null
    }
}

/** [text]'s words, split where [normalizeForSearch] would put a space (punctuation, spaces). */
private fun wordTokens(text: String): List<Token> {
    val tokens = mutableListOf<Token>()
    var current = mutableListOf<Piece>()
    var i = 0
    while (i < text.length) {
        val codePoint = text.codePointAt(i)
        val next = i + Character.charCount(codePoint)
        val raw = text.substring(i, next)
        val normalized = raw.normalizeForSearch()
        // An accent on its own (text already split into letter + mark) normalizes to nothing and
        // belongs to the letter before it; anything else that normalizes to nothing ends a word.
        val isMark = Character.getType(codePoint).toByte() == Character.NON_SPACING_MARK
        when {
            normalized.isNotEmpty() -> current += Piece(i, next, normalized)
            isMark && current.isNotEmpty() -> current[current.lastIndex] = current.last().let { Piece(it.start, next, it.normalized) }
            else -> if (current.isNotEmpty()) {
                tokens += Token(current)
                current = mutableListOf()
            }
        }
        i = next
    }
    if (current.isNotEmpty()) tokens += Token(current)
    return tokens
}

private fun merge(ranges: List<IntRange>): List<IntRange> {
    val sorted = ranges.sortedBy { it.first }
    val merged = mutableListOf<IntRange>()
    for (range in sorted) {
        val last = merged.lastOrNull()
        if (last != null && range.first <= last.last + 1) {
            merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
        } else {
            merged += range
        }
    }
    return merged
}
