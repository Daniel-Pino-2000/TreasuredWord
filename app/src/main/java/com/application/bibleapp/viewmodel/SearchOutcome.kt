package com.application.bibleapp.viewmodel

/**
 * How a search is going, for what TalkBack says about it (#650). [OFFERED]: typing moved the switch
 * to By meaning, which waits to be asked (#668).
 */
enum class SearchOutcome { OFFERED, SEARCHING, FOUND, NONE, FAILED }

/**
 * How Exact words' search for [typed], the field's text, is going. Null when there's nothing to say:
 * no search yet, or [state] still belongs to what was typed before.
 *
 * A licensed version is [SearchOutcome.SEARCHING] until its last batch (#636), so TalkBack gives
 * its count once, not at every step on the way.
 */
fun wordsOutcome(state: SearchUiState, typed: String): SearchOutcome? = when {
    state.isSearching -> SearchOutcome.SEARCHING
    state.query.isEmpty() || state.query != typed.trim() -> null
    state.hasError -> SearchOutcome.FAILED
    state.isFindingMore -> SearchOutcome.SEARCHING
    state.results.isNotEmpty() -> SearchOutcome.FOUND
    // More could be found, but looking failed: "No results" may not be true.
    state.moreFailed -> SearchOutcome.FAILED
    else -> SearchOutcome.NONE
}

/**
 * The same for By meaning, whose [state] is already the one for what's typed. [moved]: the switch
 * went there by itself ([movedToMeaning]).
 */
fun meaningOutcome(state: MeaningSearchState, moved: Boolean): SearchOutcome? = when (state.status) {
    MeaningSearchStatus.IDLE -> if (moved) SearchOutcome.OFFERED else null
    MeaningSearchStatus.WAKING, MeaningSearchStatus.SEARCHING -> SearchOutcome.SEARCHING
    MeaningSearchStatus.OFFLINE, MeaningSearchStatus.UNAVAILABLE -> SearchOutcome.FAILED
    MeaningSearchStatus.DONE ->
        if (state.results.isEmpty() && state.keyPassages.isEmpty()) SearchOutcome.NONE else SearchOutcome.FOUND
}

/**
 * What makes an announcement a new one: another search, or a further step of the same one. [asked]
 * counts the searches asked for with a key or a button, so Retry is answered even when it ends the
 * same way.
 *
 * [versionId] only counts for the end of an Exact words search. It isn't known until the first batch,
 * which would say "Searching…" again; and By meaning finds the same verses in every version.
 *
 * [query] doesn't count for [SearchOutcome.OFFERED], or it would be said again at every pause (#668).
 */
fun announcementKey(outcome: SearchOutcome, asked: Int, mode: SearchMode, query: String, versionId: String?): String {
    val version = versionId.takeIf { mode == SearchMode.WORDS && outcome != SearchOutcome.SEARCHING }
    val words = query.takeIf { outcome != SearchOutcome.OFFERED }
    return listOf(asked, mode, version, outcome, words).joinToString("|")
}
