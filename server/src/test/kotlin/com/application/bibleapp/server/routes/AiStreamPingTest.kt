package com.application.bibleapp.server.routes

import com.application.bibleapp.server.ai.AiCompletion
import com.application.bibleapp.server.ai.AiMessage
import com.application.bibleapp.server.ai.AiProvider
import com.application.bibleapp.server.ai.AiProviderException
import com.application.bibleapp.server.ai.Busy
import com.application.bibleapp.server.models.AiAskResponse
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * The answer stream's `: ping` lines (#495): a quiet stream sends one every `pingEvery`, so mobile
 * networks keep the connection and the app can tell a slow answer from a dead one. No database.
 */
class AiStreamPingTest {

    /** Waits [pauseMillis] before each piece, then fails with [failure] if set. */
    private class SlowAi(
        private val pieces: List<String>,
        private val pauseMillis: Long,
        private val failure: AiProviderException? = null
    ) : AiProvider {
        override suspend fun complete(messages: List<AiMessage>, maxTokens: Int) = error("not used")

        override suspend fun stream(messages: List<AiMessage>, maxTokens: Int, onText: suspend (String) -> Unit): AiCompletion {
            pieces.forEach { delay(pauseMillis); onText(it) }
            delay(pauseMillis)
            failure?.let { throw it }
            return AiCompletion(text = pieces.joinToString(""), cutOff = false, neurons = 1.0)
        }
    }

    private fun answerStream(ai: AiProvider, check: suspend (status: HttpStatusCode, body: String) -> Unit) = testApplication {
        install(ContentNegotiation) { json() }
        routing {
            post("/stream") {
                call.respondAnswerStream(
                    ai, conversation = emptyList(), maxTokens = 100,
                    onNoAnswer = {},
                    respondError = { call.respond(statusFor(it), errorFor(it)) },
                    finish = { AiAskResponse(answer = it.text, crisis = false, remainingToday = 1, promptVersion = "test") },
                    pingEvery = 50.milliseconds
                )
            }
        }
        val response = client.post("/stream")
        check(response.status, response.bodyAsText())
    }

    @Test
    fun aSlowAnswerIsPingedBeforeAndBetweenItsPieces() = answerStream(SlowAi(listOf("Grace ", "is a gift."), pauseMillis = 180)) { status, body ->
        assertEquals(HttpStatusCode.OK, status)
        val beforeText = body.substringBefore("event: text")
        assertTrue(beforeText.contains(": ping\n\n"), body)
        val betweenPieces = body.substringAfter("event: text").substringBefore("event: done")
        assertTrue(betweenPieces.contains(": ping\n\n"), body)
        assertTrue(body.contains("event: done"), body)
    }

    @Test
    fun aQuickAnswerHasNoPings() = answerStream(SlowAi(listOf("Grace ", "is a gift."), pauseMillis = 0)) { status, body ->
        assertEquals(HttpStatusCode.OK, status)
        assertTrue(!body.contains(": ping"), body)
    }

    @Test
    fun aQuickFailureIsStillThePlainError() = answerStream(SlowAi(emptyList(), pauseMillis = 0, failure = Busy("busy"))) { status, body ->
        assertEquals(HttpStatusCode.TooManyRequests, status)
        assertTrue(body.contains("AI_BUSY"), body)
    }

    @Test
    fun aFailureAfterThePingsStartedIsAnErrorEvent() = answerStream(SlowAi(emptyList(), pauseMillis = 180, failure = Busy("busy"))) { status, body ->
        assertEquals(HttpStatusCode.OK, status)
        assertTrue(body.startsWith(": ping\n\n"), body)
        assertTrue(body.contains("event: error\ndata: {\"code\":\"AI_BUSY\""), body)
    }
}
