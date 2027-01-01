package com.application.bibleapp.utils

import java.text.Normalizer

/**
 * [BookAbbreviations] for names that aren't in Latin, Greek or Cyrillic letters (#691): Hindi,
 * Arabic, Thai, Tamil, Japanese and the like. They used to stay whole, and a long one was hidden
 * in the reader's pill, which then looked like a chapter of the same book.
 *
 * The same idea as for Latin names: the book's number, then the start of its main word. Many of
 * these Bibles name a book with a whole phrase ("The letter of Paul the Apostle to the people of
 * Rome", "First letter to the Corinthians"), so the words that don't say which book it is are
 * skipped, and a number written as a word becomes a digit. Words as in helloao's book lists,
 * checked 2027-01-01; a phrase with other words is cut at its first word.
 */
internal object OtherScriptAbbreviations {

    fun abbreviate(bookId: Int, name: String): String {
        val clean = name.filterNot { it in INVISIBLE }.trim()
        val scripts = clean.filter { it.isLetter() }.map { Character.UnicodeScript.of(it.code) }
        return when {
            scripts.any { it in KANA } || JAPANESE_NUMBER_WORD.containsMatchIn(clean) -> japanese(clean)
            // Korean and Chinese: short already, and BookAbbreviations has the long ones.
            scripts.any { it in HAN_AND_HANGUL } -> clean
            else -> spaced(bookId, clean, scripts.firstOrNull())
        }
    }

    // --- Japanese: "コリント人への第一の手紙" → "1コリ" ---

    private fun japanese(name: String): String {
        if (name.length <= JAPANESE_WHOLE_MAX) return name
        // "John's Revelation": without this it would be cut to "John".
        if (name.endsWith(JAPANESE_REVELATION)) return JAPANESE_REVELATION
        val number = JAPANESE_NUMBERS.entries.firstOrNull { it.key in name }
        val core = name.replace(JAPANESE_NUMBER_WORD, "")
        // "サムエル記上", "歴代志下" keep the volume mark Japanese readers know them by.
        val volume = core.last().takeIf { it == '上' || it == '下' }?.toString().orEmpty()
        val word = core.substringBefore('の').substringBefore("による")
            .substringBefore("人へ").substringBefore("への").substringBefore("ヘの")
        val room = if (number != null || volume.isNotEmpty()) 2 else 3
        // A small kana or a long-vowel mark belongs to the one before it ("フィレ", "ローマ").
        var end = minOf(room, word.length)
        while (end < word.length && word[end] in JAPANESE_ATTACHED) end++
        return number?.value.orEmpty() + word.take(end) + volume
    }

    // --- Scripts written with spaces or without any: everything else ---

    private fun spaced(bookId: Int, name: String, script: Character.UnicodeScript?): String {
        // Some Arabic names use the old "presentation form" letters; these are the plain ones.
        val text = if (script == Character.UnicodeScript.ARABIC) {
            Normalizer.normalize(name, Normalizer.Form.NFKC)
        } else {
            name
        }
        val leading = LEADING_NUMBER.find(text)
        val trailing = if (leading == null) TRAILING_NUMBER.find(text) else null
        var number = leading?.groupValues?.get(1)
        var body = when {
            leading != null -> text.substring(leading.range.last + 1)
            trailing != null -> text.substring(0, trailing.range.first)
            else -> text
        }

        val numberedBook = number == null && trailing == null && bookId in NUMBERED_BOOKS
        if (numberedBook) {
            ORDINALS_INSIDE.entries.firstOrNull { it.key in body }?.let { (ordinal, digit) ->
                number = digit
                body = body.substringBefore(ordinal)
            }
        }
        val words = body.split(' ').filter { it.isNotEmpty() }
        val skipped = FILLERS + BOOK_FILLERS[bookId].orEmpty()
        val kept = words.filter { word ->
            val key = key(word)
            val ordinal = if (numberedBook) ORDINALS[key] else null
            if (ordinal != null && number == null) number = ordinal
            ordinal == null && key !in skipped
        }

        var word = mainWord(kept.firstOrNull() ?: words.firstOrNull() ?: text)
        for (prefix in PREFIXES + BOOK_PREFIXES[bookId].orEmpty()) {
            if (word.length > prefix.length + 1 && word.startsWith(prefix)) word = word.removePrefix(prefix)
        }
        word = word.dropWhile(::isJoiner)
        val suffix = trailing?.groupValues?.get(1)
        val short = cut(word, script, numbered = number != null || suffix != null)
        return listOfNotNull(number, short, suffix).joinToString(" ")
    }

    /** [word] up to its first punctuation mark. */
    private fun mainWord(word: String): String =
        word.dropWhile { !it.isLetter() }
            .takeWhile { it.isLetter() || isMark(it) || isJoiner(it) || it in INSIDE_WORDS }
            .trimEnd { it in INSIDE_WORDS }
            .ifEmpty { word }

    /** [word] without vowel points and final punctuation, so "رِسَالَةُ" is found as "رسالة". */
    private fun key(word: String): String =
        if (word.any { Character.UnicodeScript.of(it.code) in POINTED }) {
            word.filter { it.isLetter() }.replace('ٱ', 'ا').replace('أ', 'ا').replace('إ', 'ا')
        } else {
            word.trimEnd { !it.isLetter() && !isMark(it) }
        }

    private fun cut(word: String, script: Character.UnicodeScript?, numbered: Boolean): String {
        val number = if (numbered) NUMBER_WIDTH else 0
        if (width(word) + number <= WHOLE_MAX) return word
        // "التكوين" → "تكوين": the article says nothing about which book it is.
        val article = if (script == Character.UnicodeScript.ARABIC) ARABIC_ARTICLE.find(word) else null
        val rest = if (article != null) word.substring(article.range.last + 1) else word
        if (width(rest) + number <= WHOLE_MAX) return rest

        val short = StringBuilder()
        var used = number
        for (cluster in clusters(rest)) {
            val next = width(cluster)
            if (short.isNotEmpty() && used + next > CUT_MAX) break
            short.append(cluster)
            used += next
        }
        return short.trimEnd { it in INSIDE_WORDS }.toString()
    }

    /**
     * [word] in the pieces a reader sees as one character, never to be split: a letter with its
     * marks, an Indic conjunct ("स्स"), a Thai or Lao vowel written before its consonant ("เธ") or
     * one that needs the consonant after it ("จฉัย"), and a whole Tibetan syllable. By hand rather than with BreakIterator, which splits conjuncts before Android 15
     * and those vowels always.
     */
    internal fun clusters(word: String): List<String> {
        val result = mutableListOf<StringBuilder>()
        for (ch in word) {
            val before = result.lastOrNull()?.last()
            val joins = before != null &&
                (isMark(ch) || isJoiner(ch) || ch in THAI_LAO_FOLLOWING || before in THAI_LAO_JOINING_NEXT ||
                    isStacker(before) || (isJoiner(before) && result.last().any(::isStacker)) ||
                    ch in TSHEG || (isTibetan(ch) && before !in TSHEG))
            if (joins) result.last().append(ch) else result += StringBuilder().append(ch)
        }
        return result.map { it.toString() }
    }

    /** About how wide [text] is, in hundredths of its font size: marks above or below a letter
     *  take no room, vowel signs beside it and the second half of a conjunct about half. */
    private fun width(text: String): Int {
        var total = 0
        text.forEachIndexed { i, ch ->
            val script = Character.UnicodeScript.of(ch.code)
            val letter = LETTER_WIDTHS[script] ?: LETTER_WIDTH
            total += when {
                isJoiner(ch) || ch in INSIDE_WORDS -> 0
                Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> 0
                Character.getType(ch) == Character.COMBINING_SPACING_MARK.toInt() ->
                    if (script in WIDE_MARKS) letter else letter / 2
                text.take(i).trimEnd(::isJoiner).lastOrNull()?.let(::isStacker) == true -> letter / 2
                else -> letter
            }
        }
        return total
    }

    private fun isTibetan(ch: Char) = Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.TIBETAN

    private fun isMark(ch: Char): Boolean = when (Character.getType(ch).toByte()) {
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true
        else -> false
    }

    /** Zero-width joiner and non-joiner: they shape the letters around them, so they stay. */
    private fun isJoiner(ch: Char): Boolean = ch == '\u200C' || ch == '\u200D'

    /** A virama that joins the next consonant to this one. Tamil's (U+0BCD) is left out: it only
     *  silences its own letter. */
    private fun isStacker(ch: Char): Boolean = ch in STACKERS

    private val STACKERS = setOf(
        '\u094D', '\u09CD', '\u0A4D', '\u0ACD', '\u0B4D', '\u0C4D', '\u0CCD', '\u0D4D', '\u0DCA',
        '\u1039', '\u17D2'
    )

    /** Zero-width spaces some Thai and Burmese Bibles put between syllables (even between a
     *  letter and its mark), word joiners and direction marks. */
    private val INVISIBLE = setOf(
        '\u200B', '\u2060', '\uFEFF', '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E'
    )

    /** Marks between letters of one word: the Hebrew geresh and the Tibetan syllable mark. */
    private val TSHEG = setOf('\u0F0B', '\u0F0C')
    private val INSIDE_WORDS = TSHEG + setOf('\'', '\u05F3')

    private val THAI_LAO_JOINING_NEXT =
        (('\u0E40'..'\u0E44') + ('\u0EC0'..'\u0EC4') + listOf('\u0E31', '\u0EB1')).toSet()
    private val THAI_LAO_FOLLOWING = setOf('\u0E30', '\u0E32', '\u0E33', '\u0EB0', '\u0EB2', '\u0EB3')

    private val KANA = setOf(Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA)
    private val HAN_AND_HANGUL = setOf(Character.UnicodeScript.HAN, Character.UnicodeScript.HANGUL)

    /** Scripts with vowel points that not every Bible writes. */
    private val POINTED = setOf(
        Character.UnicodeScript.ARABIC, Character.UnicodeScript.HEBREW, Character.UnicodeScript.SYRIAC
    )

    /** Scripts whose vowel signs beside a letter are as wide as a letter. */
    private val WIDE_MARKS = setOf(
        Character.UnicodeScript.TAMIL, Character.UnicodeScript.MALAYALAM,
        Character.UnicodeScript.SINHALA, Character.UnicodeScript.MYANMAR
    )

    /** A letter's usual width in hundredths of the font size, measured with Android's Noto fonts
     *  over every book name in helloao's lists (most letters are at or under it). */
    private const val LETTER_WIDTH = 65
    private val LETTER_WIDTHS = mapOf(
        Character.UnicodeScript.ARABIC to 50, Character.UnicodeScript.HEBREW to 50,
        Character.UnicodeScript.THAI to 60, Character.UnicodeScript.LAO to 60,
        Character.UnicodeScript.TAMIL to 80, Character.UnicodeScript.MALAYALAM to 80,
        Character.UnicodeScript.TELUGU to 80, Character.UnicodeScript.KANNADA to 80,
        Character.UnicodeScript.SINHALA to 80, Character.UnicodeScript.MYANMAR to 80
    )

    /** The pill has 36 dp for the name, 400 hundredths at its smallest size (9 dp). A name that
     *  fits with some room stays whole; one that must be cut is cut a little shorter. */
    private const val WHOLE_MAX = 340
    private const val CUT_MAX = 320

    /** A digit and the space after it. */
    private const val NUMBER_WIDTH = 80

    /** "1 ", "2ซา", "۱-", and with an ordinal's ending "1ኛ " (Amharic), "୧ମ " (Odia). */
    private val LEADING_NUMBER = Regex("^(\\p{Nd}\\.?)(?:(?:ኛ|ମ|ୟ|ୟ)\\s+|[\\s-]*)(?=\\p{L})")

    /** Uyghur "سامۇئىل «1»", Hebrew "שְׁמוּאֵל א". */
    private val TRAILING_NUMBER = Regex("\\s+«?(\\p{Nd}|[אב])»?$")

    private val ARABIC_ARTICLE = Regex("^[اٱ]\\p{Mn}*ل\\p{Mn}*(?=\\p{L}\\p{Mn}*\\p{L})")

    private const val JAPANESE_WHOLE_MAX = 4
    private const val JAPANESE_REVELATION = "黙示録"
    private val JAPANESE_NUMBERS = mapOf("第一" to "1", "第二" to "2", "第三" to "3")
    private val JAPANESE_NUMBER_WORD = Regex("\\s*第[一二三]")
    private val JAPANESE_ATTACHED = "ァィゥェォャュョッー".toSet()

    /** "First", "second", "third" as [key] writes them. */
    private val ORDINALS = listOf(
        // Arabic; Persian; Sorani Kurdish; Amharic; Telugu; Gujarati; Punjabi; Marathi; Odia.
        "الاول الاولى اول یەکەم ቀዳማዊ మొదటి પહેલો ਪਹਿਲੀ पहिले ପ୍ରଥମ" to "1",
        "الثاني الثانية دوم دووەم ካልዕ ካል రెండవ બીજો ਦੂਜੀ दुसरे ଦ୍ୱିତୀୟ" to "2",
        "الثالثة سوم سێیەم మూడవ ત્રીજો ਤੀਸਰੀ तिसरे ତୃତୀୟ" to "3"
    ).flatMap { (words, digit) -> words.split(' ').map { it to digit } }.toMap()

    /** Burmese and Tibetan run them into the name ("ဓမ္မရာဇဝင်ဒုတိယစောင်"), to 4 in Burmese, which
     *  counts Samuel and Kings together. */
    private val ORDINALS_INSIDE = mapOf(
        "ပဌမ" to "1", "ပဋ္ဌမ" to "1", "ပထမ" to "1", "ဒုတိယ" to "2", "တတိယ" to "3", "စတုတ္ထ" to "4",
        "དང་པོ" to "1", "གཉིས་པ" to "2", "གསུམ་པ" to "3"
    )

    /** Samuel to Chronicles, Corinthians, Thessalonians, Timothy, Peter and John. Only these have
     *  a number: "second" in Deuteronomy's Odia name is part of it ("the second account"). */
    private val NUMBERED_BOOKS = (9..14) + listOf(46, 47, 52, 53, 54, 55) + (60..64)

    /** "Letter", "gospel", "book", "Paul", "apostle", "to the people of", as [key] writes them. */
    private val FILLERS = (
        "رسالة الرسالة بولس الرسول الى اهل مؤمني انجيل الانجيل كما دونه " + // Arabic
            "אגרת סנט " + // Hebrew: "letter", "Saint"
            "ኦሪት መጽሐፈ ትንቢተ ወደ " + // Amharic: "law", "book of", "prophecy of", "to"
            "पौलाचे " + // Marathi: "Paul's"
            "ශු" // Sinhala: "St."
        ).split(' ').toSet()

    /** Lamentations "of Jeremiah" and the Revelation "of John", which are other books' names. */
    private val BOOK_FILLERS = mapOf(
        25 to setOf("યર્મિયાનો", "يەرەمىيانيڭ"),
        66 to setOf("የዮሐንስ", "యోహాను", "రాసిన", "ਯੂਹੰਨਾ", "ਦੇ")
    )

    /** The same, written together with the name: Thai "book", "song", "royal"; Lao "song";
     *  Burmese "St."; Amharic "of". */
    private val PREFIXES = listOf("หนังสือ", "เพลง", "พระราช", "ເພງ", "ရှင်", "የ")
    private val BOOK_PREFIXES = mapOf(25 to listOf("ယေရမိ"))
}
