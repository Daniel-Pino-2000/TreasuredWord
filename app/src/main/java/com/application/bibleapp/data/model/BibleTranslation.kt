package com.application.bibleapp.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TextDirection { LTR, RTL }

/**
 * A downloadable Bible translation, independent of whichever remote API supplied it.
 * The version picker and download flow depend on this, not on a source-specific DTO,
 * so swapping the backing API doesn't ripple into UI/ViewModel code.
 *
 * [Serializable] so [BibleRepository][com.application.bibleapp.data.repository.BibleRepository]
 * can cache the catalog response to disk between app launches, not because this crosses
 * the network itself — [com.application.bibleapp.data.remote.HelloAoTranslationDto] is
 * what's actually deserialized from the API.
 */
@Serializable
data class BibleTranslation(
    val id: String,
    val displayName: String,
    val nativeName: String,
    val languageName: String,
    val languageCode: String,
    val textDirection: TextDirection,
    val numberOfBooks: Int = FULL_CANON_BOOK_COUNT,
    // Null for the bundled KJV and for entries cached before licenses were kept (#98).
    val license: TranslationLicense? = null,
    // The language's own name ("Deutsch"), for the language sheet (#485). Empty for the bundled
    // KJV and for catalogs cached before it was kept; the sheet then asks the system's names.
    val languageNativeName: String = "",
    // The catalog's chapter count (#548). Defaults to the full canon for the bundled KJV, the
    // licensed Bibles and catalogs cached before it was kept.
    val totalNumberOfChapters: Int = FULL_CANON_CHAPTER_COUNT
) {
    /**
     * True for a standard 66-book (Protestant canon) Bible — the only kind this app supports reading.
     * A few HelloAO Bibles list all 66 books but hold one chapter per book or are missing hundreds
     * of chapters (#548), so a near-full chapter count is required too. [MIN_OFFERED_CHAPTERS] still
     * lets through small gaps such as `kor_old` (1,188) and `tha_bib` (1,187), which the reader's
     * missing-verses note covers (#538).
     */
    val isCompleteCanon: Boolean
        get() = numberOfBooks == FULL_CANON_BOOK_COUNT && totalNumberOfChapters >= MIN_OFFERED_CHAPTERS

    companion object {
        const val FULL_CANON_BOOK_COUNT = 66
        const val FULL_CANON_CHAPTER_COUNT = 1189
        /** The least a 66-book catalog entry may have and still be offered in the picker (#548). */
        const val MIN_OFFERED_CHAPTERS = 1150
    }
}

/**
 * How a translation may be used, as bible.helloao.org's catalog states it (#98). Most of its Bibles
 * (146 of 207 complete ones on 2026-10-26) require a credit, which the reader shows at the end of
 * every chapter. 49 forbid commercial use: fine while the app is free with no ads or purchases,
 * but those Bibles would have to go before anything paid is added.
 */
@Serializable
data class TranslationLicense(
    /** The license page (eBible.org's page for the translation, usually); always https. */
    val url: String,
    val attributionRequired: Boolean = true,
    val publicDomain: Boolean = false,
    val commercialUseAllowed: Boolean = false,
    /** Wording the license asks to be shown with the text (the NET Bible's is in [NetBible], #608). */
    val notice: String? = null
)

/**
 * The KJV that ships inside the app ([DEFAULT_VERSION]). The remote catalog never lists it, so
 * the version picker adds it itself; without it there was no way back to the bundled Bible once
 * you'd switched away (#56). Always available offline, and never deletable.
 */
val BUNDLED_TRANSLATION = BibleTranslation(
    id = DEFAULT_VERSION.id,
    displayName = "KJV",
    nativeName = "King James Version",
    languageName = "English",
    languageCode = "eng",
    textDirection = TextDirection.LTR
)
