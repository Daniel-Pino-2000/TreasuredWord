package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.ChapterGap
import com.application.bibleapp.data.model.Footnote
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.repository.ChapterProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A chapter by book and number. */
data class ChapterRef(val bookId: Int, val chapter: Int)

/**
 * Everything the reader shows for one chapter (#466), published as one value so the title, the
 * text, its footnotes, highlights and notes always belong to the same chapter: before, each was
 * its own state, set one after another, so the title changed before the text and highlights and
 * notes popped in after it.
 *
 * [isLoading] is the quiet state shown when a chapter takes a while (a licensed chapter fetched
 * from the network), so a slow chapter shows itself loading, never the previous chapter's text.
 * [problem] says why [verses] is empty when the chapter couldn't be fetched (#366).
 */
data class ChapterContent(
    val bookId: Int,
    val chapter: Int,
    val verses: List<VerseUI> = emptyList(),
    val footnotes: List<Footnote> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val notes: List<Note> = emptyList(),
    val problem: ChapterProblem? = null,
    val isLoading: Boolean = false,
    /** Verses or a next chapter this version lacks (#538), said under the chapter. */
    val gap: ChapterGap? = null
) {
    val ref: ChapterRef get() = ChapterRef(bookId, chapter)

    companion object {
        fun loading(ref: ChapterRef) = ChapterContent(ref.bookId, ref.chapter, isLoading = true)
    }
}

/**
 * Opens chapters one at a time (#466): a new [open] cancels the load before it, so quick moves
 * (Next, Next, or picking a book twice) can't finish out of order and leave an older chapter on
 * screen. Each load [show]s once, when [load] has everything; a load slower than
 * [LOADING_DELAY_MILLIS] shows [ChapterContent.loading] for the new chapter first.
 */
class ChapterLoader(
    private val scope: CoroutineScope,
    private val load: suspend (ChapterRef) -> ChapterContent,
    private val show: (ChapterContent) -> Unit
) {
    /** The chapter asked for last, shown or still loading — where Next and Previous count from,
     *  so tapping Next three times quickly moves three chapters. Null before the first [open]. */
    var requested: ChapterRef? = null
        private set

    private var job: Job? = null

    /** Loads [ref] and shows it, then runs [afterShown] (saving the reading position and such),
     *  unless another [open] came first. */
    fun open(ref: ChapterRef, afterShown: suspend (ChapterContent) -> Unit = {}) {
        job?.cancel()
        requested = ref
        job = scope.launch {
            val slow = launch {
                delay(LOADING_DELAY_MILLIS)
                show(ChapterContent.loading(ref))
            }
            val content = load(ref)
            slow.cancel()
            show(content)
            afterShown(content)
        }
    }

    companion object {
        /** Quick enough for a chapter read from the device to replace the old one directly. */
        const val LOADING_DELAY_MILLIS = 150L
    }
}
