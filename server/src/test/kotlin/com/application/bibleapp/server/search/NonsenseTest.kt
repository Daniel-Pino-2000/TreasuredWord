package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicGuides
import com.application.bibleapp.server.search.eval.BibleText
import com.application.bibleapp.server.search.eval.SearchEvalQueries
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Keys hit at random find nothing (#653), and no real search, in any language, is taken for them. */
class NonsenseTest {

    private fun file(path: String) = listOf(path, "../$path").map(::File).first { it.exists() }

    private fun lines(path: String) = file(path).readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line -> line.split(" | ", limit = 2).map { it.trim() } }

    private fun taken(searches: List<String>) = searches.filter(Nonsense::matches)

    @Test
    fun `the probes are told apart as their file says`() {
        val probes = lines("docs/search_no_match_probes.txt").groupBy({ it[0] }, { it[1] })
        assertEquals(setOf("none", "real", "miss"), probes.keys)
        assertEquals(emptyList(), probes.getValue("none").filterNot(Nonsense::matches))
        assertEquals(emptyList(), taken(probes.getValue("real")))
        assertEquals(emptyList(), taken(probes.getValue("miss")), "one of these is recognized now: call it none")
    }

    @Test
    fun `no evaluation query, guide phrase or routing probe is nonsense`() {
        val queries = listOf("", "_heldout", "_tiles", "_short").flatMap { SearchEvalQueries.parse(file("docs/semantic_search_eval$it.md").readText()) }.map { it.query }
        val probes = listOf("", "_languages", "_worries").flatMap { lines("docs/topic_routing_probes$it.txt") }.map { it[1] }
        val asks = TopicGuides.load().flatMap { it.embeddedPhrases }
        assertTrue(queries.size > 200 && probes.size > 600 && asks.size > 300)
        assertEquals(emptyList(), taken(queries + probes + asks))
    }

    @Test
    fun `no word of the Bible or of the app in its ten languages is nonsense`() {
        val word = Regex("""[\p{L}\p{M}]+""")
        val bible = BibleText.readKjv(file("app/src/main/assets/bible_default.db")).flatMap { verse -> word.findAll(verse.text).map { it.value } }.toSet()
        // Without the strings' placeholders and escapes.
        val markup = Regex("""\\.|%\S+""")
        val app = file("app/src/main/res").listFiles { f -> f.name.startsWith("values") }!!.map { File(it, "strings.xml") }.filter { it.exists() }
            .flatMap { strings -> Regex(">([^<]+)<").findAll(strings.readText()).map { markup.replace(it.groupValues[1], " ") } }
            .flatMap { text -> word.findAll(text).map { it.value } }.toSet()
        assertTrue(bible.size > 10_000 && app.size > 5_000, "${bible.size} and ${app.size} words")
        assertEquals(emptyList(), taken((bible + app).toList()))
    }

    @Test
    fun `numbers of the Bible, emoji and short or mixed searches are left alone`() {
        for (query in listOf("666", "153", "144000", "603550", "40", "❤️", "🙏🙏🙏", "KJV", "YHWH", "Wert", "liberty", "iii", "love asdfgh", "Angst", "שלום", "", "hmm why")) {
            assertFalse(Nonsense.matches(query), query)
        }
        for (query in listOf("asdf", "ASDFGH", "hjkl", "azerty", "qwertz", "asdf 12", "zzz")) assertTrue(Nonsense.matches(query), query)
    }
}
