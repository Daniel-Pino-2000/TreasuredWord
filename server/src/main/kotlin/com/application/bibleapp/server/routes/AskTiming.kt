package com.application.bibleapp.server.routes

import com.application.bibleapp.server.ai.AiCompletion
import com.application.bibleapp.server.ai.AiMessage
import com.application.bibleapp.server.ai.AiProvider
import java.lang.management.ManagementFactory

/**
 * How long each step of one Bible Helper question took (#494), logged as one line when the
 * question ends, so a week of Render's logs shows where the wait before the first words goes:
 * taking the daily count (Neon waking up shows here), the topic-guide embedding, and the AI's
 * first words, each from the moment the request arrived. [serverUpMillis] tells a question that
 * woke the server from one on a warm one. Nothing about the person or their question is logged.
 *
 * [now] is in nanoseconds ([System.nanoTime]); tests pass their own.
 */
internal class AskTiming(
    private val serverUpMillis: Long = ManagementFactory.getRuntimeMXBean().uptime,
    private val now: () -> Long = System::nanoTime
) {
    private val started = now()

    /** "question", "passage" or "starter". */
    var kind = "question"
    var streaming = false
    /** How the question ended; stays "not answered" for a refused, failed or abandoned one. */
    var outcome = "not answered"
    private var reservedAt: Long? = null
    private var guidesMillis: Long? = null
    private var firstWordsAt: Long? = null

    fun reserved() {
        reservedAt = now()
    }

    /** Times [match], the topic-guide embedding, which runs alongside taking the count. */
    suspend fun <T> guides(match: suspend () -> T): T {
        val start = now()
        try {
            return match()
        } finally {
            guidesMillis = (now() - start) / NANOS_PER_MILLI
        }
    }

    /** The first piece of the answer arrived; only the first call counts. */
    fun firstWords() {
        if (firstWordsAt == null) firstWordsAt = now()
    }

    /** The log line: steps not taken are left out, so "firstWords" missing means no words came. */
    fun summary(): String = buildString {
        append("AI ask timing: kind=").append(kind)
        append(" streaming=").append(streaming)
        append(" outcome=").append(outcome.replace(' ', '_'))
        append(" serverUp=").append(serverUpMillis / 1000).append("s")
        reservedAt?.let { append(" reserve=").append(sinceStart(it)).append("ms") }
        guidesMillis?.let { append(" guides=").append(it).append("ms") }
        firstWordsAt?.let { append(" firstWords=").append(sinceStart(it)).append("ms") }
        append(" total=").append(sinceStart(now())).append("ms")
    }

    private fun sinceStart(at: Long) = (at - started) / NANOS_PER_MILLI

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}

/** [this] provider, telling [timing] when the first piece of its answer arrives (#494). */
internal fun AiProvider.timedBy(timing: AskTiming): AiProvider {
    val provider = this
    return object : AiProvider {
        override suspend fun complete(messages: List<AiMessage>, maxTokens: Int): AiCompletion =
            provider.complete(messages, maxTokens).also { timing.firstWords() }

        override suspend fun stream(messages: List<AiMessage>, maxTokens: Int, onText: suspend (String) -> Unit): AiCompletion =
            provider.stream(messages, maxTokens) { piece ->
                if (piece.isNotEmpty()) timing.firstWords()
                onText(piece)
            }.also { timing.firstWords() }
    }
}
