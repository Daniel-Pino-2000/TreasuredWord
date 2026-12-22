package com.application.bibleapp.server.routes

import com.application.bibleapp.server.db.dbQuery
import com.application.bibleapp.server.db.tables.PracticeDays
import com.application.bibleapp.server.models.PracticeDaysRequest
import com.application.bibleapp.server.models.PracticeDaysResponse
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.insert
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Memorize streak's days (#462). Needs the database, like the other route tests. */
class PracticeDayRoutesTest {

    private val today: LocalDate get() = LocalDate.now(ZoneOffset.UTC)

    private suspend fun HttpClient.push(token: String, days: List<String>): HttpResponse =
        post("/api/v1/practice-days") {
            contentType(ContentType.Application.Json)
            bearerAuth(token)
            setBody(PracticeDaysRequest(days))
        }

    private suspend fun HttpResponse.days(): List<String> = Json.decodeFromString<PracticeDaysResponse>(bodyAsText()).days

    @Test
    fun verifyPushThenPull() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        val token = client.registerTestUser().auth.accessToken
        val yesterday = today.minusDays(1).toString()

        val pushed = client.push(token, listOf(today.toString(), yesterday))
        assertEquals(HttpStatusCode.OK, pushed.status)
        assertEquals(listOf(yesterday, today.toString()), pushed.days())

        val pulled = client.get("/api/v1/practice-days") { bearerAuth(token) }.days()
        assertEquals(listOf(yesterday, today.toString()), pulled)
        val since = client.get("/api/v1/practice-days?since=$today") { bearerAuth(token) }.days()
        assertEquals(listOf(today.toString()), since)
    }

    /** The issue's case: a tablet Monday–Wednesday, a phone Thursday. The union has all four. */
    @Test
    fun verifyTwoDevicesMergeByUnionAndDuplicatesAreIgnored() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        val token = client.registerTestUser().auth.accessToken
        val (mon, tue, wed, thu) = (3L downTo 0L).map { today.minusDays(it).toString() }

        client.push(token, listOf(mon, tue, wed))
        val phone = client.push(token, listOf(thu, wed)) // wed again: already there, no error
        assertEquals(HttpStatusCode.OK, phone.status)
        assertEquals(listOf(mon, tue, wed, thu), phone.days())
        assertEquals(listOf(mon, tue, wed, thu), client.push(token, emptyList()).days())
    }

    @Test
    fun verifyDaysAreKeptPerAccount() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        val first = client.registerTestUser().auth.accessToken
        val second = client.registerTestUser().auth.accessToken

        client.push(first, listOf(today.toString()))
        assertEquals(emptyList(), client.get("/api/v1/practice-days") { bearerAuth(second) }.days())
    }

    @Test
    fun verifyPushTrimsDaysOlderThanTheWindow() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        val registered = client.registerTestUser()
        val token = registered.auth.accessToken
        val userId = UUID.fromString(registered.auth.userId)
        val tooOld = oldestPracticeDayKept(today).minusDays(1)
        // Stored before the window moved past it, as it would be after a year of use.
        dbQuery {
            PracticeDays.insert {
                it[PracticeDays.userId] = userId
                it[day] = tooOld
            }
        }
        assertEquals(listOf(tooOld.toString()), client.get("/api/v1/practice-days") { bearerAuth(token) }.days())

        assertEquals(listOf(today.toString()), client.push(token, listOf(today.toString())).days())
    }

    @Test
    fun verifyInvalidDaysAreRefused() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        val token = client.registerTestUser().auth.accessToken

        assertEquals(HttpStatusCode.BadRequest, client.push(token, listOf("2026-356")).status)
        assertEquals(HttpStatusCode.BadRequest, client.push(token, listOf(today.plusDays(5).toString())).status)
    }

    @Test
    fun verifySignedOutIsRefused() = testApplication {
        environment { config = ApplicationConfig("application.conf") }
        val client = createClient { install(ContentNegotiation) { json() } }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/practice-days").status)
    }
}
