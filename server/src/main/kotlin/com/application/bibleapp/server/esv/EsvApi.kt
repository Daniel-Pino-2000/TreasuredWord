package com.application.bibleapp.server.esv

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.config.ApplicationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.net.URI

/** One verse of a Crossway search result: its reference ("John 3:16") and its text. */
data class EsvSearchHit(val reference: String, val content: String)

/** One page of Crossway's search; [totalPages] tells the app whether there are more, [totalResults] how many verses there are in all. */
data class EsvSearchResults(val page: Int, val totalPages: Int, val hits: List<EsvSearchHit>, val totalResults: Int? = null)

/** Crossway throttled the key (HTTP 429); [retryAfterSeconds] is its Retry-After, when given. */
class EsvThrottled(val retryAfterSeconds: Long?) : Exception("ESV API rate limit reached")

/** Crossway couldn't be reached, refused the key, or answered something unreadable. */
class EsvFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Where the ESV comes from (#377): Crossway's ESV API, or a fake in tests. The text passes
 * straight through to the app: nothing here keeps it, and nothing else on the server can ask
 * for it (the AI routes and search by meaning never touch this package; EsvSeparationTest).
 */
interface EsvSource {
    /** [bookId] (1–66) [chapter] as Crossway's HTML; empty when Crossway has no such chapter. */
    suspend fun chapterHtml(bookId: Int, chapter: Int): String

    /** Page [page] (from 1) of Crossway's word search for [query]. */
    suspend fun search(query: String, page: Int): EsvSearchResults

    /**
     * Where Crossway's recording of [bookId] [chapter] streams from (#422): the https address its
     * audio endpoint redirects to, or null when it has none. Only the address passes through here.
     */
    suspend fun chapterAudioUrl(bookId: Int, chapter: Int): String?
}

/**
 * Crossway's free, non-commercial ESV API (https://api.esv.org, #377), called with the key from
 * the ESV_API_KEY environment variable. The key never leaves the server: the conditions say "You
 * may not sell, share, or publish your access key", and inside the APK anyone could have read it.
 * Every call here counts against the key's 5,000 a day, 1,000 an hour and 60 a minute, so the
 * routes ask [EsvQuota] first. No text is cached: each chapter the app asks for is one query.
 */
class EsvApiClient(
    private val apiKey: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    engine: HttpClientEngine = CIO.create()
) : EsvSource {
    private val client = HttpClient(engine) {
        install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MILLIS }
        // The audio endpoint answers with a redirect to the MP3; its address is what the app
        // needs (chapterAudioUrl), so redirects are read here, never followed.
        followRedirects = false
    }

    override suspend fun chapterHtml(bookId: Int, chapter: Int): String {
        val body = get("/v3/passage/html/?q=${chapterQuery(bookId, chapter).encodeURLParameter()}&$CHAPTER_OPTIONS")
        return json.decodeFromString(PassageDto.serializer(), body).passages.joinToString("")
    }

    override suspend fun search(query: String, page: Int): EsvSearchResults {
        val body = get("/v3/passage/search/?q=${query.encodeURLParameter()}&page-size=$SEARCH_PAGE_SIZE&page=$page")
        val dto = json.decodeFromString(SearchDto.serializer(), body)
        return EsvSearchResults(dto.page, dto.totalPages, dto.results.map { EsvSearchHit(it.reference, it.content) }, dto.totalResults)
    }

    override suspend fun chapterAudioUrl(bookId: Int, chapter: Int): String? {
        val response = send("/v3/passage/audio/?q=${chapterQuery(bookId, chapter).encodeURLParameter()}")
        if (response.status.value !in REDIRECTS) {
            check(response)
            log.warn("ESV API: audio answered HTTP {} instead of a redirect", response.status.value)
            throw EsvFailed("ESV audio answered ${response.status.value} instead of a redirect")
        }
        val location = response.headers[HttpHeaders.Location]?.trim().orEmpty()
        if (location.isEmpty()) return null
        val url = try {
            URI(baseUrl + "/").resolve(location)
        } catch (e: IllegalArgumentException) {
            throw EsvFailed("ESV audio redirected to an unreadable address", e)
        }
        // The app streams from it: only https, so nothing about a reader goes out in the clear.
        if (url.scheme != "https" || url.host.isNullOrEmpty()) throw EsvFailed("ESV audio redirected to a non-https address")
        return url.toString()
    }

    private suspend fun get(path: String): String {
        val response = send(path)
        check(response)
        return try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EsvFailed("Couldn't read the ESV API's answer", e)
        }
    }

    private suspend fun send(path: String): HttpResponse =
        try {
            client.get(baseUrl + path) { header("Authorization", "Token $apiKey") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EsvFailed("Couldn't reach the ESV API", e)
        }

    /** Returns for 200; throws [EsvThrottled] or [EsvFailed] for anything else. */
    private fun check(response: HttpResponse) {
        when (response.status) {
            HttpStatusCode.OK -> return
            HttpStatusCode.TooManyRequests -> {
                val retryAfter = response.headers["Retry-After"]?.toLongOrNull()
                log.warn("ESV API: throttled, retry after {}s", retryAfter)
                throw EsvThrottled(retryAfter)
            }
            // A revoked or mistyped key: only a new key fixes it (docs/bible-licensing.md).
            HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> {
                log.error("ESV API refused the key: HTTP {}", response.status.value)
                throw EsvFailed("ESV API refused the key")
            }
            else -> {
                log.warn("ESV API: HTTP {}", response.status.value)
                throw EsvFailed("ESV API returned ${response.status.value}")
            }
        }
    }

    @Serializable
    private data class PassageDto(val passages: List<String> = emptyList())

    @Serializable
    private data class SearchDto(
        val page: Int = 1,
        @SerialName("total_pages") val totalPages: Int = 1,
        @SerialName("total_results") val totalResults: Int? = null,
        val results: List<SearchResultDto> = emptyList()
    )

    @Serializable
    private data class SearchResultDto(val reference: String = "", val content: String = "")

    companion object {
        private val log = LoggerFactory.getLogger(EsvApiClient::class.java)
        private val json = Json { ignoreUnknownKeys = true }
        const val DEFAULT_BASE_URL = "https://api.esv.org"
        private const val TIMEOUT_MILLIS = 20_000L
        /** Crossway's most (api.esv.org/docs/passage-search): most searches are one query, and the app asks for five at most (#636, #645). */
        const val SEARCH_PAGE_SIZE = 100
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)

        /**
         * What a chapter request asks for: the text with its verse numbers, headings, psalm titles
         * and footnotes, without what the app shows itself (the reference, the copyright, which the
         * chapter's credit carries in full) or doesn't offer (audio, cross-references).
         */
        private const val CHAPTER_OPTIONS = "include-passage-references=false&include-short-copyright=false" +
            "&include-copyright=false&include-audio-link=false&include-crossrefs=false&include-css-link=false" +
            "&include-footnotes=true&include-footnote-body=true&include-headings=true&include-subheadings=true" +
            "&include-verse-numbers=true&include-first-verse-numbers=true&include-chapter-numbers=true" +
            "&include-surrounding-chapters=false&include-book-titles=false&include-verse-anchors=false&wrapping-div=false"

        /**
         * A whole chapter as Crossway's verse ids, `BBCCC001-BBCCC999` (Genesis 1 is
         * `01001001-01001999`), so a one-chapter book like Jude needs no special name.
         */
        internal fun chapterQuery(bookId: Int, chapter: Int): String {
            val prefix = "%02d%03d".format(bookId, chapter)
            return "${prefix}001-${prefix}999"
        }

        /** The client for ESV_API_KEY (`esv.apiKey`), or null when it isn't set: the ESV routes then answer ESV_UNAVAILABLE. */
        fun fromConfig(config: ApplicationConfig): EsvApiClient? {
            val key = config.propertyOrNull("esv.apiKey")?.getString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return EsvApiClient(key)
        }
    }
}
