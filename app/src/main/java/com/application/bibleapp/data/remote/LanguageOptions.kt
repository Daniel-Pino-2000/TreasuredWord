package com.application.bibleapp.data.remote

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.utils.TextUtils.normalizeForSearch
import java.text.Collator
import java.util.Locale

/**
 * One row of the version picker's language sheet (#485): the language's own name ("Deutsch"),
 * its name in the app's language ("German"), the catalog's English name (also searched), and how
 * many versions the catalog has in it.
 */
data class LanguageOption(
    val code: String,
    val ownName: String,
    val appLanguageName: String,
    val englishName: String,
    val versionCount: Int
) {
    /** The app-language name is shown under the own name only when it says something new. */
    val showsAppLanguageName: Boolean
        get() = appLanguageName.normalizeForSearch() != ownName.normalizeForSearch()
}

/**
 * Every language in [versions], A–Z by its own name as [appLocale] sorts them. Names come from
 * the catalog (own and English) and the system's locale data (the app-language name, and the own
 * name for a catalog cached before it was kept), falling back to the English name for the many
 * languages the system doesn't know.
 */
fun languageOptions(versions: List<BibleTranslation>, appLocale: Locale): List<LanguageOption> {
    val collator = Collator.getInstance(appLocale).apply { strength = Collator.PRIMARY }
    return versions
        .filter { it.languageCode.isNotBlank() }
        .groupBy { it.languageCode }
        .map { (code, inLanguage) ->
            val english = inLanguage.firstOrNull { it.languageName.isNotBlank() }?.languageName ?: code
            val locale = systemLocaleFor(code)
            val own = inLanguage.firstNotNullOfOrNull { it.languageNativeName.takeIf(String::isNotBlank) }
                ?: locale?.let { systemName(it, it) }
                ?: english
            LanguageOption(
                code = code,
                ownName = own.capitalized(locale ?: appLocale),
                appLanguageName = (locale?.let { systemName(it, appLocale) } ?: english).capitalized(appLocale),
                englishName = english,
                versionCount = inLanguage.size
            )
        }
        .sortedWith { a, b -> collator.compare(a.ownName, b.ownName) }
}

/**
 * The language line under [version] in the picker: its language in the app's language ("Alemán",
 * #702), the catalog's English name when its code isn't in [languages], or null when it has
 * neither (a download the catalog doesn't list, #63).
 */
fun versionLanguageLine(version: BibleTranslation, languages: List<LanguageOption>): String? =
    languages.firstOrNull { it.code == version.languageCode }?.appLanguageName
        ?: version.languageName.takeIf { it.isNotBlank() }

/**
 * Whether the sheet's search field finds this language: by [matchesName], or its exact catalog
 * code. Every language matches an empty search.
 */
fun LanguageOption.matches(query: String): Boolean {
    val q = query.normalizeForSearch()
    return q.isEmpty() || q == code || matchesName(query)
}

/**
 * Whether [query] is at the start of a word of any of the language's three names ("deu", "german",
 * "espanol", "한국어"), accents and case folded as book and verse search fold them (#460). The
 * version search uses this one: there, a code would be a version's short name ("bsb", "web") far
 * more often than a language.
 */
fun LanguageOption.matchesName(query: String): Boolean {
    val q = query.normalizeForSearch()
    // Nothing but punctuation ("-") names no language.
    if (q.isEmpty()) return false
    return listOf(ownName, appLanguageName, englishName).any { name ->
        val folded = name.normalizeForSearch()
        // Languages written without spaces (Chinese, Japanese) have no word starts to find.
        " $folded".contains(" $q") || (folded.any { it.code >= 0x2E80 } && folded.contains(q))
    }
}

/**
 * The sheet's "Suggested" section: the catalog languages among [preferredCodes] (the app's
 * language, then the phone's, then those of "My versions"), in that order, once each.
 */
fun suggestedLanguages(options: List<LanguageOption>, preferredCodes: List<String?>): List<LanguageOption> {
    val byCode = options.associateBy { it.code }
    return preferredCodes.filterNotNull().distinct().mapNotNull { byCode[it] }
}

/** [locale]'s language as the catalog names it ("deu" for German), or null when it has none. */
fun catalogLanguageCode(catalogCodes: Set<String>, locale: Locale): String? {
    val iso3 = runCatching { locale.isO3Language }.getOrDefault("")
    val candidates = listOf(iso3) + (ALTERNATE_CODES[iso3] ?: emptyList())
    return candidates.firstOrNull { it.isNotEmpty() && it in catalogCodes }
}

/** The catalog's macrolanguage codes for a few of the app's languages, tried after the ISO 639-3 one. */
internal val ALTERNATE_CODES = mapOf(
    "swa" to listOf("swh"),
    "zho" to listOf("cmn"),
    "fil" to listOf("tgl"),
    "msa" to listOf("ind")
)

/** ISO 639-3 to the two-letter codes the system's names are keyed by ("deu" -> "de"). */
private val TWO_LETTER: Map<String, String> by lazy {
    Locale.getISOLanguages().associateBy { runCatching { Locale(it).isO3Language }.getOrDefault("") } +
        // Catalog codes for an individual language whose macrolanguage the system knows by name.
        mapOf("swh" to "sw", "cmn" to "zh", "arb" to "ar", "pes" to "fa", "zsm" to "ms")
}

private fun systemLocaleFor(code: String): Locale? = TWO_LETTER[code]?.let { Locale(it) }

/** [locale]'s language named in [inLocale], or null when the system only knows its code. */
private fun systemName(locale: Locale, inLocale: Locale): String? =
    locale.getDisplayLanguage(inLocale).takeIf { it.isNotBlank() && !it.equals(locale.language, ignoreCase = true) }

/** "español" -> "Español", as language lists show them. */
private fun String.capitalized(locale: Locale): String =
    replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
