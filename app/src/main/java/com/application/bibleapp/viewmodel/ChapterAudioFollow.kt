package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.AudioNarrator
import com.application.bibleapp.data.model.ChapterAudio
import com.application.bibleapp.data.model.ChapterAudioItem

/** The chapter the reader shows: the version, book and chapter on screen. */
data class ReaderPlace(val versionId: String, val bookId: Int, val chapter: Int)

/**
 * Keeps chapter audio on the page being read (#541): a recording is a reading of the text in
 * front of you, so when the reader moves (‹ ›, the book picker, a search result, Continue
 * reading, another version) the player loads that chapter instead of reading on elsewhere.
 * Pure, so the choice is unit-tested; [ChapterAudioViewModel] carries it out.
 */
object ChapterAudioFollow {

    sealed interface Action {
        /** The player is closed, or already on the reader's chapter. */
        data object None : Action

        /** The reader's version has no audio, so the player closes. */
        data object Stop : Action

        /** Load [item] from its start, keeping play/pause as it was. */
        data class Load(val item: ChapterAudioItem) : Action

        /** The reader opened elsewhere while the audio played on without it (the app was closed
         *  and the player moved on to later chapters): the reader turns to [item] instead. */
        data class ShowInReader(val item: ChapterAudioItem) : Action
    }

    /**
     * What to do when the reader is at [reader] while [loaded] is in the player. [firstLook] is
     * the reader's first place since it opened, which isn't a move the listener made.
     * [narratorFor] is the narrator a version starts with (the last one chosen, if it read it).
     */
    fun decide(
        loaded: ChapterAudioItem?,
        reader: ReaderPlace,
        firstLook: Boolean,
        narratorFor: (String) -> AudioNarrator?
    ): Action {
        if (loaded == null) return Action.None
        val sameVersion = loaded.versionId == reader.versionId
        if (sameVersion && loaded.bookId == reader.bookId && loaded.chapter == reader.chapter) return Action.None
        if (firstLook && sameVersion) return Action.ShowInReader(loaded)
        // A chapter change keeps the narrator; a version change takes that version's.
        val narrator = if (sameVersion) loaded.narrator else narratorFor(reader.versionId)
        narrator ?: return Action.Stop
        val item = ChapterAudioItem(reader.versionId, reader.bookId, reader.chapter, narrator)
        // A chapter that isn't in the recordings (a book outside the 66) can't play.
        return if (ChapterAudio.url(item) != null) Action.Load(item) else Action.Stop
    }
}
