package com.application.bibleapp.utils

import java.io.File
import java.util.Locale

/** A catalog language code (ISO 639-3, like "spa", or a two-letter one) as a Locale: for reading a
 *  verse aloud, and for hyphenating a version's text in its own language (#439). */
fun localeForLanguageCode(languageCode: String?): Locale? {
    val code = languageCode?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
    val language = when (code) {
        "cmn", "zho", "chi" -> "zh"
        "tgl", "fil" -> "fil"
        else -> if (code.length == 2) code
        else Locale.getISOLanguages().firstOrNull { runCatching { Locale(it).isO3Language }.getOrNull() == code } ?: return null
    }
    return Locale(language)
}

/** Languages whose lines justify evenly with no hyphenation: they can break between characters. */
private val JUSTIFY_WITHOUT_HYPHENS = setOf("zh", "ja", "ko")

/**
 * Whether justified text in [language] (a two-letter code) spaces evenly (#439): it either breaks
 * between characters (Chinese, Japanese, Korean) or Android has hyphenation patterns for it, given as
 * the file names in `/system/usr/hyphen-data` ("hyph-es.hyb", "hyph-de-1996.hyb"). Without them a
 * phone-width justified line can leave wide gaps (Indonesian, Swahili, Filipino on Android 16), so the
 * reader sets those left-aligned.
 */
fun justifiesEvenly(language: String, patternFiles: Collection<String>): Boolean {
    val code = language.lowercase(Locale.ROOT)
    if (code in JUSTIFY_WITHOUT_HYPHENS) return true
    return patternFiles.any { it.startsWith("hyph-$code.") || it.startsWith("hyph-$code-") }
}

/** The phone's hyphenation pattern files, read once. Empty if the folder can't be read, which only
 *  means justified text falls back to left-aligned. */
val systemHyphenationPatterns: List<String> by lazy {
    runCatching { File("/system/usr/hyphen-data").list()?.filter { it.endsWith(".hyb") } }.getOrNull().orEmpty()
}
