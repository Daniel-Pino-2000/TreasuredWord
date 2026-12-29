package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** Reading Aquifer's files (#613). The notes are made up: Aquifer's text never goes into the repo. */
class AquiferNotesTest {

    private fun ref(start: String, text: String, end: String = start) =
        """<data class="bible-ref" data-start-ref="$start" data-end-ref="$end">$text</data>"""

    private fun item(content: String, start: String = "43003016", end: String = start) = AquiferItem(
        "10", 20, "Juan", content, AquiferItem.Associations(listOf(AquiferItem.Passage(start, end)))
    )

    @Test
    fun `an item is read, and what the app doesn't use is ignored`() {
        val json = """[{"content_id": "7", "reference_id": 9, "title": "Juan 3:16", "review_level": "None", "content": "<p>Hola</p>",
            "associations": {"passage": [{"start_ref": "43003016", "start_ref_usfm": "JHN 3:16", "end_ref": "43003018"}], "acai": []}}]"""
        val read = AquiferNotes.parse(json).single()
        assertEquals("7", read.contentId)
        assertEquals(9L, read.referenceId)
        assertEquals(43 to StudyRange(3, 16, 3, 18), read.range())
    }

    @Test
    fun `an item on no verse the app knows has no range`() {
        assertNull(AquiferItem("1", 1).range())
        assertNull(item("", start = "67001001").range())
        assertNull(item("", start = "43").range())
    }

    @Test
    fun `references become links the app follows`() {
        assertEquals(
            """<p>Ver <a href="ref:1.1.3">1:3–2:3</a> y <a href="ref:19.23">Salmo 23</a>.</p>""",
            AquiferNotes.markup("<p>Ver ${ref("01001003", "1:3–2:3", "01002003")} y ${ref("19023000", "Salmo 23")}.</p>")
        )
        // One it can't follow keeps its words.
        assertEquals("<p>Ver aquí.</p>", AquiferNotes.markup("<p>Ver ${ref("99001001", "aquí")}.</p>"))
    }

    @Test
    fun `links to other items wait for their ids`() {
        val markup = AquiferNotes.markup(
            """<p>Ver la <data class="resource-ref" data-content-id="77" data-resource-code="X">nota</data> y el
               <data class="resource-ref" data-content-id="78" data-resource-code="Y">tema</data></p>"""
        )
        assertTrue(AquiferNotes.hasContentLinks(markup))
        assertEquals(
            """<p>Ver la <a href="note:5">nota</a> y el tema</p>""",
            AquiferNotes.linked(markup) { if (it == "77") "note:5" else null }
        )
    }

    @Test
    fun `headings, lists and emphasis keep to the app's few tags`() {
        assertEquals(
            "<h>Contexto</h><p>Uno <i>dos</i> <b>tres</b></p><li>a</li><li>b</li><p>fin</p>",
            AquiferNotes.markup("<h1>Contexto</h1><p>Uno <em>dos</em> <strong>tres</strong></p><ul><li><p>a</p></li><li>b</li></ul><p>fin</p>")
        )
        assertEquals("<h>Pasajes</h><p>x</p>", AquiferNotes.markup("<p><u>Pasajes</u></p><p><span>x</span></p>"))
        assertEquals("", AquiferNotes.markup("<p></p><p><em> </em></p>"))
    }

    @Test
    fun `entities are read, no-break spaces kept only where French needs them, and markup can't be smuggled in`() {
        assertEquals("<p>l'eau et &amp; &lt;b&gt;</p>", AquiferNotes.markup("<p>l&apos;eau&nbsp;et &amp; &lt;b&gt;</p>"))
        assertEquals("<p>«\u00A0Dieu\u00A0» :</p>", AquiferNotes.markup("<p>«&nbsp;Dieu&nbsp;» :</p>"))
    }

    @Test
    fun `a note starts with its verses in bold, and a section's note comes before its verses'`() {
        val section = item("<p>Todo</p>", "43003001", "43003021")
        val verse = item("<p>Uno</p>", "43003001")
        assertEquals("<p><b><a href=\"ref:43.3.1\">3:1-21</a></b> Todo</p>", AquiferNotes.noteMarkup(section, 43, section.range()!!.second))
        assertNull(AquiferNotes.noteMarkup(item("<p></p>"), 43, StudyRange(3, 16, 3, 16)))
        val ordered = listOf(verse, section).map { it to it.range()!!.second }.sortedWith(AquiferNotes.studyOrder)
        assertEquals(listOf(section, verse), ordered.map { it.first })
    }

    @Test
    fun `the article table gives every one of Tyndale's articles a place`() {
        val places = AquiferArticlePlace.parseTable(File("src/main/assets/study/aquifer_articles.tsv").readText())
        assertEquals((1L..423L).toList(), places.map { it.articleId })
        assertEquals(423, places.map { it.referenceId }.toSet().size)
        assertTrue(places.all { it.bookId in it.books && it.books.all { book -> book in 1..66 } })
    }

    @Test
    fun `the notes follow the app's language, English where there are none`() {
        fun edition(tag: String) = StudyEdition.forLocale(Locale.forLanguageTag(tag))
        assertEquals(StudyEdition.SPANISH, edition("es-MX"))
        assertEquals(StudyEdition.PORTUGUESE, edition("pt-BR"))
        assertEquals(StudyEdition.INDONESIAN, edition("id"))
        assertEquals(StudyEdition.FRENCH, edition("fr"))
        assertEquals(StudyEdition.SWAHILI, edition("sw"))
        assertEquals(StudyEdition.CHINESE, edition("zh-Hans-CN"))
        listOf("de", "ko", "fil", "en-US", "zh-TW", "vi").forEach { assertEquals(it, StudyEdition.ENGLISH, edition(it)) }
    }

    @Test
    fun `note ids say their edition, and every file is fetched over https with a checksum`() {
        StudyEdition.entries.forEach { edition ->
            assertEquals(edition, StudyEdition.ofNote(edition.noteIdBase + 1))
            assertEquals(edition, StudyEdition.ofNote(edition.noteIdBase + 16_923))
            assertTrue(edition.files.all { it.url.startsWith("https://github.com/") && it.sha256.length == 64 && it.bytes > 0 })
        }
        assertNull(StudyEdition.ofNote(99_999_999))
    }

    @Test
    fun `Biblica's note ids are told from the edition's own`() {
        StudyEdition.entries.forEach { edition ->
            assertEquals(edition, StudyEdition.ofNote(edition.biblicaIdBase + 751))
            assertTrue(StudyEdition.isBiblica(edition.biblicaIdBase + 1))
            assertFalse(StudyEdition.isBiblica(edition.noteIdBase + 16_923))
        }
        // Only where Aquifer's aren't finished.
        assertEquals(listOf(StudyEdition.SPANISH, StudyEdition.SWAHILI), StudyEdition.entries.filter { it.hasBiblica })
    }
}
