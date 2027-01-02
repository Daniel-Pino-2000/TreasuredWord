package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.EsvSearchPage
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.utils.SearchQuery
import com.application.bibleapp.utils.crosswayQuery
import kotlinx.coroutines.CancellationException

/**
 * Word search in the ESV (#377). The phone may keep only 500 ESV verses, so searching them finds
 * little; Crossway's search covers the whole ESV and sends each verse's text with it. That text is
 * shown, never saved, so it costs nothing against the 500-verse limit. Every page is one of the
 * key's 5,000 queries a day, so the server asks for Crossway's longest, 100 verses (#636). The
 * Search screen asks for page after page until all are found, up to the [MAX_RESULTS] Crossway lets
 * one screen show (#645): one query for most words, five at most for the commonest.
 *
 * Crossway lists them in Bible order, so a list that stops early lacks the end of the Bible, not
 * the least fitting verses: [WordSearchPage.inBibleOrder] says how far it got.
 *
 * Crossway keeps a phrase together itself when asked its way ([crosswayQuery], #644, #648); what it
 * sends is still held to the phone's own rule, so every version finds the same kind of verse.
 *
 * Crossway finds whole words only ("wicked" but not "wickedness", and "wicked*" changes nothing),
 * though the phone's rule counts longer ones in every version (#95). Those in the saved chapters are
 * put in their place among its verses, for no query (#707). The rest stay missing: asking for each
 * longer form would cost more of the shared 5,000. So the screen says it ([WordSearchPage.wholeWordsOnly]),
 * and a count of what's listed, Crossway's own total too, is always a minimum (#703).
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
        return Run(query, searchSaved(query)).add(first, number = 1)
    }

    private suspend fun savedChapters(query: String) = WordSearchPage(searchSaved(query), savedChaptersOnly = true)

    /** One search's paging state. [saved]: the saved chapters' matches, not all of them sent by Crossway. */
    private inner class Run(private val query: String, private val saved: List<VerseUI>) {
        private val words = SearchQuery.parse(query)
        private val shown = mutableListOf<VerseUI>()
        private val seen = mutableSetOf<VerseRef>() // the screen keys rows by reference: never twice
        private var lastPage = 0
        private var looked = 0
        private var matched = 0 // of those Crossway sent
        private var added = 0 // from the saved chapters only
        private var upTo: VerseRef? = null
        private var total: Int? = null

        fun add(found: EsvSearchPage, number: Int): WordSearchPage {
            lastPage = number
            looked += found.received
            found.results.lastOrNull()?.let { upTo = it.ref }
            val sent = found.results.filter { words.matches(it.text) && seen.add(it.ref) }.map { result ->
                VerseUI(id = null, text = result.text, bookId = result.ref.bookId, chapter = result.ref.chapter, verse = result.ref.verse)
            }
            matched += sent.size
            // Only as far as Crossway's verses have got, so the list stays in Bible order and only grows at its end.
            val longer = saved.filter { verse ->
                val ref = verse.ref
                ref != null && (!found.hasMore || upTo?.let { BIBLE_ORDER.compare(ref, it) <= 0 } == true) && seen.add(ref)
            }
            added += longer.size
            shown += (sent + longer).sortedWith(compareBy(BIBLE_ORDER) { requireNotNull(it.ref) })
            total = found.total
            val cut = shown.size > MAX_RESULTS
            if (cut) {
                shown.subList(MAX_RESULTS, shown.size).clear()
                upTo = shown.last().ref
            }
            // Counts what Crossway sent too, not only what's shown, so a search never costs more than its five queries.
            val full = looked >= MAX_RESULTS || shown.size >= MAX_RESULTS
            return page(more = found.hasMore && !full, failed = false, truncated = cut || (found.hasMore && full))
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
            truncated = truncated,
            mayMissSome = true,
            wholeWordsOnly = words.findsLongerWords,
            inBibleOrder = upTo?.let { upTo ->
                BibleOrder(
                    upTo = upTo,
                    // Crossway's count is only the screen's while every verse it sent has the words.
                    total = total?.takeIf { matched == looked }?.plus(added),
                    // With room for the saved matches still to come, though Crossway may send some of them itself.
                    fits = total?.let { it + added + saved.count { verse -> verse.ref !in seen } <= MAX_RESULTS } == true
                )
            }
        )
    }

    companion object {
        /** The most Crossway's terms let one screen show (docs/bible-licensing.md): five of its pages. */
        const val MAX_RESULTS = 500

        private val BIBLE_ORDER = compareBy<VerseRef>({ it.bookId }, { it.chapter }, { it.verse })
    }
}
