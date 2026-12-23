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

        assertEquals(EsvSearchResults(2, 3, listOf(EsvSearchHit("John 1:1", "made-up"))), found)
        assertEquals("word", requests.single().url.parameters["q"])
        assertEquals("20", requests.single().url.parameters["page-size"])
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
    fun chapterQueryPadsTheBookAndChapter() {
        assertEquals("01001001-01001999", EsvApiClient.chapterQuery(1, 1))
        assertEquals("19119001-19119999", EsvApiClient.chapterQuery(19, 119))
    }
}
