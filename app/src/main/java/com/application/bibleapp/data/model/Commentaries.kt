package com.application.bibleapp.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/*
 * Classic commentaries in the study sheet (#503), next to Tyndale's notes: public domain (Public
 * Domain Mark 1.0 on bible.helloao.org's catalog), fetched a chapter at a time from
 * bible.helloao.org and kept on the phone. Sources and licenses: docs/study-notes.md.
 */

/** The commentaries the study sheet offers, in tab order after Tyndale's notes. */
enum class Commentary(
    /** bible.helloao.org's id, as in `/api/c/<id>/<BOOK>/<chapter>.json`. */
    val apiId: String,
    /** Its name on the tab (a proper name, so never translated). */
    val shortName: String,
    /** Its full name in the credit, as bible.helloao.org's catalog gives it. */
    val fullName: String,
    /** Its notes start with the words they're on, then "--": "born again--or, as it were…". */
    val lemmaDashes: Boolean
) {
    MATTHEW_HENRY("matthew-henry", "Matthew Henry", "Matthew Henry Bible Commentary", lemmaDashes = false),
    JAMIESON_FAUSSET_BROWN(
        "jamieson-fausset-brown",
        "Jamieson-Fausset-Brown",
        "Jamieson-Fausset-Brown Bible Commentary",
        lemmaDashes = true
    );

    companion object {
        /** The commentary stored as [apiId], or null for Tyndale's notes (nothing stored, or one no longer offered). */
        fun fromApiId(apiId: String?): Commentary? = entries.find { it.apiId == apiId }
    }
}

/**
 * A commentary's note that starts at [startVerse] and runs to [endVerse], the verse before the
 * next note, or to the chapter's end when [endVerse] is null. Matthew Henry writes on sections
 * ("John 3:1-21" as one note at verse 1); Jamieson-Fausset-Brown mostly verse by verse, skipping
 * some, so a note at 6 followed by one at 9 is on 6–8.
 */
data class CommentarySection(val startVerse: Int, val endVerse: Int?, val text: String) {
    fun contains(verse: Int): Boolean = verse >= startVerse && (endVerse == null || verse <= endVerse)
}

/**
 * One chapter of a commentary. [introduction] is what bible.helloao.org puts before the first
 * verse's note: Matthew Henry's outline of the chapter, or Jamieson-Fausset-Brown's heading and
 * note on verse 1 (its notes there start at verse 2), so it stands for verses 1 to
 * [introductionEnd] when that isn't null.
 */
data class CommentaryChapter(val introduction: String?, val sections: List<CommentarySection>) {
    /** The last verse the introduction covers, or null when it's an outline of the whole chapter. */
    val introductionEnd: Int?
        get() = sections.firstOrNull()?.startVerse?.takeIf { it > 1 }?.minus(1)
}

/** What the sheet shows for a selection: the introduction when it covers a selected verse, and the notes on them. */
data class CommentaryPassage(val introduction: String?, val sections: List<CommentarySection>) {
    val isEmpty: Boolean get() = introduction == null && sections.isEmpty()
}

object CommentaryMatching {

    /**
     * Every note in [chapter] that covers any of [verses] (which needn't be consecutive), plus the
     * introduction when it stands for one of them. A chapter's notes always run to its end, so
     * a selection is only left empty when the chapter has no notes at all.
     */
    fun passage(chapter: CommentaryChapter, verses: Collection<Int>): CommentaryPassage {
        if (verses.isEmpty()) return CommentaryPassage(null, emptyList())
        val introEnd = chapter.introductionEnd
        val intro = chapter.introduction?.takeIf {
            // No notes at all: the introduction is all there is on any verse.
            chapter.sections.isEmpty() || (introEnd != null && verses.any { v -> v <= introEnd })
        }
        return CommentaryPassage(intro, chapter.sections.filter { section -> verses.any(section::contains) })
    }

    /** Whether [passage] already shows all of [chapter], so "Read the whole chapter" would add nothing. */
    fun showsWholeChapter(passage: CommentaryPassage, chapter: CommentaryChapter): Boolean =
        passage.sections.size == chapter.sections.size && (chapter.introduction == null || passage.introduction != null)
}

/** bible.helloao.org's answer isn't a commentary chapter the app can read. */
class CommentaryFormatException(message: String) : Exception(message)

/**
 * Reads bible.helloao.org's chapter JSON (checked 2026-12-23 on both commentaries):
 * `{"chapter": {"number": 3, "introduction": "…", "content": [{"type": "verse", "number": 1,
 * "content": ["…"]}]}}`. Only `verse` items with text count; anything else is skipped.
 */
object CommentaryJson {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): CommentaryChapter {
        val root = try {
            json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw CommentaryFormatException("Not a commentary chapter: ${e.message}")
        }
        val chapter = root["chapter"] as? JsonObject ?: throw CommentaryFormatException("No chapter")
        val starts = (chapter["content"] as? JsonArray).orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            if ((obj["type"] as? JsonPrimitive)?.contentOrNull != "verse") return@mapNotNull null
            val number = (obj["number"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } ?: return@mapNotNull null
            val text = (obj["content"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                .joinToString("\n")
                .trim()
            if (text.isEmpty()) null else number to markCutShort(text)
        }
            // In verse order, one note per verse (a repeat joins the one before).
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .map { (verse, texts) -> verse to texts.joinToString("\n") }

        val sections = starts.mapIndexed { index, (verse, text) ->
            CommentarySection(verse, starts.getOrNull(index + 1)?.first?.minus(1), text)
        }
        val intro = (chapter["introduction"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        return CommentaryChapter(intro, sections)
    }

    /**
     * The books' introductions (#595), by USFM code, from `/api/c/<id>/books.json` (checked
     * 2026-12-28 on both commentaries): `{"books": [{"id": "GEN", "introduction": "…"}]}`. Books
     * without one are left out.
     */
    fun parseBookIntroductions(body: String): Map<String, String> {
        val root = try {
            json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw CommentaryFormatException("Not a list of books: ${e.message}")
        }
        val books = root["books"] as? JsonArray ?: throw CommentaryFormatException("No books")
        return books.mapNotNull { item ->
            val book = item as? JsonObject ?: return@mapNotNull null
            val code = (book["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val text = (book["introduction"] as? JsonPrimitive)?.contentOrNull?.let(::cleanIntroduction).orEmpty()
            if (text.isEmpty()) null else code to text
        }.toMap()
    }

    /**
     * Takes out what isn't the commentary's own text: the "Next: Genesis Chapter 1" that ends
     * every Jamieson-Fausset-Brown introduction, left from the website it was copied from, and a
     * paragraph given twice (Matthew Henry's whole introduction to Numbers is).
     */
    private fun cleanIntroduction(text: String): String =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() && !NEXT_PAGE.matches(it) }.distinct()
            .joinToString("\n").let { if (it.isEmpty()) it else markCutShort(it) }

    private val NEXT_PAGE = Regex("""Next: .{1,40} Chapter \d+""")

    /**
     * bible.helloao.org stores a note in at most about 32,700 characters, so Matthew Henry's longest
     * sections (John 3:1–21, Matthew 5:3–12) stop mid-word there (checked 2026-12-23: 4 of 82
     * sampled). Such a note gets "…", so it doesn't look like the app lost the rest.
     */
    internal fun markCutShort(text: String): String =
        if (text.length >= CUT_LENGTH && (text.last().isLetterOrDigit() || text.last() in ",;:-")) "$text…" else text

    private const val CUT_LENGTH = 32_000
}

/**
 * Turns a commentary's plain text into the study sheet's small markup ([StudyMarkup]), so it reads
 * like Tyndale's notes: a paragraph per line, a line in capitals as a heading, the words a
 * Jamieson-Fausset-Brown note is on in bold, and Bible references ("Joh 3:16", "Co1 13:4-7",
 * "(Mat. 5:1-16)") as links that open the reader. Everything else is text, escaped, so nothing in
 * the source can become markup.
 */
object CommentaryText {

    /**
     * A book's introduction (#595). Its "--" is a dash in running text more often than in the
     * verse notes ("…an inroad of locusts--the harbinger…"), so only words in capitals before it
     * ("DESIGN OF THE BOOK.--") are set in bold; and Matthew Henry's title line is a heading.
     */
    fun introductionMarkup(text: String, lemmaDashes: Boolean): String = buildString {
        text.lines().forEach { line ->
            if (isIntroductionTitle(line)) {
                append("<h>").append(inline(line.trim())).append("</h>")
            } else {
                append(toMarkup(line, lemmaDashes, lemmaInCapitals = true))
            }
        }
    }

    /**
     * The start of an introduction, for About this book's collapsed view, which shows a few lines:
     * enough paragraphs to fill them, without the title ("An Exposition, with Practical
     * Observations, of…"), which would take up half of them.
     */
    fun introductionStart(text: String): String {
        val paragraphs = text.lines().filterNot(::isIntroductionTitle)
        var length = 0
        return paragraphs.takeWhile { line -> (length < START_LENGTH).also { length += line.length } }.joinToString("\n")
    }

    private fun isIntroductionTitle(line: String): Boolean =
        line.length <= 160 && line.trim().startsWith("An Exposition, with", ignoreCase = true)

    /** More characters than the collapsed view's lines hold, at any width. */
    private const val START_LENGTH = 800

    fun toMarkup(text: String, lemmaDashes: Boolean, lemmaInCapitals: Boolean = false): String = buildString {
        // Its other "--" are dashes too ("more here--but"), set as one.
        fun dashes(part: String) = if (lemmaDashes) part.replace("--", "—") else part
        text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val lemma = if (lemmaDashes) {
                LEMMA.find(line)?.takeIf { !lemmaInCapitals || CAPITALS_END.containsMatchIn(it.groupValues[1]) }
            } else {
                null
            }
            when {
                isHeading(line) -> append("<h>").append(inline(dashes(line))).append("</h>")
                lemma != null -> {
                    append("<p><b>").append(inline(dashes(lemma.groupValues[1].trim()))).append("</b> — ")
                        .append(inline(dashes(line.substring(lemma.range.last + 1).trim()))).append("</p>")
                }
                else -> append("<p>").append(inline(dashes(line))).append("</p>")
            }
        }
    }

    /** "THE CREATION OF HEAVEN AND EARTH. (Gen 1:1-2)": mostly capitals, short, not just a word. */
    private fun isHeading(line: String): Boolean {
        if (line.length > 160) return false
        val letters = line.substringBefore('(').filter { it.isLetter() }
        return letters.length >= 6 && letters.all { it.isUpperCase() }
    }

    /** Escapes [text] and links its references. */
    private fun inline(text: String): String = buildString {
        var index = 0
        for (match in REFERENCE.findAll(text)) {
            val bookId = BOOKS[match.groupValues[1].lowercase()] ?: continue
            val chapter = match.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val verse = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 } ?: continue
            append(escape(text.substring(index, match.range.first)))
            append("<a href=\"ref:$bookId.$chapter.$verse\">").append(escape(match.value)).append("</a>")
            index = match.range.last + 1
        }
        append(escape(text.substring(index)))
    }

    private fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** The words a note is on, up to its first "--", if that comes early in the line. */
    private val LEMMA = Regex("""^(.{1,120}?)\s*--""")
    private val CAPITALS_END = Regex("""\p{Lu}{3}[.?]?$""")

    /**
     * A book (e-Sword style "Co1", or "1Co", "Mat.", "John"), a chapter and a verse, and an
     * optional range ("-21", "-2:7"), which is linked as a whole but opens at its first verse.
     */
    private val REFERENCE = Regex("""(?<![\p{L}\d])([1-3]?\p{L}{2,4}[1-3]?)\.? (\d{1,3}):(\d{1,3})(?:\s?[-–]\s?\d{1,3}(?::\d{1,3})?)?""")

    /**
     * The abbreviations the two commentaries use (collected 2026-12-23 from 28 chapters of each),
     * plus the usual ones, lowercase, by book id. Only these become links: an unknown word before
     * "3:16" stays text.
     */
    private val BOOKS: Map<String, Int> = listOf(
        1 to "gen", 2 to "exo exod ex", 3 to "lev", 4 to "num", 5 to "deu deut", 6 to "jos josh",
        7 to "jdg judg", 8 to "rut rth ruth", 9 to "sa1 1sa 1sam", 10 to "sa2 2sa 2sam",
        11 to "kg1 1ki 1kg 1kgs", 12 to "kg2 2ki 2kg 2kgs", 13 to "ch1 1ch 1chr", 14 to "ch2 2ch 2chr",
        15 to "ezr ezra", 16 to "neh", 17 to "est esth", 18 to "job", 19 to "psa ps pss",
        20 to "pro prov", 21 to "ecc eccl", 22 to "sol son sng song", 23 to "isa", 24 to "jer",
        25 to "lam", 26 to "eze ezk ezek", 27 to "dan", 28 to "hos", 29 to "joe joel jol",
        30 to "amo amos", 31 to "oba obad", 32 to "jon jonah", 33 to "mic", 34 to "nah nam",
        35 to "hab", 36 to "zep zeph", 37 to "hag", 38 to "zac zec zech", 39 to "mal",
        40 to "mat matt", 41 to "mar mrk mark", 42 to "luk luke", 43 to "joh john jhn",
        44 to "act acts", 45 to "rom", 46 to "co1 1co 1cor", 47 to "co2 2co 2cor", 48 to "gal",
        49 to "eph", 50 to "phi php phil", 51 to "col", 52 to "th1 1th 1thess", 53 to "th2 2th 2thess",
        54 to "ti1 1ti 1tim", 55 to "ti2 2ti 2tim", 56 to "tit", 57 to "plm phm phlm", 58 to "heb",
        59 to "jam jas", 60 to "pe1 1pe 1pet", 61 to "pe2 2pe 2pet", 62 to "jo1 1jo 1jn",
        63 to "jo2 2jo 2jn", 64 to "jo3 3jo 3jn", 65 to "jde jud jude", 66 to "rev"
    ).flatMap { (id, names) -> names.split(' ').map { it to id } }.toMap()
}
