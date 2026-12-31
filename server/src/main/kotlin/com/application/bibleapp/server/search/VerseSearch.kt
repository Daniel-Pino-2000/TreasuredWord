package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.QuotaExhausted
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import kotlinx.coroutines.Dispatchers
import org.slf4j.LoggerFactory
import java.sql.Connection
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** One verse a search found, best first. [score] is its reciprocal-rank-fusion score: higher is closer. */
data class VerseHit(val book: Int, val chapter: Int, val verse: Int, val score: Double)

/**
 * What a search found: the ranked [verses], a matching topic guide's [keyPassages] (#320), if any,
 * [crisis] when that guide is the crisis guide (#324), and [suggestAsk] when the query reads like a
 * request for help rather than a look-up, so the app offers the Bible Helper (#401). A [crisis] has
 * no [verses], only the guide's passages of comfort (#643). Nothing at all for
 * [Nonsense] (#653).
 */
data class SearchFound(
    val verses: List<VerseHit>,
    val keyPassages: List<String> = emptyList(),
    val crisis: Boolean = false,
    val suggestAsk: Boolean = false
)

/**
 * [rankVerses]'s hits, and how close the query's nearest Nave's entry (null with no index loaded)
 * and nearest verse are (cosine).
 */
class Ranked(val hits: List<VerseHit>, val closestTopic: Double?, val closestVerse: Double? = null)

/**
 * Search by meaning (#287, phase 3), ranked the way phase 1's evaluation chose: the query's
 * vector against every verse's bge-m3 vector of the BSB, and Postgres full-text search on the
 * BSB text, fused by reciprocal rank (k = 60). The vectors find verses *about* the idea in other
 * words; the keywords lift the verse with the exact word that the vectors may rank 50th.
 *
 * A third list comes from Nave's Topical Bible (#394, migration V11): when the query is close to
 * one of its entries ("Envy", "Jonah: Swallowed by a great fish"), that entry's verses, the ones
 * Nave's says teach the topic, join the fusion. The vectors find verses that *sound like* a query;
 * this list brings the ones that are *about* it. While V11's tables are empty it adds nothing.
 *
 * A life situation that matches a topic guide ("my mother died") is ranked by [GuideSteering]
 * instead (#592): there the shared words mislead.
 *
 * One Bible word in another language ("foi") is searched as its English word ([BibleWords], #671).
 *
 * One embedding call per search (~0.01 neurons), then one query (two when steered). Only references come back; the
 * app shows each verse in the reader's own translation. The query is never logged
 * ([WorkersAiEmbeddingProvider] logs only status, time and neurons).
 *
 * [dailyCap] protects the Bible Helper's share of the free 10,000 neurons a day: past it, every
 * search (and the Bible Helper's topic guide matching, [embedQuery]) answers [QuotaExhausted]
 * until 00:00 UTC. It's counted in memory, so a restart (Render's
 * sleep) starts it again; that only makes it looser, never stricter.
 *
 * [keyPassages] matches the same query vector to the topic guides (#320), for no extra neurons;
 * null leaves them out.
 */
class VerseSearch(
    private val provider: EmbeddingProvider,
    private val translation: String = TRANSLATION,
    private val clock: Clock = Clock.systemUTC(),
    private val dailyCap: Int = DAILY_CAP,
    private val keyPassages: KeyPassages? = null,
    /** topic_entries.source for the topical list (#394); tests use rows of their own. */
    private val topicSource: String = TOPIC_SOURCE
) {
    private val day = AtomicReference(LocalDate.now(clock))
    private val searchesToday = AtomicInteger(0)
    private val steering = GuideSteering(provider.model, translation)

    /** @throws com.application.bibleapp.server.ai.AiProviderException when the query can't be embedded. */
    suspend fun search(typed: String, limit: Int = RESULTS): SearchFound {
        // "foi" is searched as "faith": one word in another language is too little for the vectors (#671).
        val query = BibleWords.english(typed) ?: typed
        val vector = embedQuery(query)
        val started = System.nanoTime()
        // Not logged, not even as a count: which guide matched would hint at what was asked.
        val match = keyPassagesFor(vector)
        // The verses closest to "I want to die" are the ones about wanting to die (Job 7:15): someone
        // in danger gets the help card and the guide's passages of comfort, and nothing else (#643).
        if (match.crisis) return SearchFound(emptyList(), match.passages, crisis = true)
        // "asdfgh": the app says it found nothing, instead of 20 lists of names (#653). After the crisis
        // check on purpose, so it can never hide the help card.
        if (match.passages.isEmpty() && Nonsense.matches(query)) return SearchFound(emptyList())
        val (ranked, hits) = newSuspendedTransaction(Dispatchers.IO) {
            val connection = TransactionManager.current().connection.connection as Connection
            val ranked = rank(connection, provider.model, translation, vector, query, limit, topicSource)
            ranked to steering.apply(connection, vector, query, match, ranked, limit)
        }
        log.info("Search: ${hits.size} results in ${(System.nanoTime() - started) / 1_000_000} ms")
        return SearchFound(hits, match.passages, match.crisis, suggestAsk(match, ranked.closestTopic))
    }

    /**
     * Offer the Bible Helper (#401) when the query is closer to what people ask it (the topic
     * guides' "Asks" phrases) than to what people look up (Nave's entry labels). On the held-out
     * set (docs/semantic_search_eval_heldout.md) that's 34 of 40 everyday sentences, all 9 in
     * other languages, and 4 of 65 look-ups (laziness, caring for the poor: topics the Bible Helper
     * answers well too). Never with the crisis card, which comes first and says more; never without
     * both sides to compare.
     */
    private fun suggestAsk(match: KeyPassages.Match, closestTopic: Double?): Boolean = suggestsAsk(match, closestTopic)

    /** Key passages never cost the search itself: if matching fails, the verses still come back. */
    private fun keyPassagesFor(vector: FloatArray): KeyPassages.Match = try {
        keyPassages?.match(vector) ?: KeyPassages.Match.NONE
    } catch (e: Exception) {
        log.warn("Key passages failed: {}", e::class.simpleName)
        KeyPassages.Match.NONE
    }

    /**
     * [text]'s vector, counted against [dailyCap] like a search: also how the Bible Helper matches
     * a question to its topic guides (#319), so both share one cap on embeddings.
     *
     * @throws com.application.bibleapp.server.ai.AiProviderException when it can't be embedded,
     *   or [QuotaExhausted] past the cap.
     */
    suspend fun embedQuery(text: String): FloatArray {
        countSearch()
        return provider.embed(listOf(text), EmbeddingKind.QUERY).vectors.single()
    }

    private fun countSearch() {
        val today = LocalDate.now(clock)
        val seen = day.get()
        if (today != seen && day.compareAndSet(seen, today)) searchesToday.set(0)
        if (searchesToday.incrementAndGet() > dailyCap) throw QuotaExhausted("Today's $dailyCap searches are used up")
    }

    companion object {
        private val log = LoggerFactory.getLogger(VerseSearch::class.java)

        /** The model the stored vectors were made with (`verse_embeddings.model`, phase 1's choice). */
        const val MODEL = "@cf/baai/bge-m3"
        /** The translation the vectors and text are of: the public-domain BSB. */
        const val TRANSLATION = "bsb"
        const val RESULTS = 20
        private const val CANDIDATES = 200
        internal const val RRF_K = 60
        /** Which topical index the third list reads (topic_entries.source). */
        const val TOPIC_SOURCE = "naves"
        /**
         * A Nave's entry joins at cosine similarity 0.65 or more (pgvector distance 0.35 or less),
         * up to [TOPIC_ENTRIES] of them. The held-out set measured 0.55 and 0.60 a query or two
         * higher, but their weak matches put off-topic verses on the page ("I hate the way I look"
         * matched "Spitting: In the face"); 0.65 keeps nearly all the gain without them (#394).
         */
        private const val TOPIC_MAX_DISTANCE = 0.35
        private const val TOPIC_ENTRIES = 3
        /**
         * How much closer to a guide phrase than to a Nave's entry a query must be for the Bible
         * Helper card (#401). At −0.02, 38 of 40 everyday sentences, but stories start to get it
         * ("Jesus turns water into wine"); at +0.05, only 24 of 40.
         */
        const val ASK_MARGIN = 0.0

        /** The Bible Helper card's rule (#401), shared with `semanticSearchEvalDb`'s end-to-end score. */
        fun suggestsAsk(match: KeyPassages.Match, closestTopic: Double?): Boolean =
            !match.crisis && match.closestAsk != null && closestTopic != null && match.closestAsk - closestTopic > ASK_MARGIN
        /**
         * The keywords list's BM25 (#399), the ranking the evaluation chose it with (`KeywordIndex`):
         * a rare word counts for more than a common one, and a long verse doesn't win just by having
         * more words. Postgres's own `ts_rank` does neither, and found 4 everyday sentences of 40
         * where BM25 found 9.
         */
        private const val BM25_K1 = 1.2
        private const val BM25_B = 0.75
        /**
         * How much of the query the Bible's words must cover, each counted by how rare it is (BM25's
         * weight), for the keywords list to join. "The prodigal son" is about the word the BSB doesn't
         * have, and by "son" alone the list was the family trees of Luke 3 and 1 Chronicles (#653).
         * Below this the list's place goes to the topical one, which then counts twice. A third was
         * measured to lose no query; at 0.4 results start to come lower.
         */
        private const val MIN_WORD_COVERAGE = 0.34
        /** ~0.01 neurons each, so 20,000 searches are ~200 of the 10,000 a day. */
        const val DAILY_CAP = 20_000

        /**
         * All three rankings in one round trip (Neon is a few hundred ms away). Each list keeps its
         * best [CANDIDATES]; a verse past that in every list would score under 3/(60 + 200), well
         * below the 20th result. The keywords list ORs the query's words (stemmed by Postgres's
         * English dictionary, common words dropped), so a long question still matches verses with
         * some of its words; a query in another language gives it no words and leaves the ranking to
         * the vectors ([QueryLanguage], #635). It orders them by BM25 ([BM25_K1], [BM25_B]; #399), with each word's verse
         * count and the translation's size computed once per query (MATERIALIZED: inlined, Postgres
         * re-ran the count for every matching row, 17 s for a long KJV phrase). The topical list ranks the matching entries' verses by their own closeness to
         * the query, as the evaluation measured (`NAVES_PREFIX` variants in `search/eval`),
         * and count twice when the Bible lacks the words that matter ([MIN_WORD_COVERAGE], #653).
         */
        fun rankVerses(
            connection: Connection,
            model: String,
            translation: String,
            vector: FloatArray,
            query: String,
            limit: Int,
            topicSource: String = TOPIC_SOURCE
        ): List<VerseHit> = rank(connection, model, translation, vector, query, limit, topicSource).hits

        /**
         * [rankVerses], plus how close the nearest Nave's entry (#401) and the nearest verse (#592) are,
         * which the same query already finds: the Bible Helper card and [GuideSteering] need them,
         * at no extra cost.
         */
        fun rank(
            connection: Connection,
            model: String,
            translation: String,
            vector: FloatArray,
            query: String,
            limit: Int,
            topicSource: String = TOPIC_SOURCE
        ): Ranked =
            connection.prepareStatement(
                """
                WITH by_meaning AS (
                    SELECT book, chapter, verse, distance, row_number() OVER (ORDER BY distance) AS rank
                    FROM (
                        SELECT book, chapter, verse, embedding <=> ?::halfvec AS distance
                        FROM verse_embeddings WHERE model = ? AND translation = ?
                        ORDER BY distance LIMIT $CANDIDATES
                    ) nearest
                ),
                query_words AS (
                    SELECT DISTINCT word FROM unnest(tsvector_to_array(to_tsvector('english', ?))) AS word
                ),
                words AS (
                    SELECT to_tsquery('simple', string_agg(quote_literal(word), ' | ')) AS query FROM query_words
                ),
                stats AS MATERIALIZED (
                    SELECT count(*)::float8 AS verses, avg(length(words))::float8 AS average_length
                    FROM search_verses WHERE translation = ?
                ),
                word_counts AS MATERIALIZED (
                    SELECT q.word, (
                        SELECT count(*) FROM search_verses s
                        WHERE s.translation = ? AND s.words @@ to_tsquery('simple', quote_literal(q.word))
                    )::float8 AS verses
                    FROM query_words q
                ),
                coverage AS MATERIALIZED (
                    SELECT COALESCE(SUM(weight) FILTER (WHERE verses > 0) / SUM(weight), 0) >= $MIN_WORD_COVERAGE AS enough,
                           count(*) > 0 AS any_query_word
                    FROM (
                        SELECT c.verses, ln(1 + (st.verses - c.verses + 0.5) / (c.verses + 0.5)) AS weight
                        FROM word_counts c CROSS JOIN stats st
                    ) weighted
                ),
                by_words AS (
                    SELECT book, chapter, verse, row_number() OVER (ORDER BY relevance DESC, book, chapter, verse) AS rank
                    FROM (
                        SELECT s.book, s.chapter, s.verse,
                               SUM(
                                   ln(1 + (st.verses - c.verses + 0.5) / (c.verses + 0.5))
                                   * cardinality(t.positions) * ($BM25_K1 + 1)
                                   / (cardinality(t.positions) + $BM25_K1 * (1 - $BM25_B + $BM25_B * length(s.words) / st.average_length))
                               ) AS relevance
                        FROM search_verses s
                        CROSS JOIN words w
                        CROSS JOIN stats st
                        CROSS JOIN LATERAL unnest(s.words) AS t(lexeme, positions, weights)
                        JOIN word_counts c ON c.word = t.lexeme
                        WHERE w.query IS NOT NULL AND (SELECT enough FROM coverage) AND s.translation = ? AND s.words @@ w.query
                        GROUP BY s.book, s.chapter, s.verse
                        ORDER BY relevance DESC, s.book, s.chapter, s.verse LIMIT $CANDIDATES
                    ) matching
                ),
                nearest_entries AS (
                    SELECT id, embedding <=> ?::halfvec AS distance
                    FROM topic_entries WHERE source = ? AND model = ?
                    ORDER BY distance LIMIT $TOPIC_ENTRIES
                ),
                topics AS (
                    SELECT id FROM nearest_entries WHERE distance <= $TOPIC_MAX_DISTANCE
                ),
                by_topic AS (
                    SELECT book, chapter, verse, row_number() OVER (ORDER BY distance, book, chapter, verse) AS rank
                    FROM (
                        SELECT e.book, e.chapter, e.verse, e.embedding <=> ?::halfvec AS distance
                        FROM (
                            SELECT DISTINCT v.book, v.chapter, v.verse
                            FROM topic_entry_verses v JOIN topics t ON t.id = v.id
                            WHERE v.source = ?
                        ) named
                        JOIN verse_embeddings e
                          ON e.model = ? AND e.translation = ?
                         AND e.book = named.book AND e.chapter = named.chapter AND e.verse = named.verse
                        ORDER BY distance, e.book, e.chapter, e.verse LIMIT $CANDIDATES
                    ) closest
                )
                SELECT book, chapter, verse, SUM(weight / ($RRF_K + rank)) AS score,
                       (SELECT min(distance) FROM nearest_entries) AS topic_distance,
                       (SELECT min(distance) FROM by_meaning) AS verse_distance
                FROM (
                    SELECT book, chapter, verse, rank, 1.0 AS weight FROM by_meaning
                    UNION ALL SELECT book, chapter, verse, rank, 1.0 FROM by_words
                    UNION ALL SELECT book, chapter, verse, rank,
                                     (SELECT CASE WHEN any_query_word AND NOT enough THEN 2.0 ELSE 1.0 END FROM coverage)
                              FROM by_topic
                ) ranked
                GROUP BY book, chapter, verse
                ORDER BY score DESC, book, chapter, verse
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                val literal = VerseSearchLoader.vectorLiteral(vector)
                statement.setString(1, literal)
                statement.setString(2, model)
                statement.setString(3, translation)
                // No words, no keywords list: another language's match English verses only by accident (#635).
                statement.setString(4, if (QueryLanguage.mayBeEnglish(query)) query else "")
                // stats, word_counts, by_words
                statement.setString(5, translation)
                statement.setString(6, translation)
                statement.setString(7, translation)
                // topics, then by_topic: its distance comes before its inner source filter.
                statement.setString(8, literal)
                statement.setString(9, topicSource)
                statement.setString(10, model)
                statement.setString(11, literal)
                statement.setString(12, topicSource)
                statement.setString(13, model)
                statement.setString(14, translation)
                statement.setInt(15, limit)
                statement.executeQuery().use { rows ->
                    var topicDistance: Double? = null
                    var verseDistance: Double? = null
                    val hits = buildList {
                        while (rows.next()) {
                            add(VerseHit(rows.getInt(1), rows.getInt(2), rows.getInt(3), rows.getDouble(4)))
                            topicDistance = rows.getDouble(5).takeUnless { rows.wasNull() }
                            verseDistance = rows.getDouble(6).takeUnless { rows.wasNull() }
                        }
                    }
                    // pgvector's cosine distance is 1 − similarity.
                    Ranked(hits, topicDistance?.let { 1.0 - it }, verseDistance?.let { 1.0 - it })
                }
            }
    }
}
