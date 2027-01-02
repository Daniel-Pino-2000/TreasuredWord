package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.data.remote.YouVersionSearchPage
import com.application.bibleapp.utils.MissingPassage
import com.application.bibleapp.utils.SearchQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * What one word search found so far (#382). [verses] are all its results so far, in order.
 * [loadMore] finds the next ones (null when there are none); [moreFailed] says the last try
 * couldn't, so the screen offers Retry, which calls [loadMore] again. [savedChaptersOnly] is a
 * licensed version searched without YouVersion (offline, or too many requests): only the chapters
 * already on the phone (#378). [closeMatchesFor] is the query as typed when YouVersion searched a
 * corrected spelling instead. [truncated] is a list that stopped at its limit with more verses to
 * find, so its size isn't how many the version has (#596). [phraseVerses] are the ones with the
 * search's words together, when several were typed without quotation marks (#648), see [markPhrases].
 * [inBibleOrder] is there when more results come in Bible order (the ESV's), not best first.
 * [missingPassage] is why a reference found nothing, when the version doesn't have it (#649).
 * [mayMissSome] is a finished search that can still have missed a few, so its count is a minimum (#703).
 * [wholeWordsOnly] is a search that finds longer words only in the saved chapters, which the screen says (#707).
 */
data class WordSearchPage(
    val verses: List<VerseUI>,
    val loadMore: (suspend () -> WordSearchPage)? = null,
    val moreFailed: Boolean = false,
    val savedChaptersOnly: Boolean = false,
    val closeMatchesFor: String? = null,
    val truncated: Boolean = false,
    val phraseVerses: Set<VerseRef> = emptySet(),
    val inBibleOrder: BibleOrder? = null,
    val missingPassage: MissingPassage? = null,
    val mayMissSome: Boolean = false,
    val wholeWordsOnly: Boolean = false
)

/**
 * How far a search that goes through the Bible in order has got (#645): every result as far as
 * [upTo] is there, and none after it. [total] is how many there are in the whole version, when that's
 * known; [fits] when all of them will be listed.
 */
data class BibleOrder(val upTo: VerseRef, val total: Int? = null, val fits: Boolean = false)

/**
 * This search with its [WordSearchPage.phraseVerses], now and after every load, for all kinds of
 * version alike (#648). Close matches are for other words, so they have none.
 */
fun WordSearchPage.markPhrases(query: String): WordSearchPage {
    val phrase = SearchQuery.parse(query).asPhrase ?: return this
    return markPhrases(phrase)
}

private fun WordSearchPage.markPhrases(phrase: SearchQuery): WordSearchPage {
    if (closeMatchesFor != null) return this
    val found = verses.filter { phrase.matches(it.text) }.mapNotNull { it.ref }.toSet()
    return copy(
        phraseVerses = found,
        // Off the main thread, where the Search screen asks for more: it reads every verse found.
        loadMore = loadMore?.let { next -> suspend { withContext(Dispatchers.Default) { next().markPhrases(phrase) } } }
    )
}

/** Where a result is; null for a verse without a place. */
val VerseUI.ref: VerseRef?
    get() {
        return VerseRef(bookId ?: return null, chapter ?: return null, verse ?: return null)
    }

/**
 * Word search in a licensed version (#382). These are never downloaded whole (#366), so the phone
 * only has the chapters already read; YouVersion's verse search covers the whole version, but
 * answers with references alone. Each result's text comes from its chapter: from the phone when
 * it's saved, else fetched and saved the way the reader does it ([loadChapter]), so the next search
 * or read of it costs nothing.
 *
 * Results are resolved [BATCH_SIZE] at a time, so the first ones show at once; the Search screen
 * then asks for batch after batch until all are found (#636). YouVersion's limit is per app key and
 * unpublished, so requests are kept low: references come 99 a page, a batch's missing chapters are
 * fetched at most [PARALLEL_CHAPTERS] at once, a search never looks at more than [MAX_RESULTS]
 * references (six pages and, if no chapter were saved, about 500 chapters), and the first 429 stops it until Retry.
 *
 * YouVersion ranks the verses that have the words first, then verses that only relate to them
 * ("Melquisedec": its ten verses, then the rest of Hebrews 7). Only the first kind is kept, matched
 * as the phone's own search matches; a batch with none of them ends the list. YouVersion ignores
 * quotation marks and apostrophes, so a phrase (#648) or "God's" (#644) is picked out of the verses
 * with those words apart, and only a batch without even those ends its list. A corrected spelling
 * can't be matched that way, so its results are all kept, up to [MAX_RESULTS].
 *
 * YouVersion puts verses with a longer word ("wickedness" for "wicked") among the related ones, so
 * most come after its list has ended, though the phone's rule counts them in every version (#95).
 * The saved chapters are searched for them once it ends ([addSavedMatches], #659): it costs no
 * request, and a search never finds fewer verses online than the same one offline. Those in chapters
 * never saved stay missing, so unless every chapter is saved ([isFullySaved]) the count is only a
 * minimum (#703). The rest isn't fetched for an exact one: that's up to 1,189 requests.
 *
 * Offline, or when YouVersion can't answer (HTTP 429 and the rest), it searches the saved
 * chapters instead ([searchSaved]) and says so (#378).
 */
class LicensedWordSearch(
    private val searchPage: suspend (query: String, pageToken: String?) -> YouVersionSearchPage,
    private val loadChapter: suspend (bookId: Int, chapter: Int) -> ChapterLoad,
    private val searchSaved: suspend (query: String) -> List<VerseUI>,
    private val isFullySaved: suspend () -> Boolean,
    private val isOnline: () -> Boolean
) {
    suspend fun search(query: String): WordSearchPage {
        if (!isOnline()) return savedChapters(query)
        val first = try {
            searchPage(query, null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return savedChapters(query) // YouVersionBibleSource logs a 429
        }
        val page = Run(query, first).next()
        // Not even the first verse's chapter could be fetched: the saved chapters are better than nothing.
        return if (page.verses.isEmpty() && page.moreFailed) savedChapters(query) else page
    }

    private suspend fun savedChapters(query: String): WordSearchPage {
        val verses = searchSaved(query)
        // A list as long as the limit may have been cut there: it must not count as all of them (#659).
        return WordSearchPage(verses, savedChaptersOnly = true, truncated = verses.size >= MAX_RESULTS)
    }

    /** One search's paging state: the references still to resolve, YouVersion's next page, what's shown. */
    private inner class Run(private val query: String, first: YouVersionSearchPage) {
        private val words = SearchQuery.parse(query)
        private val closeMatchesFor = first.searchInsteadFor
        private val queue = ArrayDeque<VerseRef>()
        private val queued = mutableSetOf<VerseRef>() // the screen keys rows by reference: never twice
        private var pageToken = first.nextPageToken
        private val shown = mutableListOf<VerseUI>()
        private val chapters = mutableMapOf<Pair<Int, Int>, List<VerseUI>>()
        private var looked = 0
        private var ended = false
        private var full = false
        private var savedLeft = false // more saved matches than the list has room for
        private var mayMissSome = false // longer words in chapters that aren't saved (#703)

        init {
            enqueue(first.refs)
        }

        private fun enqueue(refs: List<VerseRef>) = refs.forEach { if (queued.add(it)) queue.addLast(it) }

        suspend fun next(): WordSearchPage {
            try {
                while (queue.size < BATCH_SIZE && pageToken != null) {
                    val page = searchPage(query, pageToken)
                    pageToken = page.nextPageToken
                    enqueue(page.refs)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return page(failed = true)
            }

            val batch = queue.take(BATCH_SIZE)
            val failed = loadChapters(batch)
            var resolved = 0
            var related = true // nothing in this batch has the words, together or not
            for (ref in batch) {
                val verses = chapters[ref.bookId to ref.chapter] ?: break // its chapter couldn't load: retry from here
                resolved++
                val verse = verses.firstOrNull { it.verse == ref.verse } ?: continue
                if (closeMatchesFor == null && !words.matches(verse.text)) {
                    if (words.matchesWordsApart(verse.text)) related = false
                    continue
                }
                shown += verse.copy(richContent = null)
                related = false
            }
            repeat(resolved) { queue.removeFirst() }
            looked += resolved
            if (resolved > 0 && related && closeMatchesFor == null) ended = true // only related verses from here on
            if (looked >= MAX_RESULTS && !ended) {
                ended = true
                full = true
            }
            if (ended || (queue.isEmpty() && pageToken == null)) addSavedMatches()
            return page(failed = failed && resolved < batch.size)
        }

        /** Lists the saved chapters' matches YouVersion's list didn't have, below it (#659). */
        private suspend fun addSavedMatches() {
            if (closeMatchesFor != null) return // its verses are for another spelling
            mayMissSome = !isFullySaved()
            val listed = shown.mapNotNullTo(mutableSetOf()) { it.ref }
            val matches = searchSaved(query)
            val missing = matches.filter { it.ref !in listed }
            val room = (MAX_RESULTS - shown.size).coerceAtLeast(0)
            shown += missing.take(room)
            // searchSaved stops at the limit too, so a full list may not be all of them.
            if (missing.size > room || matches.size >= MAX_RESULTS) savedLeft = true
        }

        /** Loads the batch's chapters not loaded yet; true if one couldn't be (offline, too many requests). */
        private suspend fun loadChapters(batch: List<VerseRef>): Boolean {
            val missing = batch.map { it.bookId to it.chapter }.distinct().filter { it !in chapters }
            val permits = Semaphore(PARALLEL_CHAPTERS)
            var stop = false // a 429 or offline: don't send the rest of the batch after it (#636)
            val loads = coroutineScope {
                missing.map { key ->
                    async {
                        permits.withPermit {
                            if (stop) return@withPermit null
                            val load = loadChapter(key.first, key.second)
                            if (load.verses.isEmpty() && load.problem.isWorthRetrying) stop = true
                            key to load
                        }
                    }
                }.awaitAll()
            }.filterNotNull()
            var failed = false
            loads.forEach { (key, load) ->
                when {
                    load.verses.isNotEmpty() -> chapters[key] = load.verses
                    // Offline or busy: worth trying again. Anything else won't change, so its verses are skipped.
                    load.problem.isWorthRetrying -> failed = true
                    else -> chapters[key] = emptyList()
                }
            }
            return failed
        }

        private val ChapterProblem?.isWorthRetrying: Boolean
            get() = this == ChapterProblem.OFFLINE || this == ChapterProblem.BUSY

        private fun page(failed: Boolean): WordSearchPage {
            val left = queue.isNotEmpty() || pageToken != null
            val more = !ended && left
            return WordSearchPage(
                verses = shown.toList(),
                loadMore = if (more) ::next else null,
                moreFailed = failed && more,
                closeMatchesFor = closeMatchesFor,
                truncated = (full && left) || savedLeft,
                mayMissSome = mayMissSome
            )
        }
    }

    companion object {
        /** About a screen of results, so the first ones show without waiting for the rest. */
        const val BATCH_SIZE = 8
        const val PARALLEL_CHAPTERS = 3
        /** The most references a licensed version's search looks at, and the most its saved chapters' lists. */
        const val MAX_RESULTS = 500

        /**
         * Whether every chapter of a version ([structure]: book to its chapters) is among the [saved]
         * ones (book, chapter). A version whose structure isn't known never counts as fully saved.
         */
        fun isFullySaved(structure: Map<Int, Map<Int, Int>>, saved: Set<Pair<Int, Int>>): Boolean =
            structure.isNotEmpty() && structure.all { (book, chapters) -> chapters.keys.all { (book to it) in saved } }
    }
}
