package com.application.bibleapp.server.esv

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the server asks Crossway (#377), against a fake: the key in the Authorization header only,
 * the chapter by verse ids, and Crossway's errors. The HTML here is made up, never real ESV text.
 */
class EsvApiClientTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun client(status: HttpStatusCode = HttpStatusCode.OK, body: String = "", headers: Map<String, String> = emptyMap()) =
        EsvApiClient(
            apiKey = "test-key",
            baseUrl = "https://esv.example",
            engine = MockEngine { request ->
                requests += request
                respond(body, status, headersOf(*headers.map { (k, v) -> k to listOf(v) }.toTypedArray()))
            }
        )

    @Test
    fun aChapterIsAskedForByVerseIdsWithTheKeyInTheHeader() = runBlocking {
        val html = client(body = """{"passages":["<p>made-up</p>"," <p>text</p>"],"query":"x"}""").chapterHtml(65, 1)

        assertEquals("<p>made-up</p> <p>text</p>", html)
        val request = requests.single()
        assertEquals("/v3/passage/html/", request.url.encodedPath)
        assertEquals("65001001-65001999", request.url.parameters["q"])
        assertEquals("false", request.url.parameters["include-audio-link"])
        assertEquals("Token test-key", request.headers[HttpHeaders.Authorization])
        assertFalse("test-key" in request.url.toString(), "the key never goes in the URL")
    }

    @Test
    fun aSearchPageIsParsed() = runBlocking {
        val found = client(
            body = """{"page":2,"total_pages":3,"total_results":45,"results":[{"reference":"John 1:1","content":"made-up"}]}"""
        ).search("word", 2)

        assertEquals(EsvSearchResults(2, 3, listOf(EsvSearchHit("John 1:1", "made-up")), totalResults = 45), found)
        assertEquals("word", requests.single().url.parameters["q"])
        assertEquals("100", requests.single().url.parameters["page-size"])
    }

    @Test
    fun crosswaysThrottlingIsPassedOnWithItsWait() = runBlocking {
        val e = assertFailsWith<EsvThrottled> {
            client(HttpStatusCode.TooManyRequests, headers = mapOf(HttpHeaders.RetryAfter to "42")).chapterHtml(1, 1)
        }
        assertEquals(42L, e.retryAfterSeconds)
    }

    @Test
    fun aRefusedKeyOrAnotherErrorIsAFailure() = runBlocking {
        for (status in listOf(HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden, HttpStatusCode.InternalServerError)) {
            val e = assertFailsWith<EsvFailed> { client(status).chapterHtml(1, 1) }
            assertTrue(e.message!!.isNotBlank())
        }
    }

    @Test
    fun aChaptersRecordingIsTheAddressCrosswayRedirectsTo() = runBlocking {
        val url = client(HttpStatusCode.Found, headers = mapOf(HttpHeaders.Location to "https://audio.example/made-up/43003.mp3"))
            .chapterAudioUrl(43, 3)

        assertEquals("https://audio.example/made-up/43003.mp3", url)
        val request = requests.single()
        assertEquals("/v3/passage/audio/", request.url.encodedPath)
        assertEquals("43003001-43003999", request.url.parameters["q"])
        assertEquals("Token test-key", request.headers[HttpHeaders.Authorization])
        assertEquals(1, requests.size, "the redirect is read, not followed")
    }

    @Test
    fun aRelativeRedirectIsMadeWholeAndAnythingButHttpsIsRefused() = runBlocking {
        assertEquals(
            "https://esv.example/audio/made-up.mp3",
            client(HttpStatusCode.Found, headers = mapOf(HttpHeaders.Location to "/audio/made-up.mp3")).chapterAudioUrl(1, 1)
        )
        assertFailsWith<EsvFailed> {
            client(HttpStatusCode.Found, headers = mapOf(HttpHeaders.Location to "http://audio.example/a.mp3")).chapterAudioUrl(1, 1)
        }
        assertFailsWith<EsvFailed> { client(HttpStatusCode.OK, body = "not a redirect").chapterAudioUrl(1, 1) }
        assertEquals(null, client(HttpStatusCode.Found).chapterAudioUrl(1, 1), "no Location: no recording")
        assertFailsWith<EsvThrottled> { client(HttpStatusCode.TooManyRequests).chapterAudioUrl(1, 1) }
        Unit
    }

    @Test
    fun chapterQueryPadsTheBookAndChapter() {
        assertEquals("01001001-01001999", EsvApiClient.chapterQuery(1, 1))
        assertEquals("19119001-19119999", EsvApiClient.chapterQuery(19, 119))
    }
}
