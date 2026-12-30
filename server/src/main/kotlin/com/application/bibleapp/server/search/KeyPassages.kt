package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicRouter

/**
 * Search's "Key passages" (#320): when a query matches a hand-checked topic guide
 * (`resources/ai/topics.md`, the Bible Helper's guides, #319), the guide's passages, shown above
 * the verses search ranks. Search finds verses that *sound like* a query, which for a life
 * situation means laments; a guide's passages are the ones that answer it. The audit's pilot
 * (`docs/ai_quality_audit.md`) found an expected verse in the top 10 for 41 of 43 queries this way,
 * against 27 with search alone, and routed all 18 queries in nine other languages right.
 *
 * Matching is arithmetic on the query vector search already has, against the phrase vectors
 * stored in the server's resources ([TopicRouter.fromResources]): no extra neurons, nothing in
 * Neon. The Bible Helper's rule exactly ([TopicRouter.route]): the best guide at 0.70 or above and
 * a close second, or a crisis guide by itself. Before that rule, a search that is one of the app's
 * topic [tiles] gets that tile's guide alone (#647).
 */
class KeyPassages(private val router: TopicRouter, private val tiles: TopicTiles? = null) {

    /**
     * What a query matched: the guides' [passages] as USFM references ("MAT 11:28-30", "PSA 73"),
     * and [crisis] when the guide is an `Alone` one (the crisis guide), so the app shows its help
     * card above them, as the Bible Helper does (#324). [closestAsk] is the query's closeness to
     * the nearest "Asks" phrase of any guide, matched or not: how much it sounds like something
     * people ask the Bible Helper (#401). [bestGuidePassages] are the best guide's alone, never the
     * crisis guide's: what a life situation's verses are ranked by ([GuideSteering], #592).
     * [tile]: the query is a topic tile's search, so its guide is certain (#647).
     */
    data class Match(
        val passages: List<String>,
        val crisis: Boolean,
        val closestAsk: Double? = null,
        val bestGuidePassages: List<String> = emptyList(),
        val tile: Boolean = false
    ) {
        companion object {
            val NONE = Match(emptyList(), crisis = false)
        }
    }

    fun match(queryVector: FloatArray): Match {
        val scored = router.scoresFor(queryVector)
        val routed = router.pick(scored)
        val crisis = routed.any { it.guide.alone }
        // The crisis guide comes before a search that only resembles a tile's; see [TopicTiles.OWN_WORDS].
        tiles?.match(queryVector)?.takeIf { (_, score) -> !crisis || score >= TopicTiles.OWN_WORDS }?.let { (guide, score) ->
            val passages = guide.passages.map { it.first }
            return Match(passages, crisis = false, maxOf(score, scored.firstOrNull()?.score ?: 0.0), passages, tile = true)
        }
        return Match(
            passages = routed.flatMap { it.guide.passages.map { passage -> passage.first } }.distinct(),
            // pick() sends an alone guide by itself, so any() is that one guide.
            crisis = crisis,
            closestAsk = scored.firstOrNull()?.score,
            bestGuidePassages = routed.firstOrNull()?.guide?.takeUnless { it.alone }?.passages.orEmpty().map { it.first }
        )
    }

    /** The matching guides' passages, or none. */
    fun forQuery(queryVector: FloatArray): List<String> = match(queryVector).passages
}
