package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.UsfmBookCodes
import java.sql.Connection
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

/**
 * Ranks a life situation's verses by what its topic guide says about it (#592). "I lost someone I
 * loved" has no verse that says it, so the ordinary ranking filled the page with verses that share
 * its words: lost sheep, lost love, and for "my mother died" the command to honor parents. The
 * matched guide already knows the subject, so its passages' average vector is added to the
 * query's, and verses are ranked by closeness to both; the keyword and Nave's lists, where the
 * misleading words came from, are left out.
 *
 * It costs no neurons: the passages' vectors are already in verse_embeddings. They never change
 * while the server runs, so each guide's average is read once ([centres]) and the search needs one
 * more short query, only when it's steered.
 */
class GuideSteering(private val model: String, private val translation: String) {
    /** By a guide's passages: their average vector, length 1. */
    private val centres = ConcurrentHashMap<List<String>, FloatArray>()

    /** [ranked]'s hits, or the steered ones when [steers] says so and the guide's verses are loaded. */
    fun apply(connection: Connection, vector: FloatArray, query: String, match: KeyPassages.Match, ranked: Ranked, limit: Int): List<VerseHit> {
        if (!steers(query, match, ranked)) return ranked.hits
        val centre = centres[match.bestGuidePassages]
            ?: centre(connection, match.bestGuidePassages)?.also { centres[match.bestGuidePassages] = it }
            ?: return ranked.hits
        return nearest(connection, blend(vector, centre), limit)
    }

    private fun centre(connection: Connection, passages: List<String>): FloatArray? {
        val ranges = passages.mapNotNull(::range)
        if (ranges.isEmpty()) return null
        val where = ranges.joinToString(" OR ") { "(book = ? AND chapter = ? AND verse BETWEEN ? AND ?)" }
        connection.prepareStatement(
            "SELECT avg(embedding)::text FROM verse_embeddings WHERE model = ? AND translation = ? AND ($where)"
        ).use { statement ->
            statement.setString(1, model)
            statement.setString(2, translation)
            ranges.flatten().forEachIndexed { i, number -> statement.setInt(i + 3, number) }
            statement.executeQuery().use { rows ->
                val text = if (rows.next()) rows.getString(1) else null
                return text?.trim('[', ']')?.split(',')?.map { it.toFloat() }?.toFloatArray()?.let(::normalized)
            }
        }
    }

    private fun nearest(connection: Connection, vector: FloatArray, limit: Int): List<VerseHit> =
        connection.prepareStatement(
            """
            SELECT book, chapter, verse FROM verse_embeddings WHERE model = ? AND translation = ?
            ORDER BY embedding <=> ?::halfvec, book, chapter, verse LIMIT ?
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, model)
            statement.setString(2, translation)
            statement.setString(3, VerseSearchLoader.vectorLiteral(vector))
            statement.setInt(4, limit)
            statement.executeQuery().use { rows ->
                buildList {
                    // The score only orders the results; a one-list fusion's keeps its usual scale.
                    while (rows.next()) add(VerseHit(rows.getInt(1), rows.getInt(2), rows.getInt(3), 1.0 / (VerseSearch.RRF_K + size + 1)))
                }
            }
        }

    companion object {
        /**
         * How much the guide counts against the query's own words. At 1.0 a few verses about
         * something else stay; from 2.0 every query on a guide gets nearly the same page.
         */
        const val GUIDE_WEIGHT = 1.5f
        /** One or two [words] ("grief", "comfort", "resisting temptation") are a look-up: verses with them should win. */
        const val MIN_WORDS = 3
        /**
         * When a verse is this close, the Bible already says nearly what was typed ("honor your
         * father and mother", "I'm afraid of dying"), and the ordinary ranking finds it. Unless the
         * guide is clearly closer still: see [GUIDE_LEAD].
         */
        const val CLOSE_VERSE = 0.70
        /**
         * With a verse that close, the guide still ranks when its nearest phrase is closer than the
         * verse by this much (#647). A short sentence about a feeling is near some verse whatever it
         * says: "I feel anxious" and Job 20:2 share little more than their shape.
         */
        const val GUIDE_LEAD = 0.15

        private val passagePattern = Regex("""^([1-3]?[A-Z]{2,3}) (\d+)(?::(\d+)(?:-(\d+))?)?$""")
        private val han = Regex("""\p{IsHan}""")

        /**
         * Whether [query] is a life situation the matched guide should rank; never the crisis guide's.
         * A topic tile's search always is, even in two words ("Necesito fuerzas", #647).
         */
        fun steers(query: String, match: KeyPassages.Match, ranked: Ranked): Boolean =
            match.bestGuidePassages.isNotEmpty() &&
                VerseSearch.suggestsAsk(match, ranked.closestTopic) &&
                (match.tile || (words(query) >= MIN_WORDS && !aVerseSaysIt(match, ranked)))

        private fun aVerseSaysIt(match: KeyPassages.Match, ranked: Ranked): Boolean {
            val verse = ranked.closestVerse ?: return true
            return verse >= CLOSE_VERSE && (match.closestAsk ?: 0.0) - verse < GUIDE_LEAD
        }

        /**
         * How many words [query] would be in English, roughly. Words by spaces; Chinese has none, so
         * about two characters count as one. A Korean or Swahili verb that is a whole clause by itself
         * counts as two (#640): "어머니가 돌아가셨어요" and "Mama amekufa" are "my mother died", but two
         * words, so they were ranked as a look-up. Nouns count as one, so "하나님의 사랑" (God's love)
         * is still a look-up.
         */
        internal fun words(query: String): Int {
            val characters = han.findAll(query).count()
            val spaced = han.replace(query, " ").split(Regex("\\s+")).map { it.trim { c -> !c.isLetterOrDigit() } }.filter { it.isNotEmpty() }
            return (characters + 1) / 2 + spaced.size + spaced.count(::isClause)
        }

        private fun isClause(word: String) = isKoreanClause(word) || swahiliClause.matches(word)

        /**
         * A Korean verb with a sentence's ending: polite (-요, -니다, -까), or plain past or future
         * (잃었다, 죽었어: ㅆ under the syllable before). Not -다 alone, which ends 유다 (Judas) and 바다 (sea).
         */
        private fun isKoreanClause(word: String): Boolean {
            if (word.length < 2 || word.any { it !in '가'..'힣' }) return false
            return word.last() == '요' || word.last() == '까' || word.endsWith("니다") ||
                (word.last() in "다어" && (word[word.length - 2] - '가') % FINAL_CONSONANTS == FINAL_SSANG_SIOT)
        }

        /** A Hangul syllable's code is made of its first consonant, vowel and one of 28 final ones; ㅆ is the 20th. */
        private const val FINAL_CONSONANTS = 28
        private const val FINAL_SSANG_SIOT = 20

        /**
         * A Swahili verb with its subject and tense in front: "I" (ninahitaji, nimempoteza), "he" or
         * "she has" (amekufa), and "nina" (I have). No other subject: "mtakatifu" (holy) and "wanawake"
         * (women) start like verbs too.
         */
        private val swahiliClause = Regex("nina|(ni(na|me|li|ta)|ame)\\p{L}{3,}", RegexOption.IGNORE_CASE)

        /** "MAT 11:28-30" as book, chapter, first and last verse; "PSA 73" is its whole chapter. */
        internal fun range(passage: String): List<Int>? {
            val match = passagePattern.matchEntire(passage.trim()) ?: return null
            val (code, chapter, first, last) = match.destructured
            val book = UsfmBookCodes.codes.indexOf(code) + 1
            if (book == 0) return null
            val from = first.toIntOrNull()
            return listOf(book, chapter.toInt(), from ?: 1, last.toIntOrNull() ?: from ?: Short.MAX_VALUE.toInt())
        }

        internal fun blend(query: FloatArray, centre: FloatArray): FloatArray {
            val q = normalized(query)
            return FloatArray(q.size) { q[it] + GUIDE_WEIGHT * centre[it] }
        }

        private fun normalized(vector: FloatArray): FloatArray {
            val length = sqrt(vector.sumOf { it.toDouble() * it }).toFloat()
            return if (length == 0f) vector else FloatArray(vector.size) { vector[it] / length }
        }
    }
}
