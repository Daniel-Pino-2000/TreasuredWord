package com.application.bibleapp.viewmodel

import com.application.bibleapp.utils.MeaningCues

/** The Search screen's two searches, one tap apart under the field (#435). Only the shown one runs. */
enum class SearchMode {
    /** The word search: as you type, on the phone (or YouVersion for a licensed version), no server call. */
    WORDS,
    /** Search by meaning (#287): on submit, from our server. */
    MEANING
}

/**
 * The mode a search runs in (#435). [choice] is the one the person tapped, kept until they clear
 * the field; without it the app guesses from the words ([MeaningCues]). [isWordsOnly] is a verse
 * reference or a quoted phrase ([com.application.bibleapp.viewmodel.isWordsOnly]): always Exact
 * words, so a reference always goes to the verse. An empty field keeps the choice, so the empty
 * screen shows that mode's examples.
 */
fun searchModeFor(query: String, choice: SearchMode?, isWordsOnly: (String) -> Boolean): SearchMode {
    val text = query.trim()
    if (text.isNotEmpty() && isWordsOnly(text)) return SearchMode.WORDS
    return choice ?: if (text.isNotEmpty() && MeaningCues.matches(text)) SearchMode.MEANING else SearchMode.WORDS
}

/**
 * Whether By meaning is shown because the words typed moved the switch there, which TalkBack has to
 * be told (#668). [already] is the answer before this letter: it stays true while typing goes on.
 */
fun movedToMeaning(from: SearchMode, to: SearchMode, already: Boolean): Boolean =
    to == SearchMode.MEANING && (already || from == SearchMode.WORDS)
