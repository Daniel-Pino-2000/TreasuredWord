package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.EsvSearchPage
import com.application.bibleapp.utils.SearchQuery
import com.application.bibleapp.utils.crosswayQuery
import kotlinx.coroutines.CancellationException

/**
 * Word search in the ESV (#377). The phone may keep only 500 ESV verses, so searching them finds
 * little; Crossway's search covers the whole ESV and sends each verse's text with it. That text is
 * shown, never saved, so it costs nothing against the 500-verse limit. Every page is one of the
 * key's 5,000 queries a day, so the server asks for Crossway's longest, 100 verses (#636): one
 * query is a whole search, as no more than [MAX_RESULTS] are listed, well under the 500 verses
 * Crossway lets one screen show. How long a page is stays the server's business: shorter ones are
 * asked for one after another.
 *
 * Crossway keeps a phrase together itself when asked its way ([crosswayQuery], #644, #648); what it
 * sends is still held to the phone's own rule, so every version finds the same kind of verse.
 *
 * Offline, or when Crossway can't answer (throttled and the rest), it searches the saved chapters
 * instead and says so, as a YouVersion version's search does (#378).
 */
class EsvWordSearch(
    private val searchPage: suspend (query: String, page: Int) -> EsvSearchPage,
    private val searchSaved: suspend (query: String) -> List<VerseUI>,
    private val isOnline: () -> Boolean
) {
    suspend fun search(query: String): WordSearchPage {
        if (!isOnline()) return savedChapters(query)
        val first = try {
            searchPage(crosswayQuery(query), 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return savedChapters(query) // EsvBibleSource logs a 429
        }
        return Run(query).add(first, number = 1)
    }

    private suspend fun savedChapters(query: String) = WordSearchPage(searchSaved(query), savedChaptersOnly = true)

    private inner class Run(private val query: String) {
        private val words = SearchQuery.parse(query)
        private val shown = mutableListOf<VerseUI>()
        private val seen = mutableSetOf<Triple<Int, Int, Int>>() // the screen keys rows by reference: never twice
        private var lastPage = 0

        fun add(found: EsvSearchPage, number: Int): WordSearchPage {
            lastPage = number
            found.results.forEach { result ->
                if (shown.size < MAX_RESULTS && words.matches(result.text) && seen.add(Triple(result.ref.bookId, result.ref.chapter, result.ref.verse))) {
                    shown += VerseUI(id = null, text = result.text, bookId = result.ref.bookId, chapter = result.ref.chapter, verse = result.ref.verse)
                }
            }
            val full = shown.size >= MAX_RESULTS
            return page(more = found.hasMore && !full, failed = false, truncated = found.hasMore && full)
        }

        private suspend fun next(): WordSearchPage = try {
            add(searchPage(crosswayQuery(query), lastPage + 1), lastPage + 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            page(more = true, failed = true)
        }

        private fun page(more: Boolean, failed: Boolean, truncated: Boolean = false) = WordSearchPage(
            verses = shown.toList(),
            loadMore = if (more) ::next else null,
            moreFailed = failed,
            truncated = truncated
        )
    }

    companion object {
        /** One of Crossway's pages; its terms let a screen show up to 500 verses. */
        const val MAX_RESULTS = 100
    }
}
