package com.application.bibleapp.server.routes

import com.application.bibleapp.server.ai.AiCompletion
import com.application.bibleapp.server.ai.AiMessage
import com.application.bibleapp.server.ai.AiProvider
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** [AskTiming] (#494): one log line with each step's time, from when the request arrived. */
class AskTimingTest {

    private var nowMillis = 0L
    private fun timing() = AskTiming(serverUpMillis = 42_500, now = { nowMillis * 1_000_000 })

    @Test
    fun anAnsweredQuestionLogsEveryStep() = runBlocking {
        val timing = timing().apply { streaming = true }
        nowMillis = 120
        timing.reserved()
        timing.guides { nowMillis = 900 }
        nowMillis = 6_300
        timing.firstWords()
        nowMillis = 7_000
        timing.firstWords() // only the first piece counts
        timing.outcome = "answered"
        nowMillis = 9_800

        assertEquals(
            "AI ask timing: kind=question streaming=true outcome=answered serverUp=42s " +
                "reserve=120ms guides=780ms firstWords=6300ms total=9800ms",
            timing.summary()
        )
    }

    @Test
    fun stepsNotTakenAreLeftOut() {
        val timing = timing().apply { kind = "passage" }
        nowMillis = 50
        timing.reserved()
        timing.outcome = "no answer"
        nowMillis = 12_050

        assertEquals(
            "AI ask timing: kind=passage streaming=false outcome=no_answer serverUp=42s reserve=50ms total=12050ms",
            timing.summary()
        )
    }

    @Test
    fun theTimedProviderMarksTheFirstPieceOfTheAnswer() = runBlocking {
        val provider = object : AiProvider {
            override suspend fun complete(messages: List<AiMessage>, maxTokens: Int) = error("not used")
            override suspend fun stream(messages: List<AiMessage>, maxTokens: Int, onText: suspend (String) -> Unit): AiCompletion {
                nowMillis = 3_000
                onText("")
                nowMillis = 5_000
                onText("Grace ")
                nowMillis = 8_000
                onText("is a gift.")
                return AiCompletion("Grace is a gift.", cutOff = false, neurons = null)
            }
        }
        val timing = timing()
        val pieces = mutableListOf<String>()

        provider.timedBy(timing).stream(emptyList(), 10) { pieces += it }

        assertEquals(listOf("", "Grace ", "is a gift."), pieces)
        assertEquals(true, timing.summary().contains(" firstWords=5000ms "))
    }
}
