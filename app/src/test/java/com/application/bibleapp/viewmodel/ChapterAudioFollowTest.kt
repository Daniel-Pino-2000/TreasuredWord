package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.AudioNarrator
import com.application.bibleapp.data.model.ChapterAudio
import com.application.bibleapp.data.model.ChapterAudioItem
import com.application.bibleapp.viewmodel.ChapterAudioFollow.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which reader move loads what in the player (#541). Play/pause is kept by the view model,
 *  which loads [Action.Load] with the player's own playWhenReady. */
class ChapterAudioFollowTest {

    private val kjvJohn13 = ChapterAudioItem("kjv", 43, 13, AudioNarrator.WORDPROJECT)
    private val bsbJohn13Hays = ChapterAudioItem("BSB", 43, 13, AudioNarrator.HAYS)

    /** The last narrator chosen was Barry Hays, so a version he read starts with him. */
    private val narratorFor: (String) -> AudioNarrator? = { ChapterAudio.narratorFor(it, AudioNarrator.HAYS) }

    private fun decide(loaded: ChapterAudioItem?, place: ReaderPlace, firstLook: Boolean = false) =
        ChapterAudioFollow.decide(loaded, place, firstLook, narratorFor)

    @Test
    fun `nothing happens while the player is closed`() {
        assertEquals(Action.None, decide(null, ReaderPlace("kjv", 43, 14)))
    }

    @Test
    fun `the reader on the playing chapter changes nothing`() {
        assertEquals(Action.None, decide(kjvJohn13, ReaderPlace("kjv", 43, 13)))
        // Auto-advance turned the page: the player is already there.
        assertEquals(Action.None, decide(kjvJohn13.copy(chapter = 14), ReaderPlace("kjv", 43, 14)))
    }

    @Test
    fun `the next chapter loads that chapter with the same narrator`() {
        assertEquals(Action.Load(kjvJohn13.copy(chapter = 14)), decide(kjvJohn13, ReaderPlace("kjv", 43, 14)))
        assertEquals(Action.Load(bsbJohn13Hays.copy(chapter = 14)), decide(bsbJohn13Hays, ReaderPlace("BSB", 43, 14)))
    }

    @Test
    fun `a jump to another book loads that book's chapter`() {
        assertEquals(Action.Load(ChapterAudioItem("kjv", 19, 23, AudioNarrator.WORDPROJECT)), decide(kjvJohn13, ReaderPlace("kjv", 19, 23)))
    }

    @Test
    fun `a version change loads that version's recording of the same chapter`() {
        assertEquals(Action.Load(bsbJohn13Hays), decide(kjvJohn13, ReaderPlace("BSB", 43, 13)))
        assertEquals(
            Action.Load(ChapterAudioItem("spa_r09", 43, 13, AudioNarrator.WORDPROJECT)),
            decide(bsbJohn13Hays, ReaderPlace("spa_r09", 43, 13))
        )
    }

    @Test
    fun `a version without audio closes the player`() {
        assertEquals(Action.Stop, decide(kjvJohn13, ReaderPlace("NBLA", 43, 13)))
    }

    @Test
    fun `opening on an older chapter than the one playing turns the reader to the audio`() {
        // The app was closed while the player read on from John 13 to John 15.
        val playing = kjvJohn13.copy(chapter = 15)
        assertEquals(Action.ShowInReader(playing), decide(playing, ReaderPlace("kjv", 43, 13), firstLook = true))
        // Only the first look: after it, the reader's moves lead.
        assertEquals(Action.Load(kjvJohn13), decide(playing, ReaderPlace("kjv", 43, 13)))
    }

    @Test
    fun `opening on another version than the one playing switches the audio`() {
        assertEquals(Action.Load(bsbJohn13Hays), decide(kjvJohn13, ReaderPlace("BSB", 43, 13), firstLook = true))
    }

    @Test
    fun `turning onto a Luther chapter the recording splits differently closes the player and says so`() {
        val lutherNum15 = ChapterAudioItem("deu_l12", 4, 15, AudioNarrator.WORDPROJECT)
        assertEquals(
            Action.Unrecorded(lutherNum15.copy(chapter = 16)),
            decide(lutherNum15, ReaderPlace("deu_l12", 4, 16))
        )
        // A version change onto such a chapter too.
        assertEquals(
            Action.Unrecorded(ChapterAudioItem("deu_l12", 29, 3, AudioNarrator.WORDPROJECT)),
            decide(ChapterAudioItem("kjv", 29, 3, AudioNarrator.WORDPROJECT), ReaderPlace("deu_l12", 29, 3))
        )
        // Past the gap it plays on.
        assertEquals(
            Action.Load(lutherNum15.copy(chapter = 18)),
            decide(lutherNum15, ReaderPlace("deu_l12", 4, 18))
        )
    }
}
