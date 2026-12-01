package com.application.bibleapp.data.model

import androidx.annotation.StringRes
import com.application.bibleapp.R

/** A kind of book, as the book picker groups them under small headings (#440). Hebrews counts
 *  with the general letters, as most Bibles' tables of contents put it. */
enum class BookGroup(@StringRes val labelRes: Int, val books: IntRange) {
    LAW(R.string.book_group_law, 1..5),
    OLD_HISTORY(R.string.book_group_history, 6..17),
    WISDOM(R.string.book_group_wisdom, 18..22),
    MAJOR_PROPHETS(R.string.book_group_major_prophets, 23..27),
    MINOR_PROPHETS(R.string.book_group_minor_prophets, 28..39),
    GOSPELS(R.string.book_group_gospels, 40..43),
    NEW_HISTORY(R.string.book_group_history, 44..44),
    PAUL(R.string.book_group_letters_paul, 45..57),
    GENERAL_LETTERS(R.string.book_group_letters_general, 58..65),
    PROPHECY(R.string.book_group_prophecy, 66..66);

    companion object {
        fun of(bookId: Int): BookGroup? = entries.firstOrNull { bookId in it.books }
    }
}

/** A book and chapter read recently, for the book picker's Recent row (#440). */
data class RecentPlace(val bookId: Int, val chapter: Int)

/** The book picker's Recent places, one per book, newest first, saved as "43:3,19:23". */
object RecentPlaces {
    const val MAX = 6

    /** [list] with [place] moved to the front; it replaces any older chapter of the same book,
     *  so reading through John leaves one "John 5", not five John chips. */
    fun add(list: List<RecentPlace>, place: RecentPlace): List<RecentPlace> =
        (listOf(place) + list.filter { it.bookId != place.bookId }).take(MAX)

    fun encode(list: List<RecentPlace>): String = list.joinToString(",") { "${it.bookId}:${it.chapter}" }

    /** Anything unreadable is skipped rather than failing, so a bad value only costs the row. */
    fun decode(stored: String?): List<RecentPlace> =
        stored.orEmpty().split(',').mapNotNull { part ->
            val (book, chapter) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            val bookId = book.toIntOrNull()?.takeIf { it in 1..66 } ?: return@mapNotNull null
            val chapterNumber = chapter.toIntOrNull()?.takeIf { it >= 1 } ?: return@mapNotNull null
            RecentPlace(bookId, chapterNumber)
        }.distinctBy { it.bookId }.take(MAX)
}
