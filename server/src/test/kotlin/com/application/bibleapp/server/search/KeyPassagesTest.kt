package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicGuide
import com.application.bibleapp.server.ai.TopicGuides
import com.application.bibleapp.server.ai.TopicRouter
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Search's key passages (#320): which guides' passages a query vector gets, with no embedding of its own. */
class KeyPassagesTest {

    private fun guide(id: String, vararg passages: String, alone: Boolean = false) =
        TopicGuide(id, id, listOf("$id phrase"), listOf("A point."), passages.map { it to "note" }, alone)

    private val cross = guide("cross", "1CO 15:3-8", "ROM 5:8")
    private val jesus = guide("jesus", "JHN 1:1", "1CO 15:3-8")
    private val grief = guide("grief", "JHN 11:35", "PSA 34:18")
    private val sin = guide("repeated-sin", "1JN 1:9", "ROM 6:1-2")
    private val crisis = guide("crisis", "PSA 34:18", "MAT 11:28", alone = true)

    /** cross and jesus point almost the same way (0.99 apart); grief another way; sin and crisis a third. */
    private val keyPassages = KeyPassages(
        TopicRouter(
            listOf(
                cross to floatArrayOf(1f, 0f, 0f, 0f),
                jesus to floatArrayOf(0.99f, 0.141f, 0f, 0f),
                grief to floatArrayOf(0f, 0f, 1f, 0f),
                sin to floatArrayOf(0f, 0f, 0f, 1f),
                crisis to floatArrayOf(0f, 0f, 0.199f, 0.98f)
            )
        )
    )

    @Test
    fun aMatchingQueryGetsItsGuidesPassagesInOrder() {
        assertEquals(listOf("JHN 11:35", "PSA 34:18"), keyPassages.forQuery(floatArrayOf(0f, 0.1f, 3f, 0f)))
    }

    @Test
    fun aCloseSecondGuideAddsItsPassagesOnce() {
        assertEquals(listOf("1CO 15:3-8", "ROM 5:8", "JHN 1:1"), keyPassages.forQuery(floatArrayOf(5f, 0f, 0f, 0f)))
    }

    @Test
    fun aCrisisGuideAmongThePickedShowsAlone() {
        // repeated-sin first (1.0), crisis within 0.03 (0.98): only the crisis guide's passages.
        assertEquals(listOf("PSA 34:18", "MAT 11:28"), keyPassages.forQuery(floatArrayOf(0f, 0f, 0f, 1f)))
    }

    @Test
    fun onlyTheCrisisGuideIsMarkedCrisis() {
        // #324: the app shows the help card for this one.
        assertEquals(KeyPassages.Match(listOf("PSA 34:18", "MAT 11:28"), crisis = true, closestAsk = 1.0), keyPassages.match(floatArrayOf(0f, 0f, 0f, 1f)))
        assertFalse(keyPassages.match(floatArrayOf(0f, 0.1f, 3f, 0f)).crisis)
        val none = keyPassages.match(floatArrayOf(0f, 1f, 0f, 0f))
        assertEquals(emptyList(), none.passages)
        assertFalse(none.crisis)
    }

    @Test
    fun theClosestPhraseIsReportedEvenWhenNoGuideMatches() {
        // #401: how much a query sounds like a question for the Bible Helper. jesus's phrase is
        // 0.141 along this axis; nothing reaches the 0.70 to be matched.
        val match = keyPassages.match(floatArrayOf(0f, 1f, 0f, 0f))
        assertEquals(emptyList(), match.passages)
        assertEquals(0.141, match.closestAsk!!, 0.001)
    }

    @Test
    fun theBestGuidesPassagesAreKeptApartButNeverTheCrisisGuides() {
        // #592: a second guide's passages are shown, but the verses are ranked by the best one's.
        assertEquals(listOf("1CO 15:3-8", "ROM 5:8"), keyPassages.match(floatArrayOf(5f, 0f, 0f, 0f)).bestGuidePassages)
        assertEquals(emptyList(), keyPassages.match(floatArrayOf(0f, 0f, 0f, 1f)).bestGuidePassages)
    }

    @Test
    fun belowTheThresholdThereAreNone() {
        // 0.60 to cross, 0.53 to grief, 0.51 to jesus: near, but none at 0.70.
        assertEquals(emptyList(), keyPassages.forQuery(floatArrayOf(0.6f, -0.6f, 0.53f, 0f)))
        assertEquals(emptyList(), keyPassages.forQuery(floatArrayOf(0f, 1f, 0f, 0f)))
    }

    @Test
    fun theRealGuidesMatchTheirOwnPhrases() = runBlocking {
        val fake = FakeEmbeddingProvider(maxBatch = 32, dimensions = 1024)
        val keyPassages = KeyPassages(TopicRouter.embedding(TopicGuides.load(), fake))
        val salvation = TopicGuides.load().single { it.id == "salvation" }
        assertEquals(salvation.passages.map { it.first }, keyPassages.forQuery(fake.vector("How can I be saved?")))
    }
}
