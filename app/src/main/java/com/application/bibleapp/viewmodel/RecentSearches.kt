package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
        return (listOf(clean) + remove(list, clean)).take(max)
    }

    /** [list] without [query], whatever its case or spacing (#652). */
    fun remove(list: List<String>, query: String): List<String> = list.filterNot { key(it) == key(query) }

    /** What makes two searches the same one. */
    internal fun key(query: String): String = query.clean().lowercase()

    /** One search per line: [add] has already turned line breaks into spaces. */
    fun encode(list: List<String>): String = list.joinToString("\n")

    fun decode(stored: String?): List<String> =
        stored.orEmpty().split("\n").map { it.clean() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX)

    private fun String.clean(): String = trim().replace(WHITESPACE, " ")

    private val WHITESPACE = Regex("\\s+")
}

/**
 * Search's "Recent" list as the screen shows it, saved on every change. A search that brings the
 * crisis help card is never kept (#652): the next person to hold the phone would see it. [isCrisis]
 * is the phone's own check, [onCrisis] the server's, which comes after the search was added.
 */
class RecentSearchList(
    stored: List<String>,
    private val save: (List<String>) -> Unit,
    private val isCrisis: (String) -> Boolean
) {
    private val _searches = MutableStateFlow(stored)
    val searches: StateFlow<List<String>> = _searches.asStateFlow()

    /** Searches only the server recognized, so opening one's verse or running it again doesn't add
     *  it back. Never saved: that would keep the very words this leaves out. */
    private val serverCrises = mutableSetOf<String>()

    init {
        // The ones kept before #652.
        update(stored.filterNot(isCrisis))
    }

    fun add(query: String) {
        if (isCrisis(query) || RecentSearches.key(query) in serverCrises) return
        update(RecentSearches.add(_searches.value, query))
    }

    fun remove(query: String) = update(RecentSearches.remove(_searches.value, query))

    fun clear() = update(emptyList())

    /** The help card is showing for [query]. */
    fun onCrisis(query: String) {
        serverCrises += RecentSearches.key(query)
        remove(query)
    }

    private fun update(list: List<String>) {
        if (list == _searches.value) return
        _searches.value = list
        save(list)
    }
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
