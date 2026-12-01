package com.application.bibleapp.data.remote

import com.application.bibleapp.data.model.BibleTranslation
import java.util.Locale

/**
 * The version picker's filter chips (#440): one language (null for all of them), versions with
 * recorded audio, and versions that work offline (downloaded whole, not read online a chapter at
 * a time like the licensed ones).
 */
data class VersionFilters(
    val languageCode: String? = null,
    val audioOnly: Boolean = false,
    val offlineOnly: Boolean = false
)

/**
 * [groups] narrowed by [filters]. The language chip only applies to browsing: while [searching],
 * every language is searched, so typing "Reina" with English chosen still finds Reina-Valera.
 * Languages left with nothing are dropped.
 */
fun applyVersionFilters(
    groups: List<LanguageGroup>,
    filters: VersionFilters,
    searching: Boolean,
    hasAudio: (String) -> Boolean,
    isOnlineOnly: (String) -> Boolean
): List<LanguageGroup> = groups
    .filter { searching || filters.languageCode == null || it.languageCode == filters.languageCode }
    .map { group -> group.copy(translations = filterVersions(group.translations, filters, hasAudio, isOnlineOnly)) }
    .filter { it.translations.isNotEmpty() }

/** [versions] with the audio and offline chips applied (the language chip never hides one's own). */
fun filterVersions(
    versions: List<BibleTranslation>,
    filters: VersionFilters,
    hasAudio: (String) -> Boolean,
    isOnlineOnly: (String) -> Boolean
): List<BibleTranslation> = versions.filter { version ->
    (!filters.audioOnly || hasAudio(version.id)) && (!filters.offlineOnly || !isOnlineOnly(version.id))
}

/**
 * The language the picker opens on: the app's own language when the catalog has it ("deu" for
 * German), otherwise none, which shows every language. The catalog uses ISO 639-3 codes; a few
 * of the app's languages have macrolanguage codes there instead, so each is tried.
 */
fun defaultVersionLanguage(groups: List<LanguageGroup>, locale: Locale): String? {
    val iso3 = runCatching { locale.isO3Language }.getOrDefault("")
    val candidates = listOf(iso3) + (ALTERNATE_CODES[iso3] ?: emptyList())
    return candidates.firstOrNull { code -> code.isNotEmpty() && groups.any { it.languageCode == code } }
}

private val ALTERNATE_CODES = mapOf(
    "swa" to listOf("swh"),
    "zho" to listOf("cmn"),
    "fil" to listOf("tgl"),
    "msa" to listOf("ind")
)

/**
 * What a version's badge says: its short name ("BSB", "RV1909") when the catalog gives one, else
 * a few letters of its id, so a long English name never fills the badge.
 */
fun versionBadge(version: BibleTranslation): String {
    val name = version.displayName.trim()
    if (name.isNotEmpty() && name.length <= MAX_BADGE_LENGTH) return name
    return version.id.substringAfterLast('_').uppercase().take(MAX_BADGE_LENGTH)
}

/** A version's full name for its row: the native title, or the short name when there isn't one. */
fun versionTitle(version: BibleTranslation): String =
    version.nativeName.takeIf { it.isNotBlank() } ?: version.displayName

private const val MAX_BADGE_LENGTH = 9
