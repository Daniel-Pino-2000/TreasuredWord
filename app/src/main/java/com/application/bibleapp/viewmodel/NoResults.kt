package com.application.bibleapp.viewmodel

import com.application.bibleapp.utils.hasQuotes

/** The one button on the "No results" page (#649). */
enum class NoResultsStep {
    /** Only saved chapters were searched: the whole version may have it. */
    RETRY,
    /** The words may be in a verse, but not together as quoted. */
    WITHOUT_QUOTES,
    /** The same words by meaning, which also sees through a misspelling. */
    MEANING
}

/**
 * What's most likely to help when Exact words found nothing for [state]'s query. Null for a
 * reference ([isReference]), which no other search would find.
 */
fun noResultsStep(state: SearchUiState, isReference: (String) -> Boolean): NoResultsStep? = when {
    state.savedChaptersOnly -> NoResultsStep.RETRY
    hasQuotes(state.query) -> NoResultsStep.WITHOUT_QUOTES
    isMeaningSearchEligible(state.query, isReference) -> NoResultsStep.MEANING
    else -> null
}
