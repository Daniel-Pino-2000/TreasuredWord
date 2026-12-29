package com.application.bibleapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * The classic commentaries (#503): bible.helloao.org's chapter JSON, which notes a selection
 * shows, and the text's references as links. All sample text is made up; nothing is fetched.
 */
class CommentariesTest {

    /** Shaped like Matthew Henry's chapters: an outline, then notes on sections. */
    private val sections = """
        {"commentary": {"id": "sample"}, "book": {"id": "JHN"},
         "chapter": {"number": 3, "introduction": "An outline of the chapter.\n",
          "content": [
            {"type": "verse", "number": 1, "content": ["On the first section.\nA second paragraph, Joh 3:2."]},
            {"type": "verse", "number": 22, "content": ["On the second section."]}
          ]},
         "numberOfVerses": 2}
    """.trimIndent()

    /** Shaped like Jamieson-Fausset-Brown's: verse 1's note in the introduction, then verse by verse with gaps. */
    private val verses = """
        {"chapter": {"number": 1, "introduction": "A HEADING FOR THE SECTION. (Gen 1:1-2)\n\nfirst words--a note on verse one.",
          "content": [
            {"type": "verse", "number": 2, "content": ["second--on two."]},
            {"type": "verse", "number": 3, "content": ["third--on three."]},
            {"type": "verse", "number": 6, "content": ["sixth--on six to eight."]},
            {"type": "heading", "content": ["ignored"]},
            {"type": "verse", "number": 9, "content": [""]},
            {"type": "verse", "number": 10, "content": ["tenth--on ten to the end.", {"not": "text"}]}
          ]}}
    """.trimIndent()

    @Test
    fun `a chapter's notes run from their verse to the next note, the last to the chapter's end`() {
        val chapter = CommentaryJson.parse(sections)
        assertEquals("An outline of the chapter.", chapter.introduction)
        assertEquals(
            listOf(CommentarySection(1, 21, "On the first section.\nA second paragraph, Joh 3:2."), CommentarySection(22, null, "On the second section.")),
            chapter.sections
        )
        assertNull(chapter.introductionEnd)
    }

    @Test
    fun `items that aren't verses with text are skipped`() {
        val chapter = CommentaryJson.parse(verses)
        assertEquals(listOf(2, 3, 6, 10), chapter.sections.map { it.startVerse })
        assertEquals(listOf(2, 5, 9, null), chapter.sections.map { it.endVerse })
        assertEquals("tenth--on ten to the end.", chapter.sections.last().text)
        assertEquals(1, chapter.introductionEnd)
    }

    @Test(expected = CommentaryFormatException::class)
    fun `a page that isn't JSON isn't a chapter`() {
        CommentaryJson.parse("<!doctype html><html></html>")
    }

    @Test(expected = CommentaryFormatException::class)
    fun `JSON without a chapter isn't one either`() {
        CommentaryJson.parse("""{"error": "not found"}""")
    }

    @Test
    fun `a selected verse shows the section it's in, not the whole chapter`() {
        val chapter = CommentaryJson.parse(sections)
        val shown = CommentaryMatching.passage(chapter, listOf(16))
        assertNull(shown.introduction)
        assertEquals(listOf(1), shown.sections.map { it.startVerse })
        assertFalse(CommentaryMatching.showsWholeChapter(shown, chapter))
    }

    @Test
    fun `a selection across sections shows each once, in order`() {
        val chapter = CommentaryJson.parse(sections)
        val shown = CommentaryMatching.passage(chapter, listOf(30, 21, 20))
        assertEquals(listOf(1, 22), shown.sections.map { it.startVerse })
    }

    @Test
    fun `verse one's note in the introduction is shown for verse one`() {
        val chapter = CommentaryJson.parse(verses)
        val first = CommentaryMatching.passage(chapter, listOf(1))
        assertTrue(first.introduction!!.startsWith("A HEADING"))
        assertTrue(first.sections.isEmpty())

        val later = CommentaryMatching.passage(chapter, listOf(7))
        assertNull(later.introduction)
        assertEquals(listOf(6), later.sections.map { it.startVerse })
    }

    @Test
    fun `an outline isn't shown for a verse, but counts for the whole chapter`() {
        val chapter = CommentaryJson.parse(sections)
        val all = CommentaryMatching.passage(chapter, (1..36).toList())
        assertNull(all.introduction)
        assertFalse(CommentaryMatching.showsWholeChapter(all, chapter))

        val noOutline = chapter.copy(introduction = null)
        assertTrue(CommentaryMatching.showsWholeChapter(CommentaryMatching.passage(noOutline, (1..36).toList()), noOutline))
    }

    @Test
    fun `a chapter with only an introduction shows it for any verse, and none is empty`() {
        val onlyIntro = CommentaryChapter("All there is.", emptyList())
        assertEquals("All there is.", CommentaryMatching.passage(onlyIntro, listOf(5)).introduction)
        assertTrue(CommentaryMatching.passage(CommentaryChapter(null, emptyList()), listOf(5)).isEmpty)
        assertTrue(CommentaryMatching.passage(onlyIntro, emptyList()).isEmpty)
    }

    @Test
    fun `references in the commentaries' styles become reader links`() {
        val markup = CommentaryText.toMarkup("See Joh 3:16, Co1 13:4-7; 1Co. 2:9 and (Mat. 5:1-16), Son. 1:2-2:7.", lemmaDashes = false)
        val links = StudyMarkup.parse(markup).single().spans.mapNotNull { span -> span.link?.let { span.text to it } }
        assertEquals(
            listOf(
                "Joh 3:16" to StudyLink.Verse(43, 3, 16),
                "Co1 13:4-7" to StudyLink.Verse(46, 13, 4),
                "1Co. 2:9" to StudyLink.Verse(46, 2, 9),
                "Mat. 5:1-16" to StudyLink.Verse(40, 5, 1),
                "Son. 1:2-2:7" to StudyLink.Verse(22, 1, 2)
            ),
            links
        )
    }

    @Test
    fun `unknown books, zeros and bare numbers stay text`() {
        val markup = CommentaryText.toMarkup("In verse 3:16, Foo 1:2, Joh 0:3 and 12:4.", lemmaDashes = false)
        val block = StudyMarkup.parse(markup).single()
        assertTrue(block.spans.none { it.link != null })
        assertEquals("In verse 3:16, Foo 1:2, Joh 0:3 and 12:4.", block.text)
    }

    @Test
    fun `the text is escaped, so nothing in it becomes markup`() {
        val markup = CommentaryText.toMarkup("""Except, &c. <b>not bold</b> <a href="ref:1.1.1">no</a>""", lemmaDashes = false)
        val block = StudyMarkup.parse(markup).single()
        assertEquals("""Except, &c. <b>not bold</b> <a href="ref:1.1.1">no</a>""", block.text)
        assertTrue(block.spans.none { it.bold || it.link != null })
    }

    @Test
    fun `lines become paragraphs, capitals a heading, and the words a note is on bold`() {
        val blocks = StudyMarkup.parse(
            CommentaryText.toMarkup("A HEADING FOR THE SECTION. (Gen 1:1-2)\n\nborn again--or, as it were, Joh 1:13.\n  \nA plain line that runs on and on, well past the first hundred and twenty characters of the line, so that its late dash, here--is not taken for the words it's on.", lemmaDashes = true)
        )
        assertEquals(listOf(StudyBlockKind.HEADING, StudyBlockKind.PARAGRAPH, StudyBlockKind.PARAGRAPH), blocks.map { it.kind })
        assertEquals(StudyLink.Verse(1, 1, 1), blocks[0].spans.firstNotNullOf { it.link })
        assertEquals(StudySpan("born again", bold = true), blocks[1].spans.first())
        assertEquals("born again — or, as it were, Joh 1:13.", blocks[1].text)
        assertEquals("A plain line that runs on and on, well past the first hundred and twenty characters of the line, so that its late dash, here—is not taken for the words it's on.", blocks[2].text)
        assertTrue(blocks[2].spans.none { it.bold })
    }

    @Test
    fun `a note the source cut short ends with an ellipsis, a long finished one doesn't`() {
        val long = "word ".repeat(7_000)
        assertEquals(long.trim() + "s…", CommentaryJson.markCutShort(long.trim() + "s"))
        assertEquals(long + "end.", CommentaryJson.markCutShort(long + "end."))
        assertEquals("short", CommentaryJson.markCutShort("short"))
    }

    @Test
    fun `without lemma dashes a dash stays as written`() {
        val block = StudyMarkup.parse(CommentaryText.toMarkup("Note--this stays.", lemmaDashes = false)).single()
        assertEquals("Note--this stays.", block.text)
        assertTrue(block.spans.none { it.bold })
    }

    @Test
    fun `book introductions are read by book, without the site's own line or a repeated text`() {
        val intros = CommentaryJson.parseBookIntroductions(
            """{"commentary": {}, "books": [
                {"id": "GEN", "introduction": "GENESIS, a made-up start.\n\n \nMore of it.\nNext: Genesis Chapter 1"},
                {"id": "NUM", "introduction": "A title\nThe text.\nA title\nThe text."},
                {"id": "SNG", "introduction": null}, {"id": "RUT"}, {"id": "JON", "introduction": "Next: Jonah Chapter 1"}
            ]}"""
        )
        assertEquals(mapOf("GEN" to "GENESIS, a made-up start.\nMore of it.", "NUM" to "A title\nThe text."), intros)
    }

    @Test(expected = CommentaryFormatException::class)
    fun `a page that isn't a list of books isn't kept as one`() {
        CommentaryJson.parseBookIntroductions("<html>Sign in to the Wi-Fi</html>")
    }

    @Test
    fun `an introduction's title is a heading, and only capitals before a dash are bold`() {
        val blocks = StudyMarkup.parse(
            CommentaryText.introductionMarkup(
                "An Exposition, with Practical Observations, of The Book of Tests\n" +
                    "DESIGN OF THE BOOK.--It is made up (Job 1:1).\nThe first chapter describes locusts--many of them.",
                lemmaDashes = true
            )
        )
        assertEquals(listOf(StudyBlockKind.HEADING, StudyBlockKind.PARAGRAPH, StudyBlockKind.PARAGRAPH), blocks.map { it.kind })
        assertEquals(StudySpan("DESIGN OF THE BOOK.", bold = true), blocks[1].spans.first())
        assertEquals(StudyLink.Verse(18, 1, 1), blocks[1].spans.firstNotNullOf { it.link })
        assertEquals("The first chapter describes locusts—many of them.", blocks[2].text)
        assertTrue(blocks[2].spans.none { it.bold })
    }

    @Test
    fun `the collapsed start skips the title and stops once it has enough`() {
        val long = "word ".repeat(200).trim()
        assertEquals("Short.\n$long", CommentaryText.introductionStart("An Exposition, With Practical Observations, of Tests\nShort.\n$long\nNever shown."))
        assertEquals("Only this.", CommentaryText.introductionStart("Only this."))
    }

    @Test
    fun `a stored source is found again, and an unknown one is Tyndale's`() {
        Commentary.entries.forEach { assertEquals(it, Commentary.fromApiId(it.apiId)) }
        assertNull(Commentary.fromApiId(null))
        assertNull(Commentary.fromApiId("no-longer-offered"))
    }

    @Test
    fun `umlauts sent as HTML entities are read as letters, and anything else stays as written`() {
        val chapter = CommentaryJson.parse(
            """{"chapter": {"number": 3, "content": [{"type": "verse", "number": 1,
                "content": ["&Uuml;ber gro&szlig;e B&auml;ume, sch&ouml;ne &Auml;pfel, &Ouml;l f&uuml;r &lsquo;alle&#39; &#x2013; &c. & Co; &unknown; &#0; &#xD800;"]}]}}"""
        )
        assertEquals(
            "Über große Bäume, schöne Äpfel, Öl für ‘alle' – &c. & Co; &unknown; &#0; &#xD800;",
            chapter.sections.single().text
        )
    }

    @Test
    fun `an entity can't bring markup in`() {
        val text = HtmlEntities.decode("&lt;b&gt;nicht fett&lt;/b&gt;")
        val block = StudyMarkup.parse(CommentaryText.toMarkup(text, lemmaDashes = false, german = true)).single()
        assertEquals("<b>nicht fett</b>", block.text)
        assertTrue(block.spans.none { it.bold })
    }

    private fun germanLinks(text: String): List<Pair<String, StudyLink>> =
        StudyMarkup.parse(CommentaryText.toMarkup(text, lemmaDashes = false, german = true))
            .flatMap { it.spans }.mapNotNull { span -> span.link?.let { span.text to it } }

    @Test
    fun `German references become reader links, with a comma or a colon`() {
        assertEquals(
            listOf(
                "Römer 3,1-8" to StudyLink.Verse(45, 3, 1),
                "1.Korinther 13,4" to StudyLink.Verse(46, 13, 4),
                "1. Joh. 2:4" to StudyLink.Verse(62, 2, 4),
                "Joh. 17, 3" to StudyLink.Verse(43, 17, 3),
                "Offenb. 6:16-17" to StudyLink.Verse(66, 6, 16),
                "5.Mo. 6, 5" to StudyLink.Verse(5, 6, 5),
                "2. Könige 11:14" to StudyLink.Verse(12, 11, 14),
                "1Kor. 15:27" to StudyLink.Verse(46, 15, 27),
                "Zec 14:14" to StudyLink.Verse(38, 14, 14)
            ),
            germanLinks(
                "Text: Römer 3,1-8\nSiehe 1.Korinther 13,4; 1. Joh. 2:4. und (Joh. 17, 3), Offenb. 6:16-17, " +
                    "5.Mo. 6, 5, 2. Könige 11:14, 1Kor. 15:27 und Zec 14:14."
            )
        )
    }

    @Test
    fun `a number that isn't part of the book's name stays outside the link`() {
        assertEquals(
            listOf("Röm. 8, 3" to StudyLink.Verse(45, 8, 3), "Joh. 5,3" to StudyLink.Verse(43, 5, 3), "Hosea 4,1" to StudyLink.Verse(28, 4, 1)),
            germanLinks("Röm. 8, 3. Joh. 5,3 und im 2. Hosea 4,1")
        )
    }

    @Test
    fun `German text that names no known book stays text`() {
        val text = "Kap. 4, 10 und V.8, Mose 9:23, Weisheit 1:6-12, Joh. 15, Römer 0,3 und um 3, 4 Uhr"
        assertTrue(germanLinks(text).isEmpty())
        assertEquals(text, StudyMarkup.parse(CommentaryText.toMarkup(text, lemmaDashes = false, german = true)).single().text)
    }

    @Test
    fun `the old print's double hyphen is a hyphen, in German only`() {
        fun shown(german: Boolean) =
            StudyMarkup.parse(CommentaryText.toMarkup("Buß=Gebet, Not= und Trostwort, 1 = 1", lemmaDashes = false, german = german)).single().text
        assertEquals("Buß-Gebet, Not- und Trostwort, 1 = 1", shown(german = true))
        assertEquals("Buß=Gebet, Not= und Trostwort, 1 = 1", shown(german = false))
    }

    @Test
    fun `a German sentence broken over two lines is one paragraph, a new sentence is its own`() {
        val text = "Der Psalm gibt \nmit seiner Aufschrift zu erkennen,\n\nüber wen er ist.\nNeuer Absatz."
        assertEquals(
            listOf("Der Psalm gibt mit seiner Aufschrift zu erkennen, über wen er ist.", "Neuer Absatz."),
            StudyMarkup.parse(CommentaryText.toMarkup(text, lemmaDashes = false, german = true)).map { it.text }
        )
        assertEquals(4, StudyMarkup.parse(CommentaryText.toMarkup(text, lemmaDashes = false)).size)
    }

    @Test
    fun `Rieger is offered in German only, before the English commentaries`() {
        val english = listOf(Commentary.MATTHEW_HENRY, Commentary.JAMIESON_FAUSSET_BROWN)
        assertEquals(listOf(Commentary.RIEGER) + english, Commentary.forLocale(Locale.GERMANY))
        listOf("en", "es", "fr", "pt-BR", "id", "fil", "sw", "ko", "zh-Hans").forEach {
            assertEquals(it, english, Commentary.forLocale(Locale.forLanguageTag(it)))
        }
    }

    @Test
    fun `Rieger covers 28 books, the English commentaries may cover any`() {
        assertEquals(28, (1..66).count(Commentary.RIEGER::covers))
        assertTrue(listOf(19, 28, 39, 43, 46, 48, 57, 60).all(Commentary.RIEGER::covers))
        assertTrue(listOf(1, 27, 40, 47, 58, 59, 61, 66).none(Commentary.RIEGER::covers))
        assertTrue((1..66).all(Commentary.MATTHEW_HENRY::covers))
    }
}
