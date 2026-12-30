package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicGuide
import com.application.bibleapp.server.ai.TopicGuides
import com.application.bibleapp.server.ai.TopicRouter
import com.application.bibleapp.server.ai.TopicVectors

/**
 * The app's topic tiles ("When I'm anxious", "Feeling alone"…) on By meaning's first screen, and the
 * topic guide each one's search belongs to (#647). They're the searches people run most, and they're
 * two or three words long, where matching by meaning is weakest: Swahili "I need hope" was closest
 * to the divorce guide, and Portuguese "I need strength" matched none and listed tent frames.
 *
 * They aren't "Asks" phrases of the guides on purpose: there, from 0.70, "I need hope" would pull in
 * every "I need…" (#635 saw it with "I am…"). Here a search must say nearly the same thing
 * ([SAME_SEARCH]), so nothing else moves, and the Bible Helper's own matching doesn't change.
 *
 * The vectors are made from the evaluation's cache by `./gradlew :server:tileVectors`;
 * `docs/semantic_search_eval_tiles.md` holds the searches, and a test keeps it equal to the app's strings.
 */
class TopicTiles(private val searches: List<Pair<TopicGuide, FloatArray>>) {

    /** The guide of the tile whose search [queryVector] nearly is, or null. */
    fun match(queryVector: FloatArray): Pair<TopicGuide, Double>? {
        val query = TopicRouter.normalized(queryVector)
        return searches.map { (guide, vector) -> guide to TopicRouter.dot(vector, query) }
            .maxByOrNull { it.second }
            ?.takeIf { it.second >= SAME_SEARCH }
    }

    companion object {
        const val PATH = "ai/tile_vectors.tsv"

        /**
         * "I'm anxious" and "I feel lonely" are about this close to their tile; two tiles of different
         * topics are 0.84 apart at most, and "I feel afraid" is 0.92 from "I feel anxious".
         */
        const val SAME_SEARCH = 0.94

        /**
         * A tile's search word for word. Only this close does a tile come before the crisis guide: the
         * Korean "When I'm anxious" tile ("너무 불안해요") scores 0.76 on it, so tapping the app's own
         * button opened the crisis card. Anything a person words differently still goes to the card (#643).
         */
        const val OWN_WORDS = 0.99

        /**
         * By the tile's topic, as in the queries file's ids. Hope takes the guide on waiting for God,
         * whose passages are the Bible's words on hope (LAM 3:25-26, ISA 40:31), not the one on depression.
         */
        val GUIDES = mapOf(
            "ANXIOUS" to "anxiety",
            "ALONE" to "loneliness",
            "FORGIVENESS" to "repeated-sin",
            "HOPE" to "waiting",
            "GRIEF" to "grief",
            "STRENGTH" to "rest"
        )

        fun fromResources(model: String): TopicTiles {
            val file = TopicVectors.load(PATH)
            require(file.model == model) { "$PATH holds ${file.model} vectors, not $model" }
            val guides = TopicGuides.load().associateBy { it.id }
            return TopicTiles(file.phrases.map { guides.getValue(it.guideId) to TopicRouter.normalized(it.vector) })
        }
    }
}
