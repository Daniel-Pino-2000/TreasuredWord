package com.application.bibleapp.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.application.bibleapp.utils.NetworkWatch
import java.io.IOException

/** Every server answer and network failure maps to one [AiAskResult] (#127), on Ktor's MockEngine. */
class AiHelperApiTest {

    private val sent = mutableListOf<HttpRequestData>()

    /** What the phone says about its connection; null: the app doesn't know (#280). */
    private var phoneOnline: Boolean? = null

    private fun api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): AiHelperApi {
        val client = HttpClient(MockEngine { request ->
            sent += request
            handler(request)
        }) {
            install(ContentNegotiation) { json(HttpClientProvider.json) }
            install(HttpTimeout)
        }
        val online = phoneOnline
        return AiHelperApi(
            client = { client }, baseUrl = "https://backend.test/api/v1", now = { NOW }, log = {},
            phoneIsOnline = online?.let { value -> { value } },
            dropConnections = { dropOnThread?.let { check(Thread.currentThread() != it) { "NetworkOnMainThreadException" } }; dropped++ },
            network = watch
        )
    }

    /** The phone's network as the retry waits on it (#558); null: not watched. */
    private var watch: FakeNetworkWatch? = null

    private class FakeNetworkWatch(private val comesBack: Boolean) : NetworkWatch {
        val waitedAfter = mutableListOf<Any?>()
        override fun current(): Any = "wifi"
        override suspend fun awaitUsable(previous: Any?): Boolean { waitedAfter += previous; return comesBack }
    }

    /** How often the pooled connections were dropped before a stream was asked again (#495). */
    private var dropped = 0

    /** A thread dropping them fails on, as Android's main thread does: closing a TLS socket writes (#576). */
    private var dropOnThread: Thread? = null

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private suspend fun ask(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        api(handler).ask(QUESTION)

    @Test
    fun `usage reads the count and the allowance, with the next UTC midnight (#465)`() = runTest {
        val usage = api { json(HttpStatusCode.OK, """{"remainingToday":12,"limit":15,"resetsAt":"2026-11-01T00:00:00Z"}""") }.usage()

        assertEquals(AiUsage(12, 15, nextUtcMidnight(NOW)), usage)
        assertEquals("/api/v1/ai/usage", sent.single().url.encodedPath)
        assertEquals("GET", sent.single().method.value)
    }

    @Test
    fun `usage is null when it can't be read (#465)`() = runTest {
        assertEquals(null, api { json(HttpStatusCode.Unauthorized, """{"code":"UNAUTHORIZED","message":"x"}""") }.usage())
        // A server from before the endpoint.
        assertEquals(null, api { json(HttpStatusCode.NotFound, "{}") }.usage())
        assertEquals(null, api { throw IOException("offline") }.usage())
    }

    @Test
    fun `an answer comes back with its crisis flag, count and prompt version`() = runTest {
        val result = ask {
            json(HttpStatusCode.OK, """{"answer":"Yes. [[JHN 3:16]]","crisis":true,"remainingToday":12,"promptVersion":"1"}""")
        }

        assertEquals(AiAskResult.Answer("Yes. [[JHN 3:16]]", crisis = true, remainingToday = 12, promptVersion = "1"), result)
    }

    @Test
    fun `the question goes to the ask endpoint as the contract's JSON`() = runTest {
        ask { json(HttpStatusCode.OK, """{"answer":"…","crisis":false,"remainingToday":14,"promptVersion":"1"}""") }

        val request = sent.single()
        assertEquals("https://backend.test/api/v1/ai/ask", request.url.toString())
        assertEquals(
            """{"messages":[{"role":"user","content":"What does it mean to be born again?"}],"language":"es"}""",
            (request.body as TextContent).text
        )
    }

    @Test
    fun `401 after the token refresh means signed out`() = runTest {
        assertEquals(AiAskResult.SignedOut, ask { respond("", HttpStatusCode.Unauthorized) })
    }

    @Test
    fun `the daily limit resets at the next midnight UTC`() = runTest {
        val result = ask { json(HttpStatusCode.TooManyRequests, """{"code":"AI_DAILY_LIMIT","message":"…"}""") }

        assertEquals(AiAskResult.DailyLimit(NEXT_MIDNIGHT_UTC), result)
    }

    @Test
    fun `429 with no body is the per-minute rate limiter`() = runTest {
        assertEquals(AiAskResult.RateLimited, ask { respond("", HttpStatusCode.TooManyRequests) })
    }

    @Test
    fun `the AI busy for a few minutes is the rate limit's wait a moment`() = runTest {
        // Cloudflare's API rate limit (#344), also how app 1.8 reads it.
        assertEquals(AiAskResult.RateLimited, ask { json(HttpStatusCode.TooManyRequests, """{"code":"AI_BUSY","message":"…"}""") })
    }

    @Test
    fun `Cloudflare's quota used up means resting until midnight UTC`() = runTest {
        val result = ask { json(HttpStatusCode.ServiceUnavailable, """{"code":"AI_RESTING","message":"…"}""") }

        assertEquals(AiAskResult.Resting(NEXT_MIDNIGHT_UTC), result)
    }

    @Test
    fun `the AI failing is unavailable`() = runTest {
        assertEquals(
            AiAskResult.Unavailable,
            ask { json(HttpStatusCode.ServiceUnavailable, """{"code":"AI_UNAVAILABLE","message":"…"}""") }
        )
        // Render's own 503 while the server restarts has no JSON body.
        assertEquals(AiAskResult.Unavailable, ask { respond("<html>", HttpStatusCode.ServiceUnavailable) })
    }

    @Test
    fun `a validation error is unanswerable, so it offers no Retry`() = runTest {
        // Asking the same question again is refused the same way every time (#496).
        assertEquals(
            AiAskResult.Unanswerable,
            ask { json(HttpStatusCode.BadRequest, """{"code":"VALIDATION_ERROR","message":"…","fieldErrors":{"passage":"…"}}""") }
        )
    }

    @Test
    fun `a server error is unavailable`() = runTest {
        assertEquals(AiAskResult.Unavailable, ask { respond("", HttpStatusCode.InternalServerError) })
    }

    @Test
    fun `a 200 that isn't an answer is unavailable`() = runTest {
        assertEquals(AiAskResult.Unavailable, ask { json(HttpStatusCode.OK, """{"unexpected":true}""") })
    }

    @Test
    fun `no connection is offline`() = runTest {
        assertEquals(AiAskResult.Offline, ask { throw IOException("Unable to resolve host") })
    }

    @Test
    fun `no connection while the phone is offline is offline`() = runTest {
        phoneOnline = false
        assertEquals(AiAskResult.Offline, ask { throw IOException("Unable to resolve host") })
    }

    @Test
    fun `a dropped connection while the phone is online is unavailable, not offline (#280)`() = runTest {
        phoneOnline = true
        assertEquals(AiAskResult.Unavailable, ask { throw IOException("unexpected end of stream") })
    }

    @Test
    fun `the server not answering in time is unavailable, not offline`() = runTest {
        assertEquals(
            AiAskResult.Unavailable,
            ask { request -> throw HttpRequestTimeoutException(request.url.toString(), 90_000) }
        )
    }

    @Test
    fun `a report is sent to the reports endpoint`() = runTest {
        val result = api { respond("", HttpStatusCode.NoContent) }.report(
            AiReportRequestDto("Q", "A", AiReportReason.WRONG_VERSE, comment = null, language = "en", promptVersion = "1")
        )

        assertEquals(AiReportResult.Sent, result)
        assertEquals("https://backend.test/api/v1/ai/reports", sent.single().url.toString())
        assertTrue((sent.single().body as TextContent).text.contains(""""reason":"WRONG_VERSE""""))
    }

    @Test
    fun `a report that fails gets the same failures as a question`() = runTest {
        val api = api { respond("", HttpStatusCode.TooManyRequests) }

        assertEquals(AiAskResult.RateLimited, api.report(AiReportRequestDto("Q", "A", AiReportReason.OTHER, language = "en")))
    }

    // ---- Streaming (#285) ----

    private fun MockRequestHandleScope.events(vararg events: Pair<String, String>) = respond(
        events.joinToString("") { (name, data) -> "event: $name\ndata: $data\n\n" },
        HttpStatusCode.OK,
        headersOf(HttpHeaders.ContentType, "text/event-stream")
    )

    private val partials = mutableListOf<AiPartialAnswer>()

    private suspend fun askStreaming(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        api(handler).askStreaming(QUESTION) { partials += it }

    @Test
    fun `a streamed answer reports each step and ends with the whole answer`() = runTest {
        val result = askStreaming {
            events(
                "text" to """{"text":"Grace is "}""",
                "text" to """{"text":"a gift [[EPH 2:8]]"}""",
                "done" to """{"answer":"Grace is a gift [[EPH 2:8]]","crisis":false,"remainingToday":9,"promptVersion":"13"}"""
            )
        }

        assertEquals("https://backend.test/api/v1/ai/ask/stream", sent.single().url.toString())
        assertEquals(
            listOf(AiPartialAnswer("Grace is ", false), AiPartialAnswer("Grace is a gift [[EPH 2:8]]", false)),
            partials
        )
        assertEquals(AiAskResult.Answer("Grace is a gift [[EPH 2:8]]", crisis = false, remainingToday = 9, promptVersion = "13"), result)
    }

    @Test
    fun `the crisis event comes before the text`() = runTest {
        askStreaming {
            events(
                "crisis" to "{}",
                "text" to """{"text":"You matter."}""",
                "done" to """{"answer":"You matter.","crisis":true,"remainingToday":9,"promptVersion":"13"}"""
            )
        }

        assertEquals(listOf(AiPartialAnswer("", true), AiPartialAnswer("You matter.", true)), partials)
    }

    @Test
    fun `a stream that stops partway is unavailable`() = runTest {
        val result = askStreaming {
            events("text" to """{"text":"Grace is "}""", "error" to """{"code":"AI_UNAVAILABLE","message":"…"}""")
        }

        assertEquals(AiAskResult.Unavailable, result)
    }

    @Test
    fun `the free allowance running out partway is resting`() = runTest {
        val result = askStreaming { events("error" to """{"code":"AI_RESTING","message":"…"}""") }

        assertEquals(AiAskResult.Resting(NEXT_MIDNIGHT_UTC), result)
    }

    @Test
    fun `the AI busy partway is the rate limit's wait a moment`() = runTest {
        assertEquals(AiAskResult.RateLimited, askStreaming { events("error" to """{"code":"AI_BUSY","message":"…"}""") })
    }

    @Test
    fun `a stream that closes without its end is asked once more, then unavailable`() = runTest {
        assertEquals(AiAskResult.Unavailable, askStreaming { events("text" to """{"text":"Grace is "}""") })
        assertEquals(2, sent.size)
        assertEquals(1, dropped)
    }

    @Test
    fun `the server's ping lines are skipped (#495)`() = runTest {
        val result = askStreaming {
            respond(
                ": ping\n\nevent: text\ndata: {\"text\":\"Yes.\"}\n\n: ping\n\n" +
                    "event: done\ndata: {\"answer\":\"Yes.\",\"crisis\":false,\"remainingToday\":3,\"promptVersion\":\"5\"}\n\n",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "text/event-stream")
            )
        }

        assertEquals(AiAskResult.Answer("Yes.", false, 3, "5"), result)
        assertEquals(1, sent.size)
    }

    @Test
    fun `the stream waits 30 s for data, and its second try the usual 90 s (#495)`() = runTest {
        askStreaming { throw java.net.SocketTimeoutException("Read timed out") }

        assertEquals(30_000L, sent[0].getCapabilityOrNull(HttpTimeout)?.socketTimeoutMillis)
        assertEquals(null, sent[1].getCapabilityOrNull(HttpTimeout)?.socketTimeoutMillis)
    }

    @Test
    fun `a silent stream is asked again on a fresh connection, and the answer comes (#495)`() = runTest {
        var tries = 0
        val result = askStreaming {
            if (tries++ == 0) throw java.net.SocketTimeoutException("Read timed out")
            events("done" to """{"answer":"Yes.","crisis":false,"remainingToday":3,"promptVersion":"5"}""")
        }

        assertEquals(AiAskResult.Answer("Yes.", false, 3, "5"), result)
        assertEquals(2, sent.size)
        assertEquals(1, dropped)
    }

    @Test
    fun `a silent stream's dead connection is closed off the screen's thread, and the answer comes (#576)`() = runTest {
        // The screen asks on the main thread, where closing the connection crashed the app.
        dropOnThread = Thread.currentThread()
        var tries = 0
        val result = askStreaming {
            if (tries++ == 0) throw java.net.SocketTimeoutException("Socket timeout has expired")
            events("done" to """{"answer":"Yes.","crisis":false,"remainingToday":3,"promptVersion":"5"}""")
        }

        assertEquals(AiAskResult.Answer("Yes.", false, 3, "5"), result)
        assertEquals(2, sent.size)
        assertEquals(1, dropped)
    }

    @Test
    fun `a silent stream is asked again only once (#495)`() = runTest {
        val result = askStreaming { throw java.net.SocketTimeoutException("Read timed out") }

        assertEquals(AiAskResult.Unavailable, result)
        assertEquals(2, sent.size)
    }

    @Test
    fun `the answer starts over when the second try begins (#495)`() = runTest {
        var tries = 0
        askStreaming {
            if (tries++ == 0) events("text" to """{"text":"Grace is "}""")
            else events("text" to """{"text":"Grace "}""", "done" to """{"answer":"Grace.","crisis":false,"remainingToday":3,"promptVersion":"5"}""")
        }

        assertEquals(
            listOf(AiPartialAnswer("Grace is ", false), AiPartialAnswer("", false), AiPartialAnswer("Grace ", false)),
            partials
        )
    }

    @Test
    fun `an error event isn't asked again`() = runTest {
        askStreaming { events("error" to """{"code":"AI_UNAVAILABLE","message":"…"}""") }

        assertEquals(1, sent.size)
        assertEquals(0, dropped)
    }

    @Test
    fun `a request that never got through isn't asked again`() = runTest {
        phoneOnline = true
        askStreaming { throw IOException("Connection refused") }

        assertEquals(1, sent.size)
    }

    @Test
    fun `a stream that breaks while the phone is offline isn't asked again`() = runTest {
        phoneOnline = false
        assertEquals(AiAskResult.Unavailable, askStreaming { events("text" to """{"text":"Grace is "}""") })
        assertEquals(1, sent.size)
    }

    @Test
    fun `a stream that breaks waits for a network, then is asked again on it (#558)`() = runTest {
        // Wi-Fi off mid-answer: at that instant the phone has no network, but mobile data comes.
        phoneOnline = false
        watch = FakeNetworkWatch(comesBack = true)
        var tries = 0
        val result = askStreaming {
            if (tries++ == 0) events("text" to """{"text":"Grace is "}""") // breaks before its end
            else events("done" to """{"answer":"Yes.","crisis":false,"remainingToday":3,"promptVersion":"5"}""")
        }

        assertEquals(AiAskResult.Answer("Yes.", false, 3, "5"), result)
        assertEquals(listOf<Any?>("wifi"), watch?.waitedAfter)
        assertEquals(2, sent.size)
        assertEquals(1, dropped)
    }

    @Test
    fun `a stream that breaks with no network coming back is offline, not asked again (#558)`() = runTest {
        phoneOnline = true // it still looked online when the stream broke
        watch = FakeNetworkWatch(comesBack = false)

        assertEquals(AiAskResult.Offline, askStreaming { events("text" to """{"text":"Grace is "}""") })
        assertEquals(1, sent.size)
        assertEquals(0, dropped)
    }

    @Test
    fun `a request that never got through doesn't wait for a network (#558)`() = runTest {
        watch = FakeNetworkWatch(comesBack = true)

        assertEquals(AiAskResult.Offline, askStreaming { throw IOException("Unable to resolve host") })
        assertEquals(emptyList<Any?>(), watch?.waitedAfter)
        assertEquals(1, sent.size)
    }

    @Test
    fun `a failure before the stream is the usual error`() = runTest {
        val result = askStreaming { json(HttpStatusCode.TooManyRequests, """{"code":"AI_DAILY_LIMIT","message":"…"}""") }

        assertEquals(AiAskResult.DailyLimit(NEXT_MIDNIGHT_UTC), result)
        assertTrue(partials.isEmpty())
    }

    @Test
    fun `a server without the stream asks the usual way`() = runTest {
        val result = askStreaming { request ->
            if (request.url.encodedPath.endsWith("/stream")) {
                json(HttpStatusCode.NotFound, "")
            } else {
                json(HttpStatusCode.OK, """{"answer":"Yes.","crisis":false,"remainingToday":3,"promptVersion":"5"}""")
            }
        }

        assertEquals(listOf("/api/v1/ai/ask/stream", "/api/v1/ai/ask"), sent.map { it.url.encodedPath })
        assertEquals(AiAskResult.Answer("Yes.", crisis = false, remainingToday = 3, promptVersion = "5"), result)
    }

    @Test
    fun `an answer sent all at once is read as one`() = runTest {
        val result = askStreaming { json(HttpStatusCode.OK, """{"answer":"Yes.","crisis":false,"remainingToday":3,"promptVersion":"5"}""") }

        assertEquals(AiAskResult.Answer("Yes.", crisis = false, remainingToday = 3, promptVersion = "5"), result)
    }

    private companion object {
        val QUESTION = AiAskRequestDto(listOf(AiMessageDto("user", "What does it mean to be born again?")), "es")

        // 2026-10-30T15:20:00Z, and the following midnight UTC
        const val NOW = 1_793_373_600_000L
        const val NEXT_MIDNIGHT_UTC = 1_793_404_800_000L
    }
}
