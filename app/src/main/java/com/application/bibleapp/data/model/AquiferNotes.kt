package com.application.bibleapp.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

/*
 * Reads Aquifer Open Study Notes' files (#613; docs/study-notes.md) into what the app's study
 * notes database holds. Only the layout changes, never the words: Aquifer's HTML becomes
 * [StudyMarkup]'s few tags, its reference tags become links the app follows, and each note starts
 * with its verses in bold, as Tyndale's do.
 */

/** A note, introduction or article in Aquifer's JSON; the fields the app doesn't use are left out. */
@Serializable
data class AquiferItem(
    @SerialName("content_id") val contentId: String,
    @SerialName("reference_id") val referenceId: Long,
    val title: String = "",
    val content: String = "",
    val associations: Associations = Associations()
) {
    @Serializable
    data class Associations(val passage: List<Passage> = emptyList())

    /** Verses as BBCCCVVV: 43003016 is John 3:16. */
    @Serializable
    data class Passage(@SerialName("start_ref") val start: String, @SerialName("end_ref") val end: String)

    /** The first passage, which is what a note is on; null when it isn't one the app knows. */
    fun range(): Pair<Int, StudyRange>? {
        val passage = associations.passage.firstOrNull() ?: return null
        val start = AquiferVerse.parse(passage.start) ?: return null
        val end = AquiferVerse.parse(passage.end)?.takeIf { it.bookId == start.bookId } ?: start
        return start.bookId to StudyRange(start.chapter, start.verse, end.chapter, end.verse)
    }
}

/** A verse as Aquifer writes it, "43003016"; [verse] is 0 for a whole chapter. */
data class AquiferVerse(val bookId: Int, val chapter: Int, val verse: Int) {
    companion object {
        fun parse(code: String): AquiferVerse? {
            if (code.length != 8 || !code.all { it in '0'..'9' }) return null
            return AquiferVerse(code.substring(0, 2).toInt(), code.substring(2, 5).toInt(), code.substring(5).toInt())
                .takeIf { it.bookId in 1..66 && it.chapter > 0 }
        }
    }
}

/**
 * Where each of Aquifer's articles goes, from assets/study/aquifer_articles.tsv: its id, place and
 * books are those of the same article in Tyndale's file, so one with no translation can open in
 * English. Built by .github/scripts/build_study_article_table.py.
 */
data class AquiferArticlePlace(
    val referenceId: Long,
    /** Aquifer's id for the English article: links to one it hasn't translated use this. */
    val englishContentId: String,
    val articleId: Long,
    val bookId: Int,
    val range: StudyRange,
    val books: List<Int>
) {
    companion object {
        fun parseTable(table: String): List<AquiferArticlePlace> = table.lineSequence().filter { it.isNotBlank() }.map { line ->
            val (reference, english, article, place, books) = line.trim().split('\t')
            val at = place.split('.').map { it.toInt() }
            AquiferArticlePlace(
                reference.toLong(), english, article.toLong(), at[0],
                StudyRange(at[1], at[2], at[3], at[4]),
                books.split(',').map { it.toInt() }
            )
        }.toList()
    }
}

object AquiferNotes {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<AquiferItem> = json.decodeFromString(text)

    /** The study Bible's order: by where a note starts, one on a whole section before those on its verses. */
    val studyOrder: Comparator<Pair<AquiferItem, StudyRange>> = compareBy(
        { it.second.startChapter }, { it.second.startVerse }, { -it.second.endChapter }, { -it.second.endVerse }
    )

    /** [item]'s body opened by its verses in bold and linked, as in Tyndale's: only its title says them. Null for an empty note. */
    fun noteMarkup(item: AquiferItem, bookId: Int, range: StudyRange): String? {
        val body = markup(item.content).ifEmpty { return null }
        val label = "<b><a href=\"ref:$bookId.${range.startChapter}.${range.startVerse}\">${range.label()}</a></b> "
        return if (body.startsWith("<p>")) "<p>$label${body.removePrefix("<p>")}" else "<p>$label</p>$body"
    }

    /** A paragraph that is all underlined is a subhead in Aquifer's articles ("Passages for further study"). */
    private val UNDERLINED = Regex("""<p[^>]*>\s*<u>((?:(?!</?u>|</p>).)*)</u>\s*</p>""", RegexOption.DOT_MATCHES_ALL)

    /** The links [markup] leaves for [linked]: Aquifer's own id for the item they go to. */
    private const val CONTENT = "content:"
    private val CONTENT_LINK = Regex("""<a href="$CONTENT([^"]*)">(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)

    fun hasContentLinks(markup: String) = "\"$CONTENT" in markup

    /**
     * Aquifer's [html] as [StudyMarkup], its links to other items still waiting for [linked]. Read
     * by hand rather than with regular expressions: a language has 40 MB of it to turn over on the
     * phone, and Android's are many times slower.
     */
    fun markup(html: String): String {
        val source = if ("<u>" in html) UNDERLINED.replace(html) { "<h3>${it.groupValues[1]}</h3>" } else html
        val result = StringBuilder(source.length)
        val text = StringBuilder()
        var block = "p"
        // What a closing </data> closes: a link, or nothing when it couldn't be followed.
        val links = ArrayDeque<Boolean>()

        fun flush() {
            val content = withoutEmptyEmphasis(text.toString()).trim { it.isWhitespace() || it == '\u200B' }
            if (content.isNotEmpty()) result.append('<').append(block).append('>').append(content).append("</").append(block).append('>')
            text.clear()
        }

        var index = 0
        while (index < source.length) {
            val open = source.indexOf('<', index).let { if (it < 0) source.length else it }
            appendText(source, index, open, text)
            if (open == source.length) break
            val close = source.indexOf('>', open)
            if (close < 0) break // cut short inside a tag
            index = close + 1
            val closing = source.startsWith("</", open)
            val nameStart = if (closing) open + 2 else open + 1
            var nameEnd = nameStart
            while (nameEnd < close && source[nameEnd].isLetterOrDigit()) nameEnd++
            when (val name = source.substring(nameStart, nameEnd).lowercase(Locale.ROOT)) {
                "p", "div", "blockquote", "pre" -> flush() // inside a list item it's still the list item
                "li", "ul", "ol" -> {
                    flush()
                    block = if (name == "li" && !closing) "li" else "p"
                }
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    flush()
                    block = if (closing) "p" else "h"
                }
                "em", "i" -> text.append(if (closing) "</i>" else "<i>")
                "strong", "b" -> text.append(if (closing) "</b>" else "<b>")
                "br" -> appendSpace(text)
                "data" -> if (closing) {
                    if (links.removeLastOrNull() == true) text.append("</a>")
                } else {
                    val target = target(source.substring(nameEnd, close))
                    links.addLast(target != null)
                    if (target != null) text.append("<a href=\"").append(target).append("\">")
                }
                else -> Unit // the words stay, the tag goes
            }
        }
        flush()
        return result.toString()
    }

    /** [markup] with its links to other items pointed at the app's own ([resolve] a content id), or left as text. */
    fun linked(markup: String, resolve: (contentId: String) -> String?): String = CONTENT_LINK.replace(markup) { match ->
        val target = resolve(match.groupValues[1])
        if (target == null) match.groupValues[2] else "<a href=\"$target\">${match.groupValues[2]}</a>"
    }

    private fun target(attributes: String): String? = when (attribute(attributes, "class")) {
        "bible-ref" -> attribute(attributes, "data-start-ref")?.let { AquiferVerse.parse(it) }?.let {
            if (it.verse > 0) "ref:${it.bookId}.${it.chapter}.${it.verse}" else "ref:${it.bookId}.${it.chapter}"
        }
        "resource-ref" -> attribute(attributes, "data-content-id")
            ?.takeIf { id -> id.isNotEmpty() && id.all { it in '0'..'9' } }?.let { "$CONTENT$it" }
        else -> null
    }

    private fun attribute(attributes: String, name: String): String? {
        val key = " $name=\""
        val start = attributes.indexOf(key).takeIf { it >= 0 }?.plus(key.length) ?: return null
        val end = attributes.indexOf('"', start)
        return if (end < 0) null else attributes.substring(start, end)
    }

    private fun withoutEmptyEmphasis(text: String): String =
        if ("></" !in text && "> </" !in text) text else EMPTY_EMPHASIS.replace(text, "")

    private val EMPTY_EMPHASIS = Regex("""<([bi])>\s*</\1>""")

    /** [source] from [start] to [end] as escaped text on the end of [out], runs of spaces as one. */
    private fun appendText(source: String, start: Int, end: Int, out: StringBuilder) {
        var index = start
        while (index < end) {
            val char = source[index]
            if (char == '&') {
                val stop = source.indexOf(';', index)
                val meant = if (stop in (index + 2)..minOf(index + 9, end - 1)) entity(source.substring(index + 1, stop)) else null
                if (meant != null) {
                    index = stop + 1
                    // What follows decides whether a no-break space stays one.
                    if (meant == "\u00A0") appendNoBreak(out, source.getOrNull(index)) else meant.forEach { appendChar(it, out) }
                    continue
                }
            }
            index++
            if (char == '\u00A0') appendNoBreak(out, source.getOrNull(index)) else appendChar(char, out)
        }
    }

    private fun appendChar(char: Char, out: StringBuilder) {
        when (char) {
            ' ', '\t', '\r', '\n' -> appendSpace(out)
            '&' -> out.append("&amp;")
            '<' -> out.append("&lt;")
            '>' -> out.append("&gt;")
            '"' -> out.append("&quot;")
            else -> out.append(char)
        }
    }

    private fun appendSpace(out: StringBuilder) {
        if (out.isEmpty() || out.last() != ' ') out.append(' ')
    }

    /** A no-break space French needs, by its punctuation, stays; the rest are leftovers from an editor. */
    private fun appendNoBreak(out: StringBuilder, next: Char?) {
        if (next != null && next in ":;!?»" || out.isNotEmpty() && out.last() == '«') out.append('\u00A0') else appendSpace(out)
    }

    private fun entity(name: String): String? = when (name) {
        "amp" -> "&"
        "lt" -> "<"
        "gt" -> ">"
        "quot" -> "\""
        "apos" -> "'"
        "nbsp" -> "\u00A0"
        "shy" -> "" // a place to break a word, which the phone finds itself
        else -> when {
            name.startsWith("#x") -> name.drop(2).toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> null
        }?.takeIf { Character.isValidCodePoint(it) }?.let { String(Character.toChars(it)) }
    }
}
