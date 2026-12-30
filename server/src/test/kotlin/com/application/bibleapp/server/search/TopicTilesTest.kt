package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicGuide
import com.application.bibleapp.server.ai.TopicGuides
import com.application.bibleapp.server.ai.TopicRouter
import com.application.bibleapp.server.ai.TopicVectors
import com.application.bibleapp.server.search.eval.SearchEvalQueries
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The topic tiles' searches and their guides (#647). Offline: the vectors are in the resources. */
class TopicTilesTest {

    private val tiles = TopicTiles.fromResources(VerseSearch.MODEL)
    private val file = TopicVectors.load(TopicTiles.PATH)
    private val keyPassages = KeyPassages(TopicRouter.fromResources(VerseSearch.MODEL), tiles)

    @Test
    fun everyTileSearchHasItsVectorAndGuide() {
        val queries = SearchEvalQueries.parse(File("../docs/semantic_search_eval_tiles.md").readText())
        val wanted = queries.map { TopicTiles.GUIDES.getValue(it.group) to it.query }
        assertEquals(wanted, file.phrases.map { it.guideId to it.text }, "run ./gradlew :server:tileVectors and commit ${TopicTiles.PATH}")
    }

    @Test
    fun everyTileGetsItsOwnGuidesPassagesAndIsNeverACrisis() {
        val guides = TopicGuides.load().associateBy { it.id }
        for (search in file.phrases) {
            val match = keyPassages.match(search.vector)
            val passages = guides.getValue(search.guideId).passages.map { it.first }
            assertTrue(match.tile, search.text)
            assertFalse(match.crisis, search.text)
            assertEquals(passages, match.passages, search.text)
            assertEquals(passages, match.bestGuidePassages, search.text)
        }
    }

    @Test
    fun onlyNearlyTheSameSearchCounts() {
        val hope = TopicGuide("waiting", "Waiting", listOf("x"), listOf("A point."), listOf("PSA 27:14" to "note"))
        val tiles = TopicTiles(listOf(hope to floatArrayOf(1f, 0f)))
        assertEquals("waiting", tiles.match(floatArrayOf(4f, 1f))?.first?.id) // 0.97
        assertNull(tiles.match(floatArrayOf(2f, 1f))) // 0.89
    }

    @Test
    fun theCrisisGuideComesBeforeASearchThatOnlyResemblesATile() {
        val crisis = TopicGuide("crisis", "Crisis", listOf("x"), listOf("A point."), listOf("PSA 46:1" to "note"), alone = true)
        val hope = crisis.copy(id = "waiting", passages = listOf("PSA 27:14" to "note"), alone = false)
        val tile = floatArrayOf(1f, 0f)
        val keyPassages = KeyPassages(TopicRouter(listOf(crisis to TopicRouter.normalized(floatArrayOf(4f, 3f)))), TopicTiles(listOf(hope to tile)))

        val match = keyPassages.match(floatArrayOf(4f, 1f)) // 0.97 to the tile, 0.92 to the crisis guide
        assertTrue(match.crisis)
        assertFalse(match.tile)
        assertEquals(listOf("PSA 46:1"), match.passages)
        assertFalse(keyPassages.match(tile).crisis, "the app's own button")
    }
}
