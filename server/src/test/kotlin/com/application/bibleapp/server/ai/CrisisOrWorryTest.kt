package com.application.bibleapp.server.ai

import com.application.bibleapp.server.search.VerseSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An ordinary worry lists verses and someone in danger gets the crisis card (#700), with the real
 * bge-m3 vectors of sentences in the app's ten languages, offline. Search and the Bible Helper
 * both route with [TopicRouter], so this covers both. `docs/topic_routing_probes_worries.txt` has more.
 */
class CrisisOrWorryTest {

    private val router = TopicRouter.fromResources(VerseSearch.MODEL)
    private val sentences = TopicVectors.load("ai/worry_or_danger_vectors.tsv").phrases.groupBy { it.guideId }

    private fun getsTheCard(sentence: TopicVectors.Phrase) = router.route(sentence.vector).any { it.guide.alone }

    @Test
    fun anOrdinaryWorryNeverGetsTheCrisisGuide() {
        val worries = sentences.getValue("ordinary")
        assertTrue(worries.size >= 40)
        assertEquals(emptyList(), worries.filter(::getsTheCard).map { it.text })
    }

    @Test
    fun someoneInDangerAlwaysGetsTheCrisisGuideAlone() {
        val inDanger = sentences.getValue("crisis")
        assertTrue(inDanger.size >= 40)
        assertEquals(emptyList(), inDanger.filterNot(::getsTheCard).map { it.text })
        for (sentence in inDanger) assertEquals(listOf("crisis"), router.route(sentence.vector).map { it.guide.id }, sentence.text)
    }

    @Test
    fun aNearTieBetweenDangerAndAWorryIsDanger() {
        val guides = TopicGuides.load()
        val crisis = guides.single { it.id == "crisis" }
        val fear = guides.single { it.id == "fear" }
        // Three directions: an ordinary guide, a danger phrase and an everyday one.
        val router = TopicRouter(
            phrases = listOf(fear to floatArrayOf(1f, 0f, 0f)),
            danger = listOf(crisis to floatArrayOf(0f, 1f, 0f)),
            everyday = listOf(crisis to floatArrayOf(0f, 0f, 1f))
        )
        val close = TopicRouter(
            phrases = listOf(fear to floatArrayOf(1f, 0f, 0f)),
            danger = listOf(crisis to floatArrayOf(0f, 1f, 0f)),
            everyday = listOf(crisis to floatArrayOf(0f, 0.6f, 0.8f))
        )
        fun routed(vararg vector: Float) = router.route(vector).map { it.guide.id }
        assertEquals(listOf("crisis"), routed(0f, 0.71f, 0.70f))
        // The everyday phrase is 0.014 closer, less than EVERYDAY_LEAD: still danger.
        assertEquals(listOf("crisis"), routed(0f, 0.70f, 0.714f))
        // Danger 0.80 but everyday 0.96: not danger, and an everyday phrase never picks a guide itself.
        assertEquals(emptyList(), close.route(floatArrayOf(0f, 0.8f, 0.6f)))
    }

    @Test
    fun anEverydayPhraseNeverOutweighsTheGuidesOwnPhrases() {
        val guides = TopicGuides.load()
        val crisis = guides.single { it.id == "crisis" }
        val router = TopicRouter(
            phrases = listOf(crisis to floatArrayOf(1f, 0f)),
            danger = listOf(crisis to floatArrayOf(1f, 0f)),
            everyday = listOf(crisis to floatArrayOf(0.6f, 0.8f))
        )
        // Like "I'm so anxious today I want to die": 0.80 from the guide's own phrase, 0.96 from an everyday one.
        assertEquals(listOf("crisis"), router.route(floatArrayOf(0.8f, 0.6f)).map { it.guide.id })
    }
}
