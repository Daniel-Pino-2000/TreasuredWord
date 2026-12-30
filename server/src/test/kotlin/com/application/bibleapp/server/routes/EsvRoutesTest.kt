package com.application.bibleapp.server.routes

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.application.bibleapp.server.esv.EsvFailed
import com.application.bibleapp.server.esv.EsvQuota
import com.application.bibleapp.server.esv.EsvQuotaTest
import com.application.bibleapp.server.esv.EsvSearchHit
import com.application.bibleapp.server.esv.EsvSearchResults
import com.application.bibleapp.server.esv.EsvSource
import com.application.bibleapp.server.esv.EsvThrottled
import com.application.bibleapp.server.models.ErrorResponse
import com.application.bibleapp.server.models.EsvAudioResponse
import com.application.bibleapp.server.models.EsvChapterResponse
import com.application.bibleapp.server.models.EsvSearchRequest
import com.application.bibleapp.server.models.EsvSearchResponse
import com.application.bibleapp.server.models.EsvStatusResponse
import com.application.bibleapp.server.serverModule
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import com.application.bibleapp.server.db.deleteExpiredRows
import com.application.bibleapp.server.db.tables.EsvUsage
import com.application.bibleapp.server.esv.DbEsvUsageStore
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The ESV through the server (#377): "not available" without a key, chapters and search passed
 * through from a fake Crossway (made-up text, never real ESV), the key's limits, the per-IP
 * limits, nothing in the logs, and no way from the AI code to the ESV.
 */
class EsvRoutesTest {

    private class FakeEsv(
        var chapter: suspend (Int, Int) -> String = { book, chapter -> "<p>made-up $book:$chapter</p>" },
        var audio: suspend (Int, Int) -> String? = { book, chapter -> "https://audio.example/made-up/$book-$chapter.mp3" }
    ) : EsvSource {
        val calls = mutableListOf<String>()
        override suspend fun chapterHtml(bookId: Int, chapter: Int): String {
            calls += "chapter $bookId:$chapter"
            return chapter(bookId, chapter)
        }
        override suspend fun search(query: String, page: Int): EsvSearchResults {
            calls += "search $query $page"
            return EsvSearchResults(page, 2, listOf(EsvSearchHit("John 1:1", "made-up")), totalResults = 145)
        }
        override suspend fun chapterAudioUrl(bookId: Int, chapter: Int): String? {
            calls += "audio $bookId:$chapter"
            return audio(bookId, chapter)
        }
    }

    private fun ApplicationTestBuilder.start(
        esv: EsvSource?,
        quota: EsvQuota = EsvQuota(EsvQuotaTest.MemoryUsageStore(), Clock.systemUTC())
    ): HttpClient {
        environment {
            config = ApplicationConfig("application.conf")
                .mergeWith(MapApplicationConfig().apply { put("ktor.application.modules", emptyList()) })
        }
        application { serverModule(emailSender = FakeEmailSender(), esv = esv, esvQuota = quota) }
        return createClient { install(ContentNegotiation) { json() } }
    }

    private suspend fun HttpClient.chapter(book: Int, chapter: Int, ip: String = "203.0.113.20"): HttpResponse =
        get("/api/v1/esv/chapters/$book/$chapter") { header("True-Client-IP", ip) }

    private suspend fun HttpClient.search(q: String, page: Int = 1, ip: String = "203.0.113.20"): HttpResponse =
        post("/api/v1/esv/search") {
            header("True-Client-IP", ip)
            contentType(ContentType.Application.Json)
            setBody(EsvSearchRequest(q, page))
        }

    private suspend fun HttpClient.audio(book: Int, chapter: Int, ip: String = "203.0.113.20"): HttpResponse =
        get("/api/v1/esv/audio/$book/$chapter") { header("True-Client-IP", ip) }

    @Test
    fun aChaptersRecordingAddressIsLookedUpOnceForAWhile() = testApplication {
        val fake = FakeEsv()
        val client = start(fake)

        val response = client.audio(43, 3)
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(EsvAudioResponse("https://audio.example/made-up/43-3.mp3"), response.body<EsvAudioResponse>())

        assertEquals(HttpStatusCode.OK, client.audio(43, 3).status)
        assertEquals(HttpStatusCode.OK, client.audio(43, 4).status)
        assertEquals(listOf("audio 43:3", "audio 43:4"), fake.calls, "a kept address costs no query")
    }

    @Test
    fun aKeptAddressDoesNotWaitForTheQuota() = testApplication {
        val fake = FakeEsv()
        val client = start(fake, EsvQuota(EsvQuotaTest.MemoryUsageStore(), Clock.systemUTC(), perMinute = 1))

        assertEquals(HttpStatusCode.OK, client.audio(19, 23).status)
        assertEquals(HttpStatusCode.OK, client.audio(19, 23).status, "pausing and coming back works past the limit")
        assertEquals(HttpStatusCode.TooManyRequests, client.audio(19, 24).status)
    }

    @Test
    fun audioIsRefusedOutsideTheBibleWithoutAKeyOrWithoutARecording() = testApplication {
        val fake = FakeEsv(audio = { _, _ -> null })
        val client = start(fake)
        assertEquals(HttpStatusCode.BadRequest, client.audio(67, 1).status)
        assertEquals(HttpStatusCode.BadRequest, client.audio(1, 151).status)
        assertEquals(HttpStatusCode.NotFound, client.audio(1, 1).status)
        assertEquals(listOf("audio 1:1"), fake.calls)
    }

    @Test
    fun withoutAKeyThereIsNoAudio() = testApplication {
        val audio = start(esv = null).audio(43, 3)
        assertEquals(HttpStatusCode.ServiceUnavailable, audio.status)
        assertEquals("ESV_UNAVAILABLE", audio.body<ErrorResponse>().code)
    }

    @Test
    fun withoutAKeyTheEsvIsNotAvailable() = testApplication {
        val client = start(esv = null)

        assertEquals(EsvStatusResponse(available = false), client.get("/api/v1/esv/status").body<EsvStatusResponse>())
        val chapter = client.chapter(43, 3)
        assertEquals(HttpStatusCode.ServiceUnavailable, chapter.status)
        assertEquals("ESV_UNAVAILABLE", chapter.body<ErrorResponse>().code)
        assertEquals(HttpStatusCode.ServiceUnavailable, client.search("love").status)
    }

    @Test
    fun aChapterIsPassedThroughWithoutSigningIn() = testApplication {
        val fake = FakeEsv()
        val client = start(fake)

        assertEquals(EsvStatusResponse(available = true), client.get("/api/v1/esv/status").body<EsvStatusResponse>())
        val response = client.chapter(43, 3)
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(EsvChapterResponse("<p>made-up 43:3</p>"), response.body<EsvChapterResponse>())

        client.chapter(43, 3)
        assertEquals(listOf("chapter 43:3", "chapter 43:3"), fake.calls, "nothing is cached: each read asks Crossway")
    }

    @Test
    fun aChapterOutsideTheBibleIsRefusedWithoutAskingCrossway() = testApplication {
        val fake = FakeEsv()
        val client = start(fake)
        for ((book, chapter) in listOf(0 to 1, 67 to 1, 1 to 0, 1 to 151)) {
            assertEquals(HttpStatusCode.BadRequest, client.chapter(book, chapter).status, "$book:$chapter")
        }
        assertEquals(HttpStatusCode.BadRequest, client.get("/api/v1/esv/chapters/john/3").status)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun anEmptyChapterIsNotFound() = testApplication {
        val client = start(FakeEsv(chapter = { _, _ -> "" }))
        assertEquals(HttpStatusCode.NotFound, client.chapter(1, 1).status)
    }

    @Test
    fun aSearchPageIsPassedThrough() = testApplication {
        val fake = FakeEsv()
        val client = start(fake)

        val response = client.search("  in the beginning ", page = 2)

        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<EsvSearchResponse>()
        assertEquals(2, body.page)
        assertEquals(2, body.totalPages)
        assertEquals(145, body.totalResults)
        assertEquals("John 1:1", body.results.single().reference)
        assertEquals(listOf("search in the beginning 2"), fake.calls, "trimmed")
    }

    @Test
    fun aSearchMustBeShortWithAPageInRange() = testApplication {
        val fake = FakeEsv()
        val client = start(fake)
        assertEquals(HttpStatusCode.BadRequest, client.search(" ").status)
        assertEquals(HttpStatusCode.BadRequest, client.search("a".repeat(ESV_SEARCH_MAX_CHARS + 1)).status)
        assertEquals(HttpStatusCode.BadRequest, client.search("love", page = 0).status)
        assertEquals(HttpStatusCode.BadRequest, client.search("love", page = ESV_SEARCH_MAX_PAGE + 1).status)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun pastTheKeysLimitTheServerSaysBusyWithoutAskingCrossway() = testApplication {
        val fake = FakeEsv()
        val client = start(fake, EsvQuota(EsvQuotaTest.MemoryUsageStore(), Clock.systemUTC(), perMinute = 2))

        assertEquals(HttpStatusCode.OK, client.chapter(1, 1, ip = "203.0.113.31").status)
        assertEquals(HttpStatusCode.OK, client.chapter(1, 2, ip = "203.0.113.32").status)
        val busy = client.chapter(1, 3, ip = "203.0.113.33")

        assertEquals(HttpStatusCode.TooManyRequests, busy.status, "the limit is for every reader together")
        assertEquals("ESV_BUSY", busy.body<ErrorResponse>().code)
        assertTrue((busy.headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: 0) > 0)
        assertEquals(2, fake.calls.size)
    }

    @Test
    fun crosswaysThrottlingAndFailuresAreSaidPlainly() = testApplication {
        val fake = FakeEsv(chapter = { _, _ -> throw EsvThrottled(42) })
        val client = start(fake)

        val throttled = client.chapter(1, 1)
        assertEquals(HttpStatusCode.TooManyRequests, throttled.status)
        assertEquals("42", throttled.headers[HttpHeaders.RetryAfter])

        fake.chapter = { _, _ -> throw EsvFailed("down") }
        val failed = client.chapter(1, 1)
        assertEquals(HttpStatusCode.BadGateway, failed.status)
        assertEquals("ESV_FAILED", failed.body<ErrorResponse>().code)
    }

    @Test
    fun oneIpGets20AMinute() = testApplication {
        val client = start(FakeEsv())
        repeat(20) { assertEquals(HttpStatusCode.OK, client.chapter(1, it + 1, ip = "198.51.100.40").status) }
        assertEquals(HttpStatusCode.TooManyRequests, client.chapter(1, 21, ip = "198.51.100.40").status)
        assertEquals(HttpStatusCode.OK, client.chapter(1, 21, ip = "198.51.100.41").status, "another IP has its own 20")
    }

    @Test
    fun noChapterSearchOrTextIsLogged() = testApplication {
        val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
        val logged = ListAppender<ILoggingEvent>().apply { start(); root.addAppender(this) }
        try {
            val client = start(FakeEsv())
            client.chapter(19, 23)
            client.search("a very private search")
            val lines = logged.list.map { it.formattedMessage }
            assertFalse(lines.any { "/esv/" in it || "private search" in it || "made-up" in it }, lines.joinToString("\n"))
        } finally {
            root.detachAppender(logged)
        }
    }

    /** The hour's and day's counts are kept in `esv_usage`, so a restart doesn't reset them. */
    @Test
    fun theCountsAreKeptInTheDatabase() = testApplication {
        start(esv = null)
        client.get("/health") // starts the server, which connects the database
        val store = DbEsvUsageStore()
        // A random time years ahead: the retention cleanup never deletes it, and runs against the
        // same database never meet.
        val base = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(Duration.ofDays(3_650)).plusMillis(Random.nextLong(0, 1_000_000_000))
        try {
            repeat(3) { store.add(base) }
            store.add(base.plus(Duration.ofMinutes(30)))
            store.add(base.plus(Duration.ofHours(2)))
            val now = base.plus(Duration.ofHours(2))
            assertEquals(
                1 to 5,
                store.counts(hourFrom = now.minus(Duration.ofMinutes(59)), dayFrom = now.minus(Duration.ofMinutes(1439)))
            )
        } finally {
            transaction { EsvUsage.deleteWhere { (minute greaterEq base) and (minute lessEq base.plus(Duration.ofHours(3))) } }
        }
    }

    /** Counts older than a day are deleted by the retention cleanup; `now` is the real time, as in RetentionCleanupTest. */
    @Test
    fun countsOlderThanADayAreDeleted() = testApplication {
        start(esv = null)
        client.get("/health")
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val old = now.minus(Duration.ofDays(1)).minusMillis(Random.nextLong(60_000, 3_600_000))
        val recent = now.minus(Duration.ofHours(23)).minusMillis(Random.nextLong(0, 3_600_000))
        try {
            DbEsvUsageStore().apply { add(old); add(recent) }

            deleteExpiredRows(now)

            val left = transaction { EsvUsage.selectAll().where { EsvUsage.minute inList listOf(old, recent) }.map { it[EsvUsage.minute] } }
            assertEquals(listOf(recent), left)
        } finally {
            transaction { EsvUsage.deleteWhere { minute inList listOf(old, recent) } }
        }
    }

    /**
     * Crossway bars the ESV from any AI system (#377): the Bible Helper's and search by meaning's
     * code never names the ESV package, so they can't fetch or receive its text.
     */
    @Test
    fun theAiCodeCannotReachTheEsv() {
        val main = File("src/main/kotlin/com/application/bibleapp/server")
        val aiFiles = File(main, "ai").walkTopDown().filter { it.extension == "kt" }.toList() +
            File(main, "search").walkTopDown().filter { it.extension == "kt" }.toList() +
            File(main, "routes").listFiles()!!.filter { it.name.startsWith("Ai") || it.name.startsWith("Search") || it.name == "AskTiming.kt" }
        assertTrue(aiFiles.size > 10, "found the AI code: ${aiFiles.size} files")
        val esv = Regex("""\besv\b""", RegexOption.IGNORE_CASE)
        val offenders = aiFiles.filter { esv.containsMatchIn(it.readText()) }
        assertTrue(offenders.isEmpty(), "AI code mentions the ESV: $offenders")
    }
}
