package com.application.bibleapp.server.routes

import com.application.bibleapp.server.db.tables.AiDailyUsage
import com.application.bibleapp.server.models.AiUsageResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** GET /api/v1/ai/usage (#465): the day's questions left, before any question is asked. */
class AiUsageRoutesTest {

    private suspend fun HttpClient.usage(user: TestUser?): HttpResponse =
        get("/api/v1/ai/usage") { user?.let { bearerAuth(it.auth.accessToken) } }

    private suspend fun HttpResponse.body() = Json.decodeFromString<AiUsageResponse>(bodyAsText())

    private fun used(user: TestUser, clock: MutableClock, count: Int) = transaction {
        AiDailyUsage.insert {
            it[userId] = UUID.fromString(user.auth.userId)
            it[day] = LocalDate.ofInstant(clock.now, ZoneOffset.UTC)
            it[this.count] = count
        }
    }

    @Test
    fun theResetIsTheNextUtcMidnightAndTheCountStaysInRange() {
        val clock = MutableClock(Instant.parse("2026-12-22T23:59:59Z"))

        assertEquals(AiUsageResponse(15, 15, "2026-12-23T00:00:00Z"), aiUsage(15, clock))
        assertEquals(0, aiUsage(-1, clock).remainingToday)
        clock.now = Instant.parse("2026-12-23T00:00:00Z")
        assertEquals("2026-12-24T00:00:00Z", aiUsage(3, clock).resetsAt)
    }

    @Test
    fun signedOutIs401() = testApplication {
        val client = startWithFakeAi()

        assertEquals(HttpStatusCode.Unauthorized, client.usage(user = null).status)
    }

    @Test
    fun aFreshDayHasAllFifteen() = testApplication {
        val clock = MutableClock(Instant.parse("2026-12-22T15:30:00Z"))
        val client = startWithFakeAi(clock = clock)
        val user = client.registerTestUser()

        val response = client.usage(user)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(AiUsageResponse(15, 15, "2026-12-23T00:00:00Z"), response.body())
    }

    @Test
    fun aPartlyUsedDayCountsQuestionsFromAnyDevice() = testApplication {
        // The count is the account's, so questions asked on another phone are in it too.
        val clock = MutableClock()
        val client = startWithFakeAi(clock = clock)
        val user = client.registerTestUser()
        used(user, clock, 4)

        assertEquals(11, client.usage(user).body().remainingToday)
    }

    @Test
    fun aUsedUpDayIsZeroUntilTheNextUtcDay() = testApplication {
        val clock = MutableClock()
        val client = startWithFakeAi(clock = clock)
        val user = client.registerTestUser()
        used(user, clock, 15)

        assertEquals(0, client.usage(user).body().remainingToday)

        clock.now = clock.now.plus(Duration.ofDays(1))
        assertEquals(15, client.usage(user).body().remainingToday)
    }

    @Test
    fun lookingDoesNotCountAsAQuestion() = testApplication {
        val clock = MutableClock()
        val client = startWithFakeAi(clock = clock)
        val user = client.registerTestUser()
        used(user, clock, 10)

        repeat(7) { assertEquals(HttpStatusCode.OK, client.usage(user).status) }
        assertEquals(5, client.usage(user).body().remainingToday)
    }
}
