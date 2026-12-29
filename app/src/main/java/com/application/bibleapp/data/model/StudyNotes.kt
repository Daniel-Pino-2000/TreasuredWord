package com.application.bibleapp.data.model

/*
 * Tyndale Open Study Notes (#487): verse notes, book introductions, people profiles and theme
 * articles, © 2022 Tyndale House Publishers, CC BY-SA 4.0. They're downloaded once as one SQLite
 * file built by .github/scripts/build_study_notes.py (docs/study-notes.md); these are the shapes
 * the app reads them into. English only, with English verse numbering.
 */

/**
 * A passage a note or article is about: [startChapter]:[startVerse] to [endChapter]:[endVerse],
 * which can cross chapters ("Gen 1:1–2:3").
 */
data class StudyRange(val startChapter: Int, val startVerse: Int, val endChapter: Int, val endVerse: Int) {

    private val start get() = position(startChapter, startVerse)
    private val end get() = position(endChapter, endVerse)

    fun contains(chapter: Int, verse: Int): Boolean = position(chapter, verse) in start..end

    /** How many verses [verse] is from this range, 0 inside it; across chapters it's only an order. */
    fun distanceTo(chapter: Int, verse: Int): Int {
        val at = position(chapter, verse)
        return when {
            at < start -> start - at
            at > end -> at - end
            else -> 0
        }
    }

    /** "3:16", "3:16-21" or "1:1–2:3", the way the app writes references. */
    fun label(): String = when {
        startChapter != endChapter -> "$startChapter:$startVerse–$endChapter:$endVerse"
        startVerse != endVerse -> "$startChapter:$startVerse-$endVerse"
        else -> "$startChapter:$startVerse"
    }

    private companion object {
        /** No chapter has 1,000 verses, so this orders (chapter, verse) as one number. */
        fun position(chapter: Int, verse: Int) = chapter * 1000 + verse
    }
}

data class StudyNote(val id: Long, val bookId: Int, val range: StudyRange, val body: String)

enum class StudyArticleKind { PROFILE, THEME }

data class StudyArticle(
    val id: Long,
    val kind: StudyArticleKind,
    val title: String,
    val bookId: Int,
    val range: StudyRange,
    val body: String
)

/** An article named in a book's study hub; [anchored] when it's set in that book, rather than only
 *  listing passages from it. */
data class StudyArticleSummary(val id: Long, val kind: StudyArticleKind, val title: String, val anchored: Boolean)

/** A book's introduction: the short [summary] (purpose, author, date, setting) and the full [body]. */
data class StudyBookIntro(val bookId: Int, val summary: String, val body: String)

/** The notes for a selection: every one that overlaps it, or else the chapter's [nearest]. */
data class PassageNotes(val notes: List<StudyNote>, val nearest: StudyNote?)

object StudyNoteMatching {

    /** A chapter's notes from one source: Biblica's (#614) only where the edition has none of its own. */
    fun oneSource(candidates: List<StudyNote>): List<StudyNote> =
        candidates.filterNot { StudyEdition.isBiblica(it.id) }.ifEmpty { candidates }

    /**
     * Of [candidates] (the notes that touch [chapter]), those whose range holds any of [verses], in
     * the study Bible's own order (by id): a note on a whole section comes before the notes on its
     * verses. [verses] needn't be consecutive.
     */
    fun overlapping(candidates: List<StudyNote>, chapter: Int, verses: Collection<Int>): List<StudyNote> =
        candidates.filter { note -> verses.any { note.range.contains(chapter, it) } }.sortedBy { it.id }

    /** With no note on [verses], the note in [candidates] closest to them; an earlier one wins a tie. */
    fun nearest(candidates: List<StudyNote>, chapter: Int, verses: Collection<Int>): StudyNote? =
        candidates.minWithOrNull(
            compareBy<StudyNote> { note -> verses.minOf { note.range.distanceTo(chapter, it) } }.thenBy { it.id }
        )

    fun passage(candidates: List<StudyNote>, chapter: Int, verses: Collection<Int>): PassageNotes {
        if (verses.isEmpty()) return PassageNotes(emptyList(), null)
        val notes = overlapping(candidates, chapter, verses)
        return PassageNotes(notes, if (notes.isEmpty()) nearest(candidates, chapter, verses) else null)
    }

    /** Articles set on any of [verses] of [chapter], for the sheet's "People and themes". */
    fun articlesOn(candidates: List<StudyArticle>, chapter: Int, verses: Collection<Int>): List<StudyArticle> =
        candidates.filter { article -> verses.any { article.range.contains(chapter, it) } }
}

/** Where a link inside a note goes. The build script writes these hrefs (see its docstring). */
sealed interface StudyLink {
    /** A Bible reference: the reader opens at [verse], or at the top of [chapter]. */
    data class Verse(val bookId: Int, val chapter: Int, val verse: Int?) : StudyLink
    data class Note(val id: Long) : StudyLink
    data class Article(val id: Long) : StudyLink
    data class Intro(val bookId: Int) : StudyLink

    companion object {
        private val VERSE = Regex("""^ref:(\d+)\.(\d+)(?:\.(\d+))?$""")
        private val ID = Regex("""^(note|article|intro):(\d+)$""")

        /** Null for anything the app can't follow, which then shows as plain text. */
        fun parse(href: String): StudyLink? {
            VERSE.matchEntire(href)?.let { match ->
                val (book, chapter, verse) = match.destructured
                val bookId = book.toIntOrNull()?.takeIf { it in 1..66 } ?: return null
                val chapterNumber = chapter.toIntOrNull()?.takeIf { it > 0 } ?: return null
                return Verse(bookId, chapterNumber, verse.toIntOrNull()?.takeIf { it > 0 })
            }
            val match = ID.matchEntire(href) ?: return null
            val id = match.groupValues[2].toLongOrNull() ?: return null
            return when (match.groupValues[1]) {
                "note" -> Note(id)
                "article" -> Article(id)
                else -> id.toInt().takeIf { it in 1..66 }?.let { Intro(it) }
            }
        }
    }
}

enum class StudyBlockKind { PARAGRAPH, HEADING, LIST_ITEM }

data class StudySpan(val text: String, val bold: Boolean = false, val italic: Boolean = false, val link: StudyLink? = null)

data class StudyBlock(val kind: StudyBlockKind, val spans: List<StudySpan>) {
    val text: String get() = spans.joinToString("") { it.text }
}

/**
 * Reads the notes' small markup (#487): `<p>`, `<h>` and `<li>` blocks holding text, `<b>`, `<i>`
 * and `<a href>`, with `&amp;` `&lt;` `&gt;` `&quot;` escaped. Our own script writes it, so this
 * isn't a general HTML parser: anything else is dropped, and text outside a block is a paragraph.
 * Never shown through a WebView or Html.fromHtml, so nothing in it can run.
 */
object StudyMarkup {

    private val TAG = Regex("""<(/?)(p|h|li|b|i|a)(?:\s+href="([^"]*)")?\s*>|<[^>]*>""")

    fun parse(markup: String): List<StudyBlock> {
        val blocks = mutableListOf<StudyBlock>()
        var kind: StudyBlockKind? = null
        var spans = mutableListOf<StudySpan>()
        var bold = 0
        var italic = 0
        var link: StudyLink? = null

        fun flush() {
            val trimmed = trim(spans)
            if (trimmed.isNotEmpty()) blocks += StudyBlock(kind ?: StudyBlockKind.PARAGRAPH, trimmed)
            spans = mutableListOf()
        }

        fun addText(raw: String) {
            if (raw.isEmpty()) return
            val text = unescape(raw)
            val span = StudySpan(text, bold > 0, italic > 0, link)
            val last = spans.lastOrNull()
            if (last != null && last.bold == span.bold && last.italic == span.italic && last.link == span.link) {
                spans[spans.lastIndex] = last.copy(text = last.text + text)
            } else {
                spans += span
            }
        }

        var index = 0
        for (match in TAG.findAll(markup)) {
            addText(markup.substring(index, match.range.first))
            index = match.range.last + 1
            val name = match.groupValues[2]
            val closing = match.groupValues[1] == "/"
            when (name) {
                "p", "h", "li" -> {
                    flush()
                    kind = if (closing) null else when (name) {
                        "h" -> StudyBlockKind.HEADING
                        "li" -> StudyBlockKind.LIST_ITEM
                        else -> StudyBlockKind.PARAGRAPH
                    }
                }
                "b" -> bold = if (closing) (bold - 1).coerceAtLeast(0) else bold + 1
                "i" -> italic = if (closing) (italic - 1).coerceAtLeast(0) else italic + 1
                "a" -> link = if (closing) null else StudyLink.parse(unescape(match.groupValues[3]))
                else -> Unit // an unknown tag: dropped
            }
        }
        addText(markup.substring(index))
        flush()
        return blocks
    }

    /** The whole body as plain text, for a short preview. */
    fun plainText(markup: String): String = parse(markup).joinToString("\n") { it.text }

    private fun trim(spans: List<StudySpan>): List<StudySpan> {
        if (spans.isEmpty()) return spans
        val result = spans.toMutableList()
        result[0] = result[0].copy(text = result[0].text.trimStart())
        result[result.lastIndex] = result[result.lastIndex].copy(text = result[result.lastIndex].text.trimEnd())
        return result.filter { it.text.isNotEmpty() }
    }

    private fun unescape(text: String): String =
        if ('&' !in text) text else text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
}
