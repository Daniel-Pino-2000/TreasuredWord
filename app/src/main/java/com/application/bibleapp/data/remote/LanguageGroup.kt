package com.application.bibleapp.data.remote

import com.application.bibleapp.data.model.BUNDLED_TRANSLATION
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.NetBible
import com.application.bibleapp.data.model.TextDirection

/**
 * Translations available in one language, ready for display under a section header that says
 * [languageName].
 */
data class LanguageGroup(
    val languageName: String,
    val languageCode: String,
    val translations: List<BibleTranslation>
)

/**
 * Groups [translations] by language, each group named and ordered as in [languages] (the language
 * sheet's list: own names, A–Z), so a header says the same as the language chip (#702). One that
 * isn't there keeps the catalog's English name and comes after, by that name.
 *
 * Optionally filtered first by [query] against display name, native name, and any of the
 * language's names: the catalog's English one, its own and the app language's. Pure function —
 * no Android/network dependency — so it's plain-JVM testable.
 */
fun groupVersionsByLanguage(
    translations: List<BibleTranslation>,
    query: String = "",
    languages: List<LanguageOption> = emptyList()
): List<LanguageGroup> {
    val trimmedQuery = query.trim()
    val filtered = if (trimmedQuery.isEmpty()) {
        translations
    } else {
        val matchingLanguages = languages.filter { it.matchesName(trimmedQuery) }.mapTo(HashSet()) { it.code }
        translations.filter { translation ->
            translation.languageCode in matchingLanguages ||
                translation.languageName.contains(trimmedQuery, ignoreCase = true) ||
                translation.displayName.contains(trimmedQuery, ignoreCase = true) ||
                translation.nativeName.contains(trimmedQuery, ignoreCase = true)
        }
    }

    val positions = languages.withIndex().associate { (index, language) -> language.code to index }
    return filtered
        .groupBy { it.languageName }
        .map { (catalogName, translationsInLanguage) ->
            val code = translationsInLanguage.first().languageCode
            LanguageGroup(
                languageName = positions[code]?.let { languages[it].ownName } ?: catalogName,
                languageCode = code,
                translations = translationsInLanguage.sortedBy { it.displayName.lowercase() }
            )
        }
        .sortedWith(compareBy({ positions[it.languageCode] ?: Int.MAX_VALUE }, { it.languageName.lowercase() }))
}

/** [catalog] plus the bundled KJV, which the catalog never lists (#56) — so it shows under
 *  English and turns up when searching "KJV" or "King James", like any other translation. */
fun withBundledTranslation(catalog: List<BibleTranslation>): List<BibleTranslation> =
    if (catalog.any { it.id == BUNDLED_TRANSLATION.id }) catalog else catalog + BUNDLED_TRANSLATION

/**
 * The version picker's "Downloaded" shortcut section: the bundled KJV first (#56), then every
 * download — those in [groups] in the order they're listed there, then any the catalog doesn't
 * list (an older id for the same Bible, or every download when the catalog couldn't load
 * offline), labelled with the name stored at download time so they can still be selected or
 * removed (#63).
 */
fun downloadedSection(
    groups: List<LanguageGroup>,
    downloaded: Map<String, DownloadedVersionInfo>
): List<BibleTranslation> {
    val listed = groups.flatMap { it.translations }.filter { it.id != BUNDLED_TRANSLATION.id }
    val listedIds = listed.mapTo(HashSet()) { it.id }
    val unlisted = downloaded.values
        .filter { it.id !in listedIds && it.id != BUNDLED_TRANSLATION.id }
        .map { info ->
            BibleTranslation(
                id = info.id,
                displayName = NetBible.labelFor(info.id, info.name.ifBlank { info.id }),
                nativeName = "",
                languageName = "",
                languageCode = "",
                textDirection = TextDirection.LTR
            )
        }
        .sortedBy { it.displayName.lowercase() }
    return listOf(BUNDLED_TRANSLATION) + listed.filter { downloaded.containsKey(it.id) } + unlisted
}
