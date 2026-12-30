package com.application.bibleapp.data.remote

import android.content.SharedPreferences
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The ESV through our server (#377), on Ktor's MockEngine: off until the server says it's
 * available, no account on any request, no key anywhere, and the server's answers. The HTML is
 * made up, never real ESV text.
 */
class EsvBibleSourceTest {

    /** SharedPreferences in memory: only what [EsvAvailability] uses. */
    private class MemoryPrefs : SharedPreferences {
        val values = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = values
        override fun getString(key: String?, defValue: String?) = values[key] as String? ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?) = defValues
        override fun getInt(key: String?, defValue: Int) = values[key] as Int? ?: defValue
        override fun getLong(key: String?, defValue: Long) = values[key] as Long? ?: defValue
        override fun getFloat(key: String?, defValue: Float) = values[key] as Float? ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean) = values[key] as Boolean? ?: defValue
        override fun contains(key: String?) = key in values
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            override fun putString(key: String?, value: String?) = apply { values[key!!] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = this
            override fun putInt(key: String?, value: Int) = apply { values[key!!] = value }
            override fun putLong(key: String?, value: Long) = apply { values[key!!] = value }
            override fun putFloat(key: String?, value: Float) = apply { values[key!!] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { values[key!!] = value }
            override fun remove(key: String?) = apply { values.remove(key) }
            override fun clear() = apply { values.clear() }
            override fun commit() = true
            override fun apply() {}
        }
    }

    private val sent = mutableListOf<HttpRequestData>()
    private var now = 1_000_000L
    private val availability = EsvAvailability(MemoryPrefs()) { now }

    private fun source(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): EsvBibleSource {
        val client = HttpClient(MockEngine { request ->
            sent += request
            handler(request)
        }) {
            install(ContentNegotiation) { json(HttpClientProvider.json) }
            // As the app's shared client: signed in, the token would go to every backend request…
            install(Auth) {
                backendBearer(backendHost = "backend.test", storedTokens = { BearerTokens("token", "refresh") }, refresh = { null })
            }
        }
        return EsvBibleSource(availability, baseUrl = "https://backend.test/api/v1", client = client, log = {})
    }

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String, vararg headers: Pair<String, String>) =
        respond(body, status, headersOf(HttpHeaders.ContentType to listOf("application/json"), *headers.map { it.first to listOf(it.second) }.toTypedArray()))

    @Test
    fun `the ESV is off until the server says it's available`() = runTest {
        assertFalse(availability.isAvailable)
        assertTrue(availability.isStale)

        source { json(HttpStatusCode.OK, """{"available":false}""") }.checkAvailability()
        assertFalse("no key on the server: nothing changes", availability.isAvailable)
        assertFalse(availability.isStale)

        now += EsvAvailability.CHECK_EVERY_MS + 1
        assertTrue("asked again twice a day", availability.isStale)
        val esv = source { json(HttpStatusCode.OK, """{"available":true}""") }
        esv.checkAvailability()
        assertTrue(esv.isAvailable)
        assertEquals("/api/v1/esv/status", sent.last().url.encodedPath)
    }

    @Test
    fun `a check that changes the answer is emitted, both ways`() = runTest {
        val esv = source { json(HttpStatusCode.OK, """{"available":true}""") }
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { esv.availableFlow.toList(seen) }
        assertEquals("what was known before the check", listOf(false), seen)

        esv.checkAvailability()
        assertEquals("the picker hears the ESV arrive (#561)", listOf(false, true), seen)

        now += EsvAvailability.CHECK_EVERY_MS + 1
        source { json(HttpStatusCode.OK, """{"available":false}""") }.checkAvailability()
        assertEquals("and hears it leave", listOf(false, true, false), seen)
    }

    @Test
    fun `an ESV_UNAVAILABLE answer is emitted too`() = runTest {
        availability.record(true)
        val esv = source { json(HttpStatusCode.ServiceUnavailable, """{"code":"ESV_UNAVAILABLE","message":""}""") }
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { esv.availableFlow.toList(seen) }
        runCatching { esv.fetchChapter(1, 1) }
        assertEquals(listOf(true, false), seen)
    }

    @Test
    fun `a failed check emits nothing`() = runTest {
        val esv = source { throw IOException("offline") }
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { esv.availableFlow.toList(seen) }
        esv.checkAvailability()
        assertEquals(listOf(false), seen)
    }

    @Test
    fun `a failed check changes nothing`() = runTest {
        source { throw IOException("offline") }.checkAvailability()
        assertFalse(availability.isAvailable)
        assertTrue("tried again next time", availability.isStale)
    }

    @Test
    fun `a chapter comes from our server, with no account and no key`() = runTest {
        val chapter = source { json(HttpStatusCode.OK, """{"html":"<p><b class=\"chapter-num\" id=\"v43003001-1\">3:1&nbsp;</b>Made-up words.</p>"}""") }
            .fetchChapter(43, 3)

        val request = sent.single()
        assertEquals("backend.test", request.url.host)
        assertEquals("/api/v1/esv/chapters/43/3", request.url.encodedPath)
        assertNull("the server can't tell who read it", request.headers[HttpHeaders.Authorization])
        assertEquals(1, chapter.verses.size)
    }

    @Test
    fun `a search is posted, so its words stay out of the URL`() = runTest {
        val page = source {
            json(HttpStatusCode.OK, """{"page":1,"totalPages":2,"totalResults":45,"results":[{"reference":"John 3:16","content":"Made-up  words"}]}""")
        }.search("  so loved ", 1)

        val request = sent.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/v1/esv/search", request.url.encodedPath)
        assertEquals("""{"q":"so loved","page":1}""", (request.body as TextContent).text)
        assertNull(request.headers[HttpHeaders.Authorization])
        assertEquals(listOf(EsvSearchResult(VerseRef(43, 3, 16), "Made-up words")), page.results)
        assertTrue(page.hasMore)
        assertEquals(45, page.total)
    }

    @Test
    fun `busy is passed on with its wait`() = runTest {
        val e = runCatching {
            source { json(HttpStatusCode.TooManyRequests, """{"code":"ESV_BUSY","message":""}""", HttpHeaders.RetryAfter to "30") }.fetchChapter(1, 1)
        }.exceptionOrNull()
        assertTrue(e is EsvBusyException)
        assertEquals(30L, (e as EsvBusyException).retryAfterSeconds)
    }

    @Test
    fun `when the server no longer has the ESV it stops being offered`() = runTest {
        availability.record(true)
        val e = runCatching {
            source { json(HttpStatusCode.ServiceUnavailable, """{"code":"ESV_UNAVAILABLE","message":""}""") }.fetchChapter(1, 1)
        }.exceptionOrNull()
        assertTrue(e is IOException && e !is EsvBusyException)
        assertFalse(availability.isAvailable)
    }
}
