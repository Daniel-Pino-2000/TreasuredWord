package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.PassageVerse
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.passageIn
import com.application.bibleapp.data.repository.ChapterLoad
import com.application.bibleapp.data.repository.ChapterProblem
import com.application.bibleapp.utils.VerseReference

/** How many verses Compare takes at once (#436): more makes every card a wall of text. */
const val MAX_COMPARE_VERSES = 6

/**
 * How many licensed chapters that aren't on the phone yet one Compare fetches by itself (#436):
 * each is a YouVersion (or Crossway) request, and their limits are per app key, shared by every
 * reader. Word search fetches a few at a time too ([com.application.bibleapp.data.repository.LicensedWordSearch]).
 * The rest show "Tap to load", so the reader decides what's worth a request.
 */
const val MAX_COMPARE_UNSAVED_LICENSED = 4

/** The verses being compared: one chapter's [verses], [reference] already written out ("John 3:16-17"). */
data class CompareRequest(val bookId: Int, val chapter: Int, val verses: List<Int>, val reference: String)

/** What one version's card shows. */
sealed interface CompareText {
    data object Loading : CompareText
    data class Loaded(val verses: List<PassageVerse>) : CompareText
    /** A licensed chapter not on the phone, past [MAX_COMPARE_UNSAVED_LICENSED]: fetched only when tapped. */
    data object TapToLoad : CompareText
    /** The version has none of these verses (a New Testament-only Bible, a verse it leaves out). */
    data object Missing : CompareText
    /** Couldn't be fetched: offline, too many requests (the calm 429 message), or anything else. */
    data class Failed(val problem: ChapterProblem) : CompareText
}

/**
 * One version's card. [publisherUrl] and [notice] are a licensed version's (#366): its tag links to
 * the publisher and its notice goes with the text, as on Home (#434). [title] is the full name
 * ("Reina-Valera 1909 (RV1909)") when the version has one.
 */
data class CompareCard(
    val versionId: String,
    val label: String,
    val title: String,
    val text: CompareText,
    val publisherUrl: String? = null,
    val notice: String? = null
) {
    /** Tapping the card loads it (Tap to load, Try again) rather than opening the reader in it. */
    val loadsOnTap: Boolean get() = text is CompareText.TapToLoad || text is CompareText.Failed
}

/** The Compare sheet: the verses and one card per version, the reader's first. */
data class CompareState(val request: CompareRequest, val cards: List<CompareCard>)

/**
 * The versions Compare shows (#436): the reader's first, then the [chosen] ones still on the phone,
 * in [onDevice]'s order. [chosen] null means the reader never chose: every version on the phone.
 */
fun compareVersionIds(readerVersionId: String, onDevice: List<String>, chosen: Set<String>?): List<String> {
    val others = onDevice.filter { it != readerVersionId && (chosen == null || it in chosen) }
    return listOf(readerVersionId) + others
}

/**
 * Which of [versionIds] wait for a tap (#436): every licensed one whose chapter isn't saved, after
 * the first [budget]. Versions on the phone (downloaded, the KJV, a saved licensed chapter) cost
 * nothing and always load.
 */
fun compareDeferredIds(versionIds: List<String>, isUnsavedLicensed: (String) -> Boolean, budget: Int): Set<String> =
    versionIds.filter(isUnsavedLicensed).drop(budget.coerceAtLeast(0)).toSet()

/** Whether [versionId]'s chapter is a request away: a licensed version's chapter not saved on the phone. */
fun isUnsavedLicensed(versionId: String, isSaved: (String) -> Boolean): Boolean =
    LicensedBibles.isLicensed(versionId) && !isSaved(versionId)

/** [request]'s verses in a [load] of their chapter. */
fun compareTextOf(load: ChapterLoad, request: CompareRequest): CompareText {
    if (load.verses.isEmpty()) return load.problem?.let { CompareText.Failed(it) } ?: CompareText.Missing
    return compareTextOf(load.verses, request)
}

private fun compareTextOf(chapter: List<VerseUI>, request: CompareRequest): CompareText {
    val wanted = request.verses.toSet()
    val reference = VerseReference(request.bookId, request.chapter, request.verses.min(), request.verses.max())
    val verses = passageIn(chapter, reference).filter { it.number in wanted }
    return if (verses.isEmpty()) CompareText.Missing else CompareText.Loaded(verses)
}
