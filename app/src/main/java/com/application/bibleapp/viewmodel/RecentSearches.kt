package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI

/**
 * The Search screen's "Recent" list (#440): the last [MAX] distinct searches, newest first, one
 * list for both modes. Kept on the phone only, in a preferences file of its own that Android
 * backup leaves out: searches can be very personal ("I feel anxious"), so they never go to a
 * server or into the Google account's backup.
 */
object RecentSearches {
    const val MAX = 8

    /** [list] with [query] added at the top. The same words in another case or spacing count as
     *  one search, kept as last typed. Blank queries change nothing. */
    fun add(list: List<String>, query: String, max: Int = MAX): List<String> {
        val clean = query.clean()
        if (clean.isEmpty()) return list
        val key = clean.lowercase()
        return (listOf(clean) + list.filterNot { it.clean().lowercase() == key }).take(max)
    }

    /** One search per line: [add] has already turned line breaks into spaces. */
    fun encode(list: List<String>): String = list.joinToString("\n")

    fun decode(stored: String?): List<String> =
        stored.orEmpty().split("\n").map { it.clean() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX)

    private fun String.clean(): String = trim().replace(WHITESPACE, " ")

    private val WHITESPACE = Regex("\\s+")
}

/** Where to look in Exact words' results (#440): the whole Bible, or one testament. */
enum class TestamentFilter {
    WHOLE_BIBLE, OLD_TESTAMENT, NEW_TESTAMENT;

    /** Books 1–39 are the Old Testament, 40–66 the New (BibleBooks). */
    fun includes(bookId: Int?): Boolean = when (this) {
        WHOLE_BIBLE -> true
        OLD_TESTAMENT -> bookId != null && bookId in 1..LAST_OLD_TESTAMENT_BOOK
        NEW_TESTAMENT -> bookId != null && bookId > LAST_OLD_TESTAMENT_BOOK
    }

    fun apply(verses: List<VerseUI>): List<VerseUI> =
        if (this == WHOLE_BIBLE) verses else verses.filter { includes(it.bookId) }

    private companion object {
        const val LAST_OLD_TESTAMENT_BOOK = 39
    }
}
