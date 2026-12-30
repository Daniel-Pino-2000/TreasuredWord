package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.BookGroup
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.data.repository.ref

/** One book's results in Exact words (#596), under one header. [key] is unique in the list. */
data class BookResults(val bookId: Int, val verses: List<VerseUI>, val key: String)

/**
 * [verses] by book, in Bible order. Inside a book they keep the order search gave them, so verses
 * with the whole word still come before those with a word that only starts like it (#95).
 *
 * [paged] results (a licensed version, #382) keep arriving below the first, best first rather than
 * book by book. Sorting those would slip new ones in above the reader, unseen, so they stay as
 * they came, with a header wherever the book changes.
 */
fun groupByBook(verses: List<VerseUI>, paged: Boolean): List<BookResults> {
    val known = verses.filter { it.bookId != null }
    if (!paged) return known.groupBy { it.bookId!! }.toSortedMap().map { (id, found) -> BookResults(id, found, "book_$id") }
    val runs = mutableListOf<MutableList<VerseUI>>()
    for (verse in known) {
        if (runs.lastOrNull()?.last()?.bookId == verse.bookId) runs.last() += verse else runs += mutableListOf(verse)
    }
    val seen = mutableMapOf<Int, Int>()
    return runs.map { run ->
        val id = run.first().bookId!!
        val nth = seen.merge(id, 1, Int::plus)
        BookResults(id, run, "book_${id}_$nth")
    }
}

/**
 * Some of a search's results: the ones [withPhrase], the others with just its words, or (null) all of
 * them, with no heading. [marksPhrase] when all of its verses have the phrase, so it's what to mark.
 */
data class ResultGroup(val withPhrase: Boolean?, val verses: List<VerseUI>, val books: List<BookResults>, val marksPhrase: Boolean)

/**
 * [verses] by book, the ones in [phraseVerses] first under their own heading (#648): "in the
 * beginning" has 17 verses with the phrase and 25 more with its words apart. One group without
 * headings when there's only one kind.
 *
 * A [paged] search can find another verse with the phrase after some without it. It still goes with
 * its kind, at the end of the first group: the list holds on to the row at its top, so what's being
 * read stays where it is.
 */
fun groupByPhrase(verses: List<VerseUI>, phraseVerses: Set<VerseRef>, paged: Boolean): List<ResultGroup> {
    val (phrase, apart) = if (phraseVerses.isEmpty()) emptyList<VerseUI>() to verses else verses.partition { it.ref in phraseVerses }
    if (phrase.isEmpty() || apart.isEmpty()) {
        return listOf(ResultGroup(null, verses, groupByBook(verses, paged), marksPhrase = phrase.isNotEmpty()))
    }
    return listOf(
        ResultGroup(true, phrase, groupByBook(phrase, paged).map { it.copy(key = "phrase_${it.key}") }, marksPhrase = true),
        ResultGroup(false, apart, groupByBook(apart, paged), marksPhrase = false)
    )
}

/**
 * The parts of the Bible in Exact words' bar (#596): the book picker's groups, with the two kinds
 * of prophets, and of letters, together. As there, Acts is history and Revelation prophecy.
 */
enum class BiblePart(val groups: Set<BookGroup>) {
    LAW(setOf(BookGroup.LAW)),
    HISTORY(setOf(BookGroup.OLD_HISTORY, BookGroup.NEW_HISTORY)),
    POETRY(setOf(BookGroup.WISDOM)),
    PROPHETS(setOf(BookGroup.MAJOR_PROPHETS, BookGroup.MINOR_PROPHETS, BookGroup.PROPHECY)),
    GOSPELS(setOf(BookGroup.GOSPELS)),
    LETTERS(setOf(BookGroup.PAUL, BookGroup.GENERAL_LETTERS));

    companion object {
        /** How many of [verses] fall in each part, in order, without the parts that have none. */
        fun counts(verses: List<VerseUI>): List<Pair<BiblePart, Int>> {
            val byGroup = verses.groupingBy { verse -> verse.bookId?.let { BookGroup.of(it) } }.eachCount()
            return entries.map { part -> part to part.groups.sumOf { byGroup[it] ?: 0 } }.filter { it.second > 0 }
        }
    }
}
