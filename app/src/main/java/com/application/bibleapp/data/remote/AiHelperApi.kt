package com.application.bibleapp.data.remote

import android.util.Log
import com.application.bibleapp.utils.NetworkWatch
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Every way a Bible Helper request can end (#127), so the chat screen (#128) has one `when` with
 * one message per case instead of status codes. The failures are also [AiReportResult]s.
 */
sealed interface AiAskResult {
    data class Answer(
        val answer: String,
        val crisis: Boolean,
        val remainingToday: Int?,
        val promptVersion: String?
    ) : AiAskResult

    sealed interface Failure : AiAskResult, AiReportResult

    /** This user has asked today's 15 questions. [resetsAtMillis] is the next 00:00 UTC. */
    data class DailyLimit(val resetsAtMillis: Long) : Failure

    /** Cloudflare's free daily quota is used up for everyone, until [resetsAtMillis] (00:00 UTC). */
    data class Resting(val resetsAtMillis: Long) : Failure

    /** More than 5 questions in a minute, or the AI busy for a few minutes (#344): "Please wait a moment". */
    data object RateLimited : Failure

    /** The AI failed or took too long, or something else went wrong on the way ("Try again"). */
    data object Unavailable : Failure

    /** The server refused the question itself (a 400): asking it again can't help (#496), so
     *  there's no Retry, only "The Bible Helper can't answer this". */
    data object Unanswerable : Failure

    /** The phone couldn't reach the server. */
    data object Offline : Failure

    /** Not signed in, or the session couldn't be refreshed: the sign-in nudge. */
    data object SignedOut : Failure
}

/** The day's questions: [remaining] of [limit] left until [resetsAtMillis] (00:00 UTC, #465). */
data class AiUsage(val remaining: Int, val limit: Int, val resetsAtMillis: Long)

/** An answer while it's being written (#285): the text so far, and whether the server has said
 *  it's a crisis answer, whose help card then shows first. */
data class AiPartialAnswer(val text: String, val crisis: Boolean)

/** How reporting an answer (#130) ended: [Sent], or one of [AiAskResult.Failure]. */
sealed interface AiReportResult {
    data object Sent : AiReportResult
}

/**
 * `POST /api/v1/ai/ask` and `POST /api/v1/ai/reports` (docs/ai_helper_plan.md section 5, #127).
 * Uses the shared signed-in client, whose Auth plugin attaches the token and refreshes it on a 401
 * by itself — so a 401 that still reaches us means the session is gone. [client] and [now] are
 * swappable for tests (MockEngine, a fixed clock). [phoneIsOnline], when given, tells a phone
 * that's really offline from a connection that dropped while the server was slow (#280);
 * false on a network Android couldn't confirm (#586).
 * [dropConnections] closes the pooled connections before a stream is asked again (#495), on [io]:
 * closing a TLS socket writes to the network, which Android forbids on the main thread (#576).
 * [network], when given, is waited on before a broken stream is asked again (#558).
 */
class AiHelperApi(
    private val client: () -> HttpClient = { HttpClientProvider.client },
    private val baseUrl: String = HttpClientProvider.BASE_URL,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = { Log.w(TAG, it) },
    private val phoneIsOnline: (() -> Boolean)? = null,
    private val dropConnections: () -> Unit = HttpClientProvider::dropPooledConnections,
    private val network: NetworkWatch? = null,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun ask(request: AiAskRequestDto): AiAskResult = try {
        val response = client().post("$baseUrl/ai/ask") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (response.status.isSuccess()) {
            val body = response.body<AiAskResponseDto>()
            AiAskResult.Answer(body.answer, body.crisis, body.remainingToday, body.promptVersion)
        } else {
            failureFor(response)
        }
    } catch (e: Exception) {
        failureFor(e, "ask")
    }

    /**
     * Like [ask], but through `POST /ai/ask/stream` (#285): [onPartial] gets the answer so far
     * each time a piece of it arrives, and the result is the same as [ask]'s once it's complete.
     * A stream that stops partway is [AiAskResult.Unavailable] (or [AiAskResult.Offline]), and the
     * server gives the daily question back. A server without the endpoint (404) is asked through
     * [ask]; one that answers all at once is read the same way.
     *
     * The server pings a quiet stream every 10 s (#495), so [STREAM_SILENCE_MILLIS] without any
     * data means the connection died, as mobile networks do silently with quiet ones. Such a
     * stream, or one that broke after it started, is asked once more on a fresh connection, with
     * the usual long timeout, before the failure is shown. [onPartial] then starts over.
     *
     * With a [network] to watch, that second try waits until a network is ready (#558): turning
     * Wi-Fi off leaves the phone with no network for a moment before mobile data takes over, and
     * a try right away fails too. Only a phone still without one after the wait is offline.
     */
    suspend fun askStreaming(request: AiAskRequestDto, onPartial: (AiPartialAnswer) -> Unit): AiAskResult {
        var shown = false
        val startedOn = network?.current()
        val first = streamOnce(request, silenceMillis = STREAM_SILENCE_MILLIS) { shown = true; onPartial(it) }
        if (first !is StreamAttempt.Broke) return first.result
        if (network != null) {
            val brokeAt = now()
            val ready = network.awaitUsable(startedOn)
            log("AI stream broke; network ${if (ready) "ready" else "still gone (offline)"} after ${now() - brokeAt} ms")
            if (!ready) return AiAskResult.Offline
        } else if (phoneIsOnline?.invoke() == false) {
            return first.result
        }
        log("AI stream went quiet or broke; asking again on a fresh connection")
        // Off the main thread, where the screen calls this: closing the dead connection there
        // crashed the app, so the answer never came and only a restart's Retry worked (#576).
        withContext(io) { dropConnections() }
        if (shown) onPartial(AiPartialAnswer("", false))
        return streamOnce(request, silenceMillis = null, onPartial).result
    }

    /** How one try of [askStreaming] ended: with its [result], or [Broke] and worth one more try. */
    private sealed interface StreamAttempt {
        val result: AiAskResult
        data class Finished(override val result: AiAskResult) : StreamAttempt
        data class Broke(override val result: AiAskResult) : StreamAttempt
    }

    /** One request to `/ai/ask/stream`; [silenceMillis], when given, replaces the socket timeout. */
    private suspend fun streamOnce(
        request: AiAskRequestDto,
        silenceMillis: Long?,
        onPartial: (AiPartialAnswer) -> Unit
    ): StreamAttempt {
        var streaming = false
        return try {
            val client = client()
            client.preparePost("$baseUrl/ai/ask/stream") {
                contentType(ContentType.Application.Json)
                setBody(request)
                // A client without the HttpTimeout plugin (some tests) refuses a timeout setting.
                if (silenceMillis != null && client.pluginOrNull(HttpTimeout) != null) {
                    timeout { socketTimeoutMillis = silenceMillis }
                }
            }.execute { response ->
                when {
                    response.status == HttpStatusCode.NotFound -> null
                    !response.status.isSuccess() -> StreamAttempt.Finished(failureFor(response))
                    response.contentType()?.match(ContentType.Text.EventStream) != true -> {
                        val body = response.body<AiAskResponseDto>()
                        StreamAttempt.Finished(AiAskResult.Answer(body.answer, body.crisis, body.remainingToday, body.promptVersion))
                    }
                    else -> {
                        streaming = true
                        readStream(response.bodyAsChannel(), onPartial)
                    }
                }
            } ?: StreamAttempt.Finished(ask(request))
        } catch (e: Exception) {
            val failure = failureFor(e, "ask")
            // Silence (no headers or no data in time), or a connection that dropped mid-stream:
            // a fresh connection may well work. A request that never got through doesn't retry.
            if (isSilentConnection(e) || (streaming && isRetriableNetworkError(e))) StreamAttempt.Broke(failure)
            else StreamAttempt.Finished(failure)
        }
    }

    /** Reads `/ai/ask/stream`'s events (docs/api_contract.md) until `done` or `error`. Lines that
     *  are neither `event:` nor `data:`, like the server's `: ping` (#495), are skipped. */
    private suspend fun readStream(channel: ByteReadChannel, onPartial: (AiPartialAnswer) -> Unit): StreamAttempt {
        val text = StringBuilder()
        var crisis = false
        var event = ""
        while (true) {
            val line = channel.readUTF8Line() ?: break
            when {
                line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                line.startsWith("data:") -> {
                    val data = line.removePrefix("data:").trim()
                    when (event) {
                        "text" -> {
                            text.append(HttpClientProvider.json.decodeFromString(AiStreamTextDto.serializer(), data).text)
                            onPartial(AiPartialAnswer(text.toString(), crisis))
                        }
                        "crisis" -> {
                            crisis = true
                            onPartial(AiPartialAnswer(text.toString(), crisis))
                        }
                        "done" -> {
                            val body = HttpClientProvider.json.decodeFromString(AiAskResponseDto.serializer(), data)
                            return StreamAttempt.Finished(AiAskResult.Answer(body.answer, body.crisis, body.remainingToday, body.promptVersion))
                        }
                        "error" -> {
                            val code = runCatching { HttpClientProvider.json.decodeFromString(BackendErrorDto.serializer(), data).code }.getOrNull()
                            log("AI stream stopped: $code")
                            return StreamAttempt.Finished(
                                when (code) {
                                    CODE_RESTING -> AiAskResult.Resting(nextUtcMidnight())
                                    // Cloudflare's API rate limit (#344): over in minutes, like too many questions at once.
                                    CODE_BUSY -> AiAskResult.RateLimited
                                    else -> AiAskResult.Unavailable
                                }
                            )
                        }
                    }
                }
            }
        }
        // The connection closed before the end: the server counts it as no answer too.
        log("AI stream ended without an answer")
        return StreamAttempt.Broke(AiAskResult.Unavailable)
    }

    /**
     * `GET /ai/usage` (#465): the day's questions left and the allowance, or null when it couldn't
     * be read (offline, signed out, a server without it). Never counts as a question.
     */
    suspend fun usage(): AiUsage? = try {
        val response = client().get("$baseUrl/ai/usage")
        if (response.status.isSuccess()) {
            response.body<AiUsageResponseDto>().let { AiUsage(it.remainingToday, it.limit, nextUtcMidnight()) }
        } else {
            log("AI usage failed: ${response.status.value}")
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log("AI usage failed: ${e.javaClass.simpleName}")
        null
    }

    suspend fun report(request: AiReportRequestDto): AiReportResult = try {
        val response = client().post("$baseUrl/ai/reports") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (response.status.isSuccess()) AiReportResult.Sent else failureFor(response)
    } catch (e: Exception) {
        failureFor(e, "report")
    }

    /** A non-2xx answer from the server, by status and the error body's `code`. */
    private suspend fun failureFor(response: HttpResponse): AiAskResult.Failure {
        val code = errorCode(response)
        return when (response.status) {
            HttpStatusCode.Unauthorized -> AiAskResult.SignedOut
            HttpStatusCode.TooManyRequests ->
                if (code == CODE_DAILY_LIMIT) AiAskResult.DailyLimit(nextUtcMidnight()) else AiAskResult.RateLimited
            HttpStatusCode.ServiceUnavailable ->
                if (code == CODE_RESTING) AiAskResult.Resting(nextUtcMidnight()) else AiAskResult.Unavailable
            HttpStatusCode.BadRequest -> {
                // The same question is refused the same way every time (#496), so Retry can't help.
                log("AI request rejected: ${response.status.value} $code")
                AiAskResult.Unanswerable
            }
            else -> {
                log("AI request failed: ${response.status.value} $code")
                AiAskResult.Unavailable
            }
        }
    }

    /** A request that never got an answer: the phone's connection ([AiAskResult.Offline]) unless
     *  the server took the request and didn't answer in time — Render waking up, or the AI slow. */
    private fun failureFor(e: Exception, what: String): AiAskResult.Failure {
        if (e is CancellationException) throw e
        log("AI $what failed: ${e.javaClass.simpleName}: ${e.message}")
        return when {
            isServerResponseTimeout(e) -> AiAskResult.Unavailable
            // A connection that dropped while the phone is online isn't "you're offline" (#280).
            isRetriableNetworkError(e) -> if (phoneIsOnline?.invoke() == true) AiAskResult.Unavailable else AiAskResult.Offline
            // e.g. a 200 whose body isn't an answer
            else -> AiAskResult.Unavailable
        }
    }

    private suspend fun errorCode(response: HttpResponse): String? = try {
        HttpClientProvider.json.decodeFromString(BackendErrorDto.serializer(), response.bodyAsText()).code
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null // no body (Ktor's rate limiter) or not JSON
    }

    private fun nextUtcMidnight(): Long = nextUtcMidnight(now())

    private companion object {
        const val TAG = "AiHelperApi"
        const val CODE_DAILY_LIMIT = "AI_DAILY_LIMIT"
        const val CODE_RESTING = "AI_RESTING"
        const val CODE_BUSY = "AI_BUSY"

        /** No data for this long on the answer stream means a dead connection (#495): the server
         *  pings every 10 s, so this allows two lost pings and some slow network on top. */
        const val STREAM_SILENCE_MILLIS = 30_000L
    }
}

/** The daily limits reset at 00:00 UTC (plan section 5); the screen shows it in local time. */
internal fun nextUtcMidnight(nowMillis: Long): Long = (nowMillis / DAY_MILLIS + 1) * DAY_MILLIS

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
