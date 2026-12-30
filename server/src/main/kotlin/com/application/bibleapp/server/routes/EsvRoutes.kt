package com.application.bibleapp.server.routes

import com.application.bibleapp.server.esv.EsvAudioLinks
import com.application.bibleapp.server.esv.EsvFailed
import com.application.bibleapp.server.esv.EsvQuota
import com.application.bibleapp.server.esv.EsvSource
import com.application.bibleapp.server.esv.EsvThrottled
import com.application.bibleapp.server.models.ErrorResponse
import com.application.bibleapp.server.models.EsvAudioResponse
import com.application.bibleapp.server.models.EsvChapterResponse
import com.application.bibleapp.server.models.EsvSearchRequest
import com.application.bibleapp.server.models.EsvSearchResponse
import com.application.bibleapp.server.models.EsvSearchResult
import com.application.bibleapp.server.models.EsvStatusResponse
import com.application.bibleapp.server.plugins.ESV_HOURLY_RATE_LIMIT
import com.application.bibleapp.server.plugins.ESV_RATE_LIMIT
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.CancellationException

/** The longest ESV search: a few words, as the app sends them. */
const val ESV_SEARCH_MAX_CHARS = 100

/** The last page the app may ask for: 100 results a page, so 1,000 verses. */
const val ESV_SEARCH_MAX_PAGE = 10

/**
 * The ESV, read through this server (#377), so the ESV API key stays here instead of in every
 * APK. No sign-in, like reading in the app; the app sends these requests without the account's
 * token, so the server can't link a chapter to a person. What reaches Crossway comes from the
 * server's address, not the reader's.
 *
 * - `GET /esv/status`: whether the ESV is available (ESV_API_KEY is set). The app offers the ESV
 *   only after this says yes.
 * - `GET /esv/chapters/{bookId}/{chapter}`: one chapter as Crossway's HTML.
 * - `POST /esv/search`: one page of Crossway's word search; POST so the words never land in a URL.
 * - `GET /esv/audio/{bookId}/{chapter}`: where Crossway's recording of the chapter streams from
 *   (#422). The app streams the MP3 from Crossway itself; [audioLinks] keeps the address a few
 *   minutes, so pausing and coming back doesn't cost another query.
 *
 * No text is kept: it goes straight back to the app, which stores at most 500 verses.
 * [quota] holds the key's 60/1,000/5,000 for everyone together, and the `esv` zones hold each IP
 * to its share. With [source] null (no key) every route but status answers ESV_UNAVAILABLE. These
 * paths are left out of the request log (Monitoring.kt).
 */
fun Route.esvRoutes(source: EsvSource?, quota: EsvQuota, audioLinks: EsvAudioLinks = EsvAudioLinks()) {
    route("/esv") {
        get("/status") {
            call.respond(HttpStatusCode.OK, EsvStatusResponse(available = source != null))
        }
        rateLimit(ESV_HOURLY_RATE_LIMIT) {
            rateLimit(ESV_RATE_LIMIT) {
                get("/chapters/{bookId}/{chapter}") {
                    val bookId = call.parameters["bookId"]?.toIntOrNull()
                    val chapter = call.parameters["chapter"]?.toIntOrNull()
                    if (bookId == null || chapter == null || !isChapter(bookId, chapter)) {
                        call.respondNotAChapter()
                        return@get
                    }
                    val esv = source ?: return@get call.respondEsvUnavailable()
                    val html = call.askCrossway(quota) { esv.chapterHtml(bookId, chapter) } ?: return@get
                    if (html.isBlank()) {
                        call.respond(HttpStatusCode.NotFound, ErrorResponse("NOT_FOUND", "The ESV has no such chapter"))
                    } else {
                        call.respond(HttpStatusCode.OK, EsvChapterResponse(html))
                    }
                }
                get("/audio/{bookId}/{chapter}") {
                    val bookId = call.parameters["bookId"]?.toIntOrNull()
                    val chapter = call.parameters["chapter"]?.toIntOrNull()
                    if (bookId == null || chapter == null || !isChapter(bookId, chapter)) {
                        call.respondNotAChapter()
                        return@get
                    }
                    val esv = source ?: return@get call.respondEsvUnavailable()
                    val lookUp: suspend () -> AudioLink = { AudioLink(audioLinks.get(bookId, chapter) { esv.chapterAudioUrl(bookId, chapter) }) }
                    // A kept address costs no query, so it doesn't wait for the quota.
                    val link = if (audioLinks.isFresh(bookId, chapter)) lookUp() else call.askCrossway(quota, lookUp) ?: return@get
                    val url = link.url
                    if (url == null) {
                        call.respond(HttpStatusCode.NotFound, ErrorResponse("NOT_FOUND", "The ESV has no recording of that chapter"))
                    } else {
                        call.respond(HttpStatusCode.OK, EsvAudioResponse(url))
                    }
                }
                post("/search") {
                    val request = try {
                        call.receive<EsvSearchRequest>()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.BadRequest, ErrorResponse("VALIDATION_ERROR", "The request body isn't a valid search"))
                        return@post
                    }
                    val query = request.q.trim()
                    if (query.isEmpty() || query.length > ESV_SEARCH_MAX_CHARS || request.page !in 1..ESV_SEARCH_MAX_PAGE) {
                        call.respond(HttpStatusCode.BadRequest, ErrorResponse(
                            "VALIDATION_ERROR",
                            "q must be 1-$ESV_SEARCH_MAX_CHARS characters and page 1-$ESV_SEARCH_MAX_PAGE"
                        ))
                        return@post
                    }
                    val esv = source ?: return@post call.respondEsvUnavailable()
                    val found = call.askCrossway(quota) { esv.search(query, request.page) } ?: return@post
                    call.respond(HttpStatusCode.OK, EsvSearchResponse(
                        page = found.page,
                        totalPages = found.totalPages,
                        totalResults = found.totalResults,
                        results = found.hits.map { EsvSearchResult(it.reference, it.content) }
                    ))
                }
            }
        }
    }
}

/** A looked-up recording's address, null when Crossway has none (so [askCrossway]'s null still means "answered"). */
private class AudioLink(val url: String?)

private fun isChapter(bookId: Int, chapter: Int) = bookId in 1..66 && chapter in 1..150

private suspend fun ApplicationCall.respondNotAChapter() =
    respond(HttpStatusCode.BadRequest, ErrorResponse("VALIDATION_ERROR", "bookId must be 1-66 and chapter 1-150"))

private suspend fun ApplicationCall.respondEsvUnavailable() =
    respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("ESV_UNAVAILABLE", "The ESV isn't available on this server"))

/**
 * Runs [request] if [quota] has room, answering the call itself when it can't: 429 ESV_BUSY with
 * Retry-After when the key's limit is reached (ours or Crossway's), 502 ESV_FAILED when Crossway
 * failed. Null means the call has been answered.
 */
private suspend fun <T> ApplicationCall.askCrossway(quota: EsvQuota, request: suspend () -> T): T? {
    quota.reserve()?.let { waitSeconds ->
        respondEsvBusy(waitSeconds)
        return null
    }
    return try {
        request()
    } catch (e: CancellationException) {
        throw e
    } catch (e: EsvThrottled) {
        respondEsvBusy(e.retryAfterSeconds ?: 60)
        null
    } catch (e: EsvFailed) {
        respond(HttpStatusCode.BadGateway, ErrorResponse("ESV_FAILED", "The ESV couldn't be read right now"))
        null
    }
}

private suspend fun ApplicationCall.respondEsvBusy(waitSeconds: Long) {
    response.header(HttpHeaders.RetryAfter, waitSeconds.toString())
    respond(HttpStatusCode.TooManyRequests, ErrorResponse("ESV_BUSY", "The ESV is busy; try again in $waitSeconds seconds"))
}
