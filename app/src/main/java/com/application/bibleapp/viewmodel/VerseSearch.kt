package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.DEFAULT_VERSION
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.data.repository.BibleOrder
import com.application.bibleapp.data.repository.WordSearchPage
import com.application.bibleapp.utils.MissingPassage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the Search screen shows. [query] is the query [results] belong to, not the live text
 * field, so typing never makes the screen claim "no results" for a search that hasn't run yet.
 * While [isSearching], the previous [results] stay on screen under a progress bar, unless the Bible
 * version changed: then there are none until the new version's arrive (#646).
 */
data class SearchUiState(
    val query: String = "",
    /**
     * The version [results] come from; null before any search. Their name, tag and notice go by this,
     * never by the selected version, which can already be another one (#646).
     */
    val versionId: String? = null,
    val results: List<VerseUI> = emptyList(),
    val isSearching: Boolean = false,
    val hasError: Boolean = false,
    /** More results can be found (a licensed version, #382): the screen keeps asking, see [VerseSearch.loadAll]. */
    val canLoadMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** How many times more results were loaded. */
    val loadsDone: Int = 0,
    /** The last try for more results failed (offline, too many requests): the list offers Retry. */
    val moreFailed: Boolean = false,
    /** A licensed version searched only its saved chapters (#378); see [WordSearchPage]. */
    val savedChaptersOnly: Boolean = false,
    /** YouVersion searched a corrected spelling of this query (#382). */
    val closeMatchesFor: String? = null,
    /** The list stopped at its limit with more to find; see [WordSearchPage]. */
    val truncated: Boolean = false,
    /** Which [results] have the words together, as a phrase typed without quotation marks (#648). */
    val phraseVerses: Set<VerseRef> = emptySet(),
    /** How far results that come in Bible order (the ESV's) have got (#645); null for all others. */
    val inBibleOrder: BibleOrder? = null,
    /** Why the reference searched for isn't in the version (#649); null for anything else. */
    val missingPassage: MissingPassage? = null,
    /** A licensed version's finished search may have missed a few (#703); see [WordSearchPage]. */
    val mayMissSome: Boolean = false,
    /** Longer words ("wickedness" for "wicked") were only looked for in the saved chapters (#707). */
    val wholeWordsOnly: Boolean = false
) {
    /** The search ended by itself: [results] are all it can find, so they can be counted, per book too (#596). */
    val isFinished: Boolean get() = !canLoadMore && !truncated

    /** [results] are every verse there is, so their number is the version's. Otherwise it's a minimum: "134+" (#703). */
    val isComplete: Boolean get() = isFinished && !mayMissSome

    /** More results are on their way without anyone asking (#636): not after a failure, which waits for Retry. */
    val isFindingMore: Boolean get() = canLoadMore && !moreFailed

    /**
     * [results] has every verse there is in [testament], though maybe not in the rest of the Bible: a
     * search in Bible order that's past Malachi has the whole Old Testament. Only then can the screen
     * say the testament has none (#645). One that [mayMissSome] counts too, as it does for "No results".
     */
    fun isCompleteFor(testament: TestamentFilter): Boolean =
        isFinished || (testament == TestamentFilter.OLD_TESTAMENT && inBibleOrder != null && !testament.includes(inBibleOrder.upTo.bookId))

    /**
     * Whether the bar of where [testament]'s results fall tells the truth (#596, #645). Best-first
     * results fill it in as they arrive (#636). Those in Bible order would say it's all in the first
     * books, so their bar is only there when it's sure to fill up: not for a list that will stop
     * at its limit, nor after a failure.
     */
    fun canShowSpread(testament: TestamentFilter): Boolean = when {
        isCompleteFor(testament) -> true
        !isPaged -> false
        else -> inBibleOrder == null || (inBibleOrder.fits && isFindingMore)
    }

    /** [results] came in more than one load, so each load must stay below the one before it. */
    val isPaged: Boolean get() = canLoadMore || loadsDone > 0
}

/**
 * A handful of common topics to search for before the user has typed anything themselves, keyed
 * by the catalog's ISO 639-3 language code. They're matched against the Bible's own text, so they
 * follow the version's language, not the app's (#88). Search matches the start of words (#95),
 * so very short words that start many others ("fe" in "feito", "foi" in "fois") are left out.
 * Not every word finds something in every translation: [SearchSuggestionFilter] hides those.
 * Chinese lists both Simplified and Traditional forms where they differ ("爱"/"愛"); each Bible
 * shows only the ones written its way. Korean and Chinese words were checked against kor_old and
 * all five cmn translations on bible.helloao.org on 2026-10-25 (#90).
 */
private val SEARCH_SUGGESTIONS: Map<String, List<String>> = mapOf(
    "eng" to listOf("love", "faith", "hope", "grace", "peace", "joy", "forgiveness"),
    "spa" to listOf("amor", "esperanza", "gracia", "paz", "gozo", "perdón"),
    "por" to listOf("amor", "esperança", "graça", "paz", "alegria", "perdão"),
    "fra" to listOf("amour", "espérance", "grâce", "paix", "joie", "pardon"),
    "deu" to listOf("Liebe", "Glaube", "Hoffnung", "Gnade", "Friede", "Freude", "Vergebung"),
    "ind" to listOf("kasih", "iman", "pengharapan", "kasih karunia", "damai", "sukacita", "pengampunan"),
    "tgl" to listOf("pag-ibig", "pananampalataya", "biyaya", "kapayapaan", "kagalakan", "kapatawaran"),
    "swh" to listOf("upendo", "imani", "tumaini", "neema", "amani", "furaha", "msamaha"),
    "kor" to listOf("사랑", "믿음", "소망", "은혜", "평안", "기쁨", "용서"),
    "cmn" to listOf("爱", "愛", "信心", "盼望", "恩典", "平安", "喜乐", "喜樂", "赦免")
)

/**
 * The empty Search screen's candidate suggestions for [versionId], in its language. None while
 * [catalog] hasn't loaded, since the language is unknown then, except for the bundled KJV.
 */
fun searchSuggestionsFor(versionId: String, catalog: List<BibleTranslation>): List<String> =
    SEARCH_SUGGESTIONS[languageCodeFor(versionId, catalog)].orEmpty()

/** The words for "grace" in [SEARCH_SUGGESTIONS], for the empty screen's "A word" example (#596). */
private val EXAMPLE_WORDS = setOf("grace", "gracia", "graça", "grâce", "Gnade", "kasih karunia", "biyaya", "neema", "은혜", "恩典")

/**
 * The empty screen's "A phrase" example (#596), in the version's language like the words above.
 * "Love one another" only where every translation words it alike; elsewhere "the love of God",
 * which a licensed Bible, searched online and so never checked first, is sure to have too.
 */
private val EXAMPLE_PHRASES: Map<String, List<String>> = mapOf(
    "eng" to listOf("love one another"),
    "spa" to listOf("amor de Dios"),
    "por" to listOf("amor de Deus"),
    "fra" to listOf("amour de Dieu"),
    "deu" to listOf("Liebe Gottes"),
    "ind" to listOf("kasih Allah"),
    "tgl" to listOf("pag-ibig ng Diyos", "pag-ibig ng Dios"),
    "swh" to listOf("upendo wa Mungu"),
    "kor" to listOf("서로 사랑"),
    "cmn" to listOf("彼此相爱", "彼此相愛")
)

/** What Exact words offers before a search: an example [word] and [phrase] (null when the version
 *  has none), and [more] words to try. [checking] while it's being found out whether they're in the
 *  version, so the screen can keep their places. */
data class SearchExamples(
    val word: String? = null,
    val phrase: String? = null,
    val more: List<String> = emptyList(),
    val checking: Boolean = false
)

/** Candidate phrases for [versionId], like [searchSuggestionsFor]. */
fun searchPhrasesFor(versionId: String, catalog: List<BibleTranslation>): List<String> =
    EXAMPLE_PHRASES[languageCodeFor(versionId, catalog)].orEmpty()

/** Sorts the words and phrases that find something into the empty screen's places. */
fun searchExamples(found: List<String>, phrases: List<String>): SearchExamples {
    val words = found.filterNot { it in phrases }
    val word = words.firstOrNull { it in EXAMPLE_WORDS } ?: words.firstOrNull()
    return SearchExamples(word = word, phrase = found.firstOrNull { it in phrases }, more = words - setOfNotNull(word))
}

private fun languageCodeFor(versionId: String, catalog: List<BibleTranslation>): String? =
    if (versionId == DEFAULT_VERSION.id) ENGLISH_LANGUAGE_CODE
    else catalog.firstOrNull { it.id == versionId }?.languageCode

/** The catalog's ISO 639-3 code for English. */
private const val ENGLISH_LANGUAGE_CODE = "eng"

/**
 * Keeps only the suggestions that find something in the version, so no chip ever leads to
 * "No results" (#60, #88): translations word things differently ("gozo" or "alegría", "爱" or
 * "愛"). Answers are remembered per version and word, since a version's text doesn't change
 * while it's installed. A failed check isn't remembered.
 */
class SearchSuggestionFilter(
    private val hasMatch: suspend (word: String, versionId: String) -> Boolean
) {
    private val known = mutableMapOf<Pair<String, String>, Boolean>()

    /** [candidates] filtered without touching the database, or null if one hasn't been checked. */
    @Synchronized
    fun cached(versionId: String, candidates: List<String>): List<String>? {
        val answers = candidates.map { known[versionId to it] ?: return null }
        return candidates.filterIndexed { i, _ -> answers[i] }
    }

    suspend fun matching(versionId: String, candidates: List<String>): List<String> =
        candidates.filter { word ->
            synchronized(this) { known[versionId to word] } ?: try {
                hasMatch(word, versionId).also { synchronized(this) { known[versionId to word] = it } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
}

/**
 * Debounced search-as-you-type for the Search screen: a search runs once typing pauses for
 * [debounceMillis], or right away on [submit]. Every new request cancels the one before it,
 * so a slow search for an earlier query can never overwrite the results for a newer one.
 * The version is read when the search actually runs, see [onVersionChange]. A search can find
 * more after its first results ([loadMore], #382), and does while the screen shows it ([loadAll],
 * #636); [debounceMillis] is read per search, as searching a licensed version sends requests to
 * YouVersion and waits longer for typing to pause.
 */
class VerseSearch(
    private val scope: CoroutineScope,
    private val search: suspend (query: String, versionId: String) -> WordSearchPage,
    private val currentVersionId: () -> String,
    private val debounceMillis: () -> Long = { DEBOUNCE_MILLIS }
) {
    private val _query = MutableStateFlow("")
    /** The search field's text, exactly as typed. */
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var requestedQuery = ""
    private var more: (suspend () -> WordSearchPage)? = null

    /** The text changed: search it once typing pauses, or go back to idle if it's too short to search.
     *  Without [search] (Search is in "By meaning", #435), only the text changes: nothing runs. */
    fun onQueryChange(text: String, search: Boolean = true) {
        _query.value = text
        val query = text.trim()
        if (!search || (query.length < MIN_QUERY_LENGTH && !query.isIdeograph())) {
            reset()
            return
        }
        // "love" -> "love " shouldn't search again, and neither should re-typing a pending query.
        val inFlight = job?.isActive == true
        if (inFlight && requestedQuery == query) return
        if (!inFlight && _state.value.query == query && !_state.value.hasError) return
        launchSearch(query, debounceMillis())
    }

    /** The keyboard's Search key, a suggestion chip or Retry: search now instead of waiting out the debounce. */
    fun submit() {
        val query = _query.value.trim()
        if (query.isNotEmpty()) launchSearch(query, delayMillis = 0)
    }

    /**
     * The Bible version changed. Results on screen (or a search already running) belong to the old one,
     * so they go right away, never to be read under the new one's name (#646), and the search runs again.
     */
    fun onVersionChange() {
        val query = if (job?.isActive == true) requestedQuery else _state.value.query
        if (query.isEmpty()) return
        job?.cancel()
        _state.value = SearchUiState(query = query, versionId = currentVersionId(), isSearching = true)
        launchSearch(query, delayMillis = 0)
    }

    /**
     * Finds the rest of each search's results, a batch after another, until there are no more or one
     * fails (#636): the count and the bar are only right with all of them, and a licensed version
     * can't say how many there are. Runs until cancelled, so leaving the screen stops it after the
     * batch under way and coming back carries on. After a failure (offline, too many requests) it
     * asks for nothing until [loadMore] is called for Retry, then goes on by itself.
     */
    suspend fun loadAll() {
        state.collect { state ->
            if (!state.isFindingMore) return@collect
            // A batch sets the state just before its job ends, and loadMore ignores a job still running.
            job?.join()
            if (_state.value.isFindingMore) loadMore()
        }
    }

    /** The next results: [loadAll]'s next batch, or Retry after [SearchUiState.moreFailed]. */
    fun loadMore() {
        val next = more ?: return
        if (job?.isActive == true) return // a search, or more for this one, is already running
        val query = _state.value.query
        val versionId = _state.value.versionId ?: return
        job = scope.launch {
            _state.update { it.copy(isLoadingMore = true, moreFailed = false) }
            val loadsDone = _state.value.loadsDone + 1
            _state.value = try {
                val page = next()
                ensureActive()
                stateFor(query, versionId, page).copy(loadsDone = loadsDone)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                _state.value.copy(isLoadingMore = false, moreFailed = true, loadsDone = loadsDone)
            }
        }
    }

    private fun reset() {
        job?.cancel()
        requestedQuery = ""
        more = null
        _state.value = SearchUiState()
    }

    private fun launchSearch(query: String, delayMillis: Long) {
        job?.cancel()
        requestedQuery = query
        more = null
        job = scope.launch {
            delay(delayMillis)
            val versionId = currentVersionId()
            _state.update { it.copy(isSearching = true) }
            // A cancelled search must set nothing, even if it ended with an answer or its own error (#646).
            _state.value = try {
                val page = search(query, versionId)
                ensureActive()
                stateFor(query, versionId, page)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                SearchUiState(query = query, versionId = versionId, hasError = true)
            }
        }
    }

    private fun stateFor(query: String, versionId: String, page: WordSearchPage): SearchUiState {
        more = page.loadMore
        return SearchUiState(
            query = query,
            versionId = versionId,
            results = page.verses,
            canLoadMore = page.loadMore != null,
            moreFailed = page.moreFailed,
            savedChaptersOnly = page.savedChaptersOnly,
            closeMatchesFor = page.closeMatchesFor,
            truncated = page.truncated,
            phraseVerses = page.phraseVerses,
            inBibleOrder = page.inBibleOrder,
            missingPassage = page.missingPassage,
            mayMissSome = page.mayMissSome,
            wholeWordsOnly = page.wholeWordsOnly
        )
    }

    companion object {
        const val DEBOUNCE_MILLIS = 300L
        /** For a licensed version (#382): each search is a request to YouVersion, so wait for a real pause. */
        const val REMOTE_DEBOUNCE_MILLIS = 700L
        /** Shorter queries match nearly every verse, so they only run when submitted explicitly. */
        const val MIN_QUERY_LENGTH = 2
    }
}

/** A single Chinese character is a whole word ("爱", love), so it's searched as typed too (#90). */
internal fun String.isIdeograph(): Boolean =
    codePointCount(0, length) == 1 && Character.isIdeographic(codePointAt(0))
