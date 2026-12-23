package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Study notes' verse matching, links and markup (#487). The notes here are made up: Tyndale's text
 * never goes into the repo, even as test data.
 */
class StudyNotesTest {

    private fun note(id: Long, startChapter: Int, startVerse: Int, endChapter: Int = startChapter, endVerse: Int = startVerse) =
        StudyNote(id, bookId = 43, range = StudyRange(startChapter, startVerse, endChapter, endVerse), body = "<p>Note $id</p>")

    // A made-up chapter 3 and its neighbours: a note on a whole section across chapters, notes on
    // several verses, and notes on single verses.
    private val section = note(1, 2, 23, 3, 21)
    private val threeOneToTwo = note(2, 3, 1, 3, 2)
    private val threeFive = note(3, 3, 5)
    private val threeFourteenToFifteen = note(4, 3, 14, 3, 15)
    private val threeSixteen = note(5, 3, 16)
    private val threeThirtyToFourOne = note(6, 3, 30, 4, 1)
    private val chapterThree = listOf(threeSixteen, section, threeOneToTwo, threeFive, threeFourteenToFifteen, threeThirtyToFourOne)

    @Test
    fun `a range holds its own verses and no others, across chapters too`() {
        val range = StudyRange(2, 23, 3, 21)
        assertTrue(range.contains(2, 23))
        assertTrue(range.contains(2, 25))
        assertTrue(range.contains(3, 1))
        assertTrue(range.contains(3, 21))
        assertFalse(range.contains(2, 22))
        assertFalse(range.contains(3, 22))
        assertFalse(range.contains(4, 1))
    }

    @Test
    fun `a single verse note matches only that verse`() {
        assertEquals(listOf(section, threeSixteen), StudyNoteMatching.overlapping(chapterThree, 3, listOf(16)))
        assertEquals(listOf(section), StudyNoteMatching.overlapping(chapterThree, 3, listOf(17)))
    }

    @Test
    fun `a note on several verses matches any of them, in the study Bible's order`() {
        assertEquals(listOf(section, threeFourteenToFifteen), StudyNoteMatching.overlapping(chapterThree, 3, listOf(15)))
        assertEquals(
            listOf(section, threeFourteenToFifteen, threeSixteen),
            StudyNoteMatching.overlapping(chapterThree, 3, listOf(15, 16))
        )
    }

    @Test
    fun `a selection that isn't consecutive gets the notes on each of its verses`() {
        assertEquals(
            listOf(section, threeOneToTwo, threeSixteen),
            StudyNoteMatching.overlapping(chapterThree, 3, listOf(2, 16))
        )
    }

    @Test
    fun `a note that runs into the next chapter matches there`() {
        assertEquals(listOf(threeThirtyToFourOne), StudyNoteMatching.overlapping(chapterThree, 4, listOf(1)))
        assertEquals(emptyList<StudyNote>(), StudyNoteMatching.overlapping(chapterThree, 4, listOf(2)))
    }

    @Test
    fun `with no note on the verses, the nearest in the chapter is offered`() {
        val notes = listOf(threeFive, threeFourteenToFifteen, threeSixteen)
        val passage = StudyNoteMatching.passage(notes, 3, listOf(9))
        assertTrue(passage.notes.isEmpty())
        assertEquals(threeFive, passage.nearest) // 4 verses from 3:5, 5 from 3:14

        assertEquals(threeFourteenToFifteen, StudyNoteMatching.nearest(notes, 3, listOf(12)))
        // A tie goes to the earlier note.
        assertEquals(threeFive, StudyNoteMatching.nearest(listOf(threeFive, threeFourteenToFifteen), 3, listOf(9, 10)))
    }

    @Test
    fun `verses with notes get no nearest, and a chapter with none gets neither`() {
        assertNull(StudyNoteMatching.passage(chapterThree, 3, listOf(16)).nearest)
        val empty = StudyNoteMatching.passage(emptyList(), 3, listOf(16))
        assertTrue(empty.notes.isEmpty())
        assertNull(empty.nearest)
    }

    @Test
    fun `articles set on the selected verses are found`() {
        val world = StudyArticle(1, StudyArticleKind.THEME, "A theme", 43, StudyRange(3, 16, 3, 21), "")
        val person = StudyArticle(2, StudyArticleKind.PROFILE, "A person", 43, StudyRange(3, 1, 3, 2), "")
        assertEquals(listOf(world), StudyNoteMatching.articlesOn(listOf(world, person), 3, listOf(17)))
        assertEquals(listOf(world, person), StudyNoteMatching.articlesOn(listOf(world, person), 3, listOf(2, 21)))
    }

    @Test
    fun `a range is written the way the app writes references`() {
        assertEquals("3:16", StudyRange(3, 16, 3, 16).label())
        assertEquals("3:16-21", StudyRange(3, 16, 3, 21).label())
        assertEquals("1:1–2:3", StudyRange(1, 1, 2, 3).label())
    }

    @Test
    fun `links the build script writes are read, anything else isn't a link`() {
        assertEquals(StudyLink.Verse(43, 3, 16), StudyLink.parse("ref:43.3.16"))
        assertEquals(StudyLink.Verse(19, 23, null), StudyLink.parse("ref:19.23"))
        assertEquals(StudyLink.Note(812), StudyLink.parse("note:812"))
        assertEquals(StudyLink.Article(9), StudyLink.parse("article:9"))
        assertEquals(StudyLink.Intro(62), StudyLink.parse("intro:62"))
        assertNull(StudyLink.parse("ref:67.1.1"))
        assertNull(StudyLink.parse("intro:0"))
        assertNull(StudyLink.parse("https://example.com"))
        assertNull(StudyLink.parse("?bref=John.3.16"))
    }

    @Test
    fun `markup becomes blocks of styled spans with links`() {
        val blocks = StudyMarkup.parse(
            "<p><b><a href=\"ref:43.3.16\">3:16</a></b> A <b>made-up</b> note (<a href=\"ref:62.4.9\">1 Jn 4:9</a>; " +
                "see <a href=\"article:7\">A Theme</a>) with <i>a word</i>.</p>"
        )
        assertEquals(1, blocks.size)
        val spans = blocks.single().spans
        assertEquals(StudySpan("3:16", bold = true, link = StudyLink.Verse(43, 3, 16)), spans[0])
        assertEquals(StudySpan(" A "), spans[1])
        assertEquals(StudySpan("made-up", bold = true), spans[2])
        assertEquals(StudySpan("1 Jn 4:9", link = StudyLink.Verse(62, 4, 9)), spans[4])
        assertEquals(StudySpan("A Theme", link = StudyLink.Article(7)), spans[6])
        assertEquals(StudySpan("a word", italic = true), spans[8])
        assertEquals("3:16 A made-up note (1 Jn 4:9; see A Theme) with a word.", blocks.single().text)
    }

    @Test
    fun `headings, list items and paragraphs keep their kind`() {
        val blocks = StudyMarkup.parse("<h>Purpose</h><p>To be an example.</p><li>One</li><li>Two</li>")
        assertEquals(
            listOf(StudyBlockKind.HEADING, StudyBlockKind.PARAGRAPH, StudyBlockKind.LIST_ITEM, StudyBlockKind.LIST_ITEM),
            blocks.map { it.kind }
        )
        assertEquals(listOf("Purpose", "To be an example.", "One", "Two"), blocks.map { it.text })
    }

    @Test
    fun `escaped characters are shown as themselves, and unknown tags and broken links are dropped`() {
        val blocks = StudyMarkup.parse(
            "<p>Fish &amp; loaves &lt;5&gt; &quot;bread&quot; isn&#x27;t <span>here</span> <a href=\"javascript:x\">plain</a></p>"
        )
        assertEquals("Fish & loaves <5> \"bread\" isn't here plain", blocks.single().text)
        assertTrue(blocks.single().spans.all { it.link == null })
    }

    @Test
    fun `text outside a block is a paragraph, and empty blocks are skipped`() {
        val blocks = StudyMarkup.parse("Loose text<p>  </p><p> Padded </p>")
        assertEquals(listOf("Loose text", "Padded"), blocks.map { it.text })
        assertTrue(blocks.all { it.kind == StudyBlockKind.PARAGRAPH })
    }
}
