package com.application.bibleapp.data.remote

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.application.bibleapp.data.model.BibleBooks
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** The ESV's limits were reached (HTTP 429): the server's share of Crossway's 60 a minute, 1,000 an hour or 5,000 a day (#377). */
class EsvBusyException(val retryAfterSeconds: Long?) : IOException("ESV rate limit reached")

/** One verse of a Crossway search result (#377): its reference and its text, shown but never saved. */
data class EsvSearchResult(val ref: VerseRef, val text: String)

/**
 * One page of Crossway's search; [hasMore] when there are later pages. [total] is how many verses
 * Crossway found on all of them (null from a server that doesn't say), and [received] how many it
 * sent on this one, which is more than [results] if one couldn't be read (#645).
 */
data class EsvSearchPage(
    val results: List<EsvSearchResult>,
    val hasMore: Boolean,
    val total: Int? = null,
    val received: Int = results.size
)

/**
 * Whether our server can serve the ESV (#377), as `GET /esv/status` last said, kept in [prefs] so
 * it holds across launches. False until the server says yes: the server has the ESV only once
 * Crossway approves the key and it's set there, and until then nothing changes for anyone.
 */
class EsvAvailability(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    private val _available = MutableStateFlow(prefs.getBoolean(KEY_AVAILABLE, false))

    /** The answer as it changes, so the version picker can follow a check that finishes after it
     *  was built (#561): the ESV appears, or leaves, without restarting the app. */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    val isAvailable: Boolean get() = _available.value

    /** Whether it's time to ask the server again: never asked, or not for [CHECK_EVERY_MS]. */
    val isStale: Boolean get() {
        val checkedAt = prefs.getLong(KEY_CHECKED_AT, -1L).takeIf { it >= 0 } ?: return true
        return now() - checkedAt !in 0..CHECK_EVERY_MS // a clock set back counts as stale too
    }

    fun record(available: Boolean) {
        prefs.edit().putBoolean(KEY_AVAILABLE, available).putLong(KEY_CHECKED_AT, now()).apply()
        _available.value = available
    }

    companion object {
        private const val KEY_AVAILABLE = "esv_available"
        private const val KEY_CHECKED_AT = "esv_checked_at"
        /** Twice a day: the answer changes once, when the key is set, so there's no hurry. */
        const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L

        fun from(context: Context) = EsvAvailability(context.applicationContext.getSharedPreferences("esv_prefs", Context.MODE_PRIVATE))
    }
}

/**
 * Reads the ESV through our server (#377, docs/api_contract.md "ESV"), which calls Crossway's
 * free, non-commercial ESV API (https://api.esv.org) with the key. The key never ships in the app:
 * Crossway's conditions say "You may not sell, share, or publish your access key". The server
 * also holds the key's 5,000 queries a day, 1,000 an hour and 60 a minute for every reader
 * together; past them it answers 429 ([EsvBusyException]). So a chapter is fetched only when
 * it's opened (no read-ahead), and search asks for one page at a time.
 *
 * Requests carry no account ([anonymousBackendRequest]): the server can't tell who opened which
 * chapter, and Crossway sees only the server. What may be kept on the phone is decided by
 * [com.application.bibleapp.data.model.EsvStorage].
 */
class EsvBibleSource(
    private val availability: EsvAvailability? = null,
    private val baseUrl: String = HttpClientProvider.BASE_URL,
    private val client: HttpClient = HttpClientProvider.client,
    private val log: (String) -> Unit = { Log.w(TAG, it) }
) {
    /** Whether the ESV is offered: only once our server has said it can serve it. */
    val isAvailable: Boolean get() = availability?.isAvailable == true

    /** [isAvailable] as it changes (#561); always false without [availability]. */
    val availableFlow: StateFlow<Boolean> = availability?.available ?: MutableStateFlow(false).asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checking = AtomicBoolean(false)

    /**
     * Asks the server in the background whether the ESV is available, when the last answer is
     * old ([EsvAvailability.isStale]). Never waits: the version list shows what was known, and
     * follows [availableFlow] once the server answers (#561). A failed check (offline, a sleeping server that
     * took too long) changes nothing and is tried again next time.
     */
    fun refreshAvailabilityIfStale() {
        val availability = availability ?: return
        if (!availability.isStale || !checking.compareAndSet(false, true)) return
        scope.launch {
            try {
                checkAvailability()
            } finally {
                checking.set(false)
            }
        }
    }

    /** `GET /esv/status`, recorded in [availability]; a failure changes nothing. */
    internal suspend fun checkAvailability() {
        val availability = availability ?: return
        try {
            val response = client.get("$baseUrl/esv/status") { anonymousBackendRequest() }
            if (response.status == HttpStatusCode.OK) {
                availability.record(HttpClientProvider.json.decodeFromString(StatusDto.serializer(), response.bodyAsText()).available)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("ESV status check failed: ${e.message}")
        }
    }

    /** [bookId] [chapter] as Crossway's HTML, parsed; its verse count is what the chapter really has. */
    suspend fun fetchChapter(bookId: Int, chapter: Int): EsvHtmlParser.Chapter {
        val body = answer(client.get("$baseUrl/esv/chapters/$bookId/$chapter") { anonymousBackendRequest() })
        return EsvHtmlParser.parse(HttpClientProvider.json.decodeFromString(ChapterDto.serializer(), body).html)
    }

    /** Page [page] (from 1) of Crossway's search for [query]. */
    suspend fun search(query: String, page: Int): EsvSearchPage {
        val response = client.post("$baseUrl/esv/search") {
            anonymousBackendRequest()
            contentType(ContentType.Application.Json)
            setBody(SearchRequestDto(query.trim().take(MAX_QUERY_LENGTH), page))
        }
        val dto = HttpClientProvider.json.decodeFromString(SearchDto.serializer(), answer(response))
        return EsvSearchPage(
            results = dto.results.mapNotNull { result ->
                val ref = parseEsvReference(result.reference) ?: return@mapNotNull null
                val text = result.content.replace(WHITESPACE, " ").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                EsvSearchResult(ref, text)
            },
            hasMore = dto.page < dto.totalPages,
            total = dto.totalResults,
            received = dto.results.size
        )
    }

    /** The body of a 200; otherwise what went wrong, as the server's code says (docs/api_contract.md). */
    private suspend fun answer(response: HttpResponse): String = when (response.status) {
        HttpStatusCode.OK -> response.bodyAsText()
        HttpStatusCode.TooManyRequests -> {
            val retryAfter = response.headers["Retry-After"]?.toLongOrNull()
            log("Busy, retry after ${retryAfter}s")
            throw EsvBusyException(retryAfter)
        }
        // ESV_UNAVAILABLE: the server has no key (any more). The ESV stops being offered.
        HttpStatusCode.ServiceUnavailable -> {
            availability?.record(false)
            throw IOException("The server doesn't offer the ESV")
        }
        else -> throw IOException("ESV request returned ${response.status}")
    }

    @Serializable
    private data class StatusDto(val available: Boolean = false)

    @Serializable
    private data class ChapterDto(val html: String = "")

    @Serializable
    private data class SearchRequestDto(val q: String, val page: Int)

    @Serializable
    private data class SearchDto(
        val page: Int = 1,
        val totalPages: Int = 1,
        val totalResults: Int? = null,
        val results: List<SearchResultDto> = emptyList()
    )

    @Serializable
    private data class SearchResultDto(val reference: String = "", val content: String = "")

    companion object {
        private const val TAG = "EsvSource"
        private const val MAX_QUERY_LENGTH = 100
        private val WHITESPACE = Regex("""\s+""")

        /** "John 3:16" or "Song of Solomon 2:4" (a search result's reference) as a verse; null for a range or anything else. */
        internal fun parseEsvReference(reference: String): VerseRef? {
            val match = REFERENCE.matchEntire(reference.trim()) ?: return null
            val bookId = BibleBooks.getBookByName(match.groupValues[1])?.id ?: return null
            val chapter = match.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: 1
            val verse = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return VerseRef(bookId, chapter, verse)
        }

        // "John 3:16"; a one-chapter book's verse may come as "Jude 3" or "Jude 1:3".
        private val REFERENCE = Regex("""^(.+?)\s+(?:(\d+):)?(\d+)$""")
    }
}
