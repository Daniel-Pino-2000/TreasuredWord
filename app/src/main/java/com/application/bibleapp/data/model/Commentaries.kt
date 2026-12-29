package com.application.bibleapp.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import com.application.bibleapp.utils.AppLanguage
import java.util.Locale

/*
 * Classic commentaries in the study sheet (#503), next to Tyndale's notes: public domain, fetched
 * a chapter at a time from bible.helloao.org and kept on the phone. Sources and licenses:
 * docs/study-notes.md.
 */

private const val PUBLIC_DOMAIN_MARK_URL = "https://creativecommons.org/publicdomain/mark/1.0/"

/** The commentaries the study sheet can offer; [forLocale] has the ones for the app's language, in tab order. */
enum class Commentary(
    /** bible.helloao.org's id, as in `/api/c/<id>/<BOOK>/<chapter>.json`. */
    val apiId: String,
    /** Its name on the tab (a proper name, so never translated). */
    val shortName: String,
    /** Its full name in the credit, as bible.helloao.org's catalog gives it. */
    val fullName: String,
    /** Its notes start with the words they're on, then "--": "born again--or, as it were…". */
    val lemmaDashes: Boolean,
    /** The app language it's written in, as in [AppLanguage.supportedTags]. */
    val language: String = ENGLISH,
    /** Where its public domain status is stated, linked in the credit. */
    val licenseUrl: String = PUBLIC_DOMAIN_MARK_URL,
    /** Its introductions to the books, for About this book (#595); without any it isn't offered there. */
    val hasIntroductions: Boolean = true,
    /** The only books it has anything on, or null to ask the site. */
    private val books: Set<Int>? = null
) {
    MATTHEW_HENRY("matthew-henry", "Matthew Henry", "Matthew Henry Bible Commentary", lemmaDashes = false),
    JAMIESON_FAUSSET_BROWN(
        "jamieson-fausset-brown",
        "Jamieson-Fausset-Brown",
        "Jamieson-Fausset-Brown Bible Commentary",
        lemmaDashes = true
    ),
    /**
     * Carl Heinrich Rieger's devotional reflections, printed 1833-1835: the only open German source
     * found (#615). Psalms, Hosea to Malachi, John 3, Acts, Romans, 1 Corinthians, Galatians to
     * Philemon and 1 Peter. Its books are known here, so the others say so offline too.
     */
    RIEGER(
        "rieger",
        "Rieger",
        "Carl Heinrich Riegers Kommentar",
        lemmaDashes = false,
        language = "de",
        licenseUrl = "https://www.crosswire.org/sword/modules/ModInfo.jsp?modName=Rieger",
        hasIntroductions = false,
        books = setOf(19) + (28..39) + (43..46) + (48..57) + 60
    );

    /** False when it's known to have nothing on [bookId]. */
    fun covers(bookId: Int): Boolean = books == null || bookId in books

    val isEnglish: Boolean get() = language == ENGLISH

    companion object {
        /**
         * What the app offers when it's shown in [locale]: a commentary in its language first, then
         * the English ones. One in another language isn't offered (#615).
         */
        fun forLocale(locale: Locale): List<Commentary> {
            val tag = AppLanguage.answerLanguageTag(locale)
            return entries.filter { it.isEnglish || it.language == tag }.sortedBy { it.isEnglish }
        }

        /** The commentary stored as [apiId], or null for Tyndale's notes (nothing stored, or one no longer offered). */
        fun fromApiId(apiId: String?): Commentary? = entries.find { it.apiId == apiId }
    }
}

private const val ENGLISH = "en"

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
                .let(HtmlEntities::decode)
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
        val intro = (chapter["introduction"] as? JsonPrimitive)?.contentOrNull?.let(HtmlEntities::decode)?.trim()?.takeIf { it.isNotEmpty() }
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
 * Rieger's umlauts come as HTML entities ("&uuml;", #615). Only whole, known ones are decoded, so
 * "&c." and a lone "&" stay as they are; the result is still plain text, escaped later like the rest.
 */
internal object HtmlEntities {

    fun decode(text: String): String =
        if ('&' !in text) text else ENTITY.replace(text) { match -> named[match.groupValues[1]] ?: number(match.groupValues[1]) ?: match.value }

    private fun number(name: String): String? {
        if (!name.startsWith("#")) return null
        val code = if (name[1] in "xX") name.drop(2).toIntOrNull(16) else name.drop(1).toIntOrNull()
        return code?.takeIf { it >= ' '.code && Character.isValidCodePoint(it) && it !in SURROGATES }?.let { String(Character.toChars(it)) }
    }

    private val ENTITY = Regex("""&(#[xX]?[0-9a-fA-F]{1,6}|[A-Za-z]{2,6});""")
    private val SURROGATES = 0xD800..0xDFFF

    private val named = mapOf(
        "auml" to "ä", "ouml" to "ö", "uuml" to "ü", "Auml" to "Ä", "Ouml" to "Ö", "Uuml" to "Ü", "szlig" to "ß",
        "lsquo" to "‘", "rsquo" to "’", "sbquo" to "‚", "ldquo" to "“", "rdquo" to "”", "bdquo" to "„",
        "ndash" to "–", "mdash" to "—", "nbsp" to "\u00A0", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\""
    )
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

    /**
     * [german] reads references as German writes them ("Römer 3,1-8", #615), sets the old
     * print's "Buß=Gebet" with a hyphen, and joins a sentence the source breaks over two lines.
     */
    fun toMarkup(text: String, lemmaDashes: Boolean, lemmaInCapitals: Boolean = false, german: Boolean = false): String = buildString {
        fun inline(part: String) =
            if (german) GermanReferences.link(part.replace(OLD_HYPHEN, "-"), ::escape) else CommentaryText.inline(part)
        // Its other "--" are dashes too ("more here--but"), set as one.
        fun dashes(part: String) = if (lemmaDashes) part.replace("--", "—") else part
        val lines = if (german) text.replace(BROKEN_SENTENCE, " ") else text
        lines.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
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

    /** A line that carries on in lowercase: "Der 3. Psalm gibt", "mit seiner eigenen Aufschrift…". */
    private val BROKEN_SENTENCE = Regex("""[ \t]*\n\s*(?=\p{Ll})""")

    private val OLD_HYPHEN = Regex("""(?<=\p{L})=(?=[\p{L} ])""")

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
    internal val BOOKS: Map<String, Int> = listOf(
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

/**
 * Bible references as Rieger's commentary writes them (#615), with a comma or a colon before the
 * verse: "Römer 3,1-8", "1. Joh. 2:4", "Offenb. 6:16-17", "Joh. 17, 3". A few are in the English
 * short forms of the file's makers ("Zec 14:14"). "Kap. 4, 10" and "V.8" name no book and stay text.
 */
internal object GermanReferences {

    fun link(text: String, escape: (String) -> String): String = buildString {
        var index = 0
        for (match in REFERENCE.findAll(text)) {
            val number = match.groups[1]
            val name = match.groups[2]!!
            val chapter = match.groupValues[3].toInt().takeIf { it > 0 } ?: continue
            val verse = match.groupValues[4].toInt().takeIf { it > 0 } ?: continue
            // The number can belong to the words before it ("im 2. Hosea 4,1"): then the book alone is the link.
            val numbered = number?.let { bookId(it.value + name.value) }
            val bookId = numbered ?: bookId(name.value) ?: continue
            val start = if (numbered != null) match.range.first else name.range.first
            append(escape(text.substring(index, start)))
            append("<a href=\"ref:$bookId.$chapter.$verse\">")
                .append(escape(text.substring(start, match.range.last + 1))).append("</a>")
            index = match.range.last + 1
        }
        append(escape(text.substring(index)))
    }

    private fun bookId(name: String): Int? = name.lowercase().let { BOOKS[it] ?: CommentaryText.BOOKS[it] }

    private val REFERENCE =
        Regex("""(?<![\p{L}\d])(?:([1-5])\.? ?)?(\p{Lu}\p{L}{1,17})\.? ?(\d{1,3}) ?[,:] ?(\d{1,3})(?: ?[-–] ?\d{1,3})?(?!\d)""")

    /** Every book name and abbreviation in Rieger's text (collected 2026-12-29 from all of it), plus the usual ones. */
    private val BOOKS: Map<String, Int> = (
        listOf(
            1 to "genesis", 2 to "exodus", 3 to "le", 4 to "nu", 6 to "josua jos", 7 to "richter richt ri",
            8 to "ruth rut", 15 to "esra esr", 16 to "nehemia nehem neh ne", 17 to "esther est", 18 to "hiob job",
            19 to "psalm psalmen ps", 20 to "sprüche sprüchw sprichw spr", 21 to "prediger pred",
            22 to "hohelied hohesl hohel hoh", 23 to "jesaja jesaj jes", 24 to "jeremia jerem jer",
            25 to "klagelieder klagel klgl", 26 to "hesekiel hesek hes ezechiel ezech ez", 27 to "daniel dan",
            28 to "hosea hos", 29 to "joel", 30 to "amos am", 31 to "obadja obad", 32 to "jona jonas jon",
            33 to "micha mich", 34 to "nahum nah", 35 to "habakuk habac hab", 36 to "zephanja zeph",
            37 to "haggai hagg hag", 38 to "sacharja sach", 39 to "maleachi mal", 40 to "matthäus matthäi matth mt",
            41 to "markus mark mk", 42 to "lukas lucas luk luc lk lu", 43 to "johannes joh",
            44 to "apostelgeschichte apostelgesch apostelg apg ac", 45 to "römer röm", 48 to "galater gal",
            49 to "epheser ephes eph", 50 to "philipper phil", 51 to "kolosser kol", 56 to "titus tit",
            57 to "philemon philem", 58 to "hebräer hebr heb ebr", 59 to "jakobus jak", 65 to "judas judä",
            66 to "offenbarung offenb offb re"
        ).flatMap { (id, names) -> names.split(' ').map { it to id } } +
            // The numbered books, by the id of the first.
            listOf(
                Triple(1, 5, "mose mos mo"), Triple(9, 2, "samuel sam"), Triple(11, 2, "könige kön kö"),
                Triple(13, 2, "chronika chronik chron"), Triple(46, 2, "korinther korinth kor"),
                Triple(52, 2, "thessalonicher thess"), Triple(54, 2, "timotheus tim"),
                Triple(60, 2, "petrus petri petr"), Triple(62, 3, "johannes joh")
            ).flatMap { (first, count, names) ->
                names.split(' ').flatMap { name -> (0 until count).map { "${it + 1}$name" to first + it } }
            }
        ).toMap()
}
