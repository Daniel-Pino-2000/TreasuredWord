package com.application.bibleapp.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Search says how it went to TalkBack, once (#650). */
@RunWith(AndroidJUnit4::class)
class SearchAnnouncerTest {

    @get:Rule
    val compose = createComposeRule()

    private var key by mutableStateOf<String?>(null)
    private var text by mutableStateOf("")
    private var typed by mutableStateOf("")

    /** What the live region holds now: TalkBack speaks each new text. */
    private fun spoken(): String? {
        val config = compose.onNodeWithTag(TAG).fetchSemanticsNode().config
        assertEquals(LiveRegionMode.Polite, config[SemanticsProperties.LiveRegion])
        return config.getOrNull(SemanticsProperties.ContentDescription)?.single()
    }

    private fun search(newKey: String?, newText: String = "") {
        key = newKey
        text = newText
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
    }

    private fun pass(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { Announcer() }
    }

    @Composable
    private fun Announcer() = SearchAnnouncer(key, text, typed, Modifier.testTag(TAG).size(4.dp))

    @Test
    fun saysItOnceItSettlesThenClears() {
        show()
        search("love", "96 verses")
        assertEquals(null, spoken())
        pass(SETTLE_MILLIS + 100)
        assertEquals("96 verses", spoken())
        pass(HOLD_MILLIS + 100)
        assertEquals(null, spoken())
    }

    @Test
    fun aStepThatPassesQuicklyIsNeverSaid() {
        show()
        search("searching", "Searching…")
        pass(SETTLE_MILLIS / 2)
        search("love", "96 verses")
        pass(SETTLE_MILLIS / 2 + 100)
        assertEquals(null, spoken())
        pass(SETTLE_MILLIS / 2)
        assertEquals("96 verses", spoken())
    }

    /** The switch to By meaning (#668): one key for every letter that follows. */
    @Test
    fun aKeyThatOutlastsTheTypingWaitsForAPauseAndIsSaidOnce() {
        fun type(newTyped: String) {
            typed = newTyped
            search("by meaning", "By meaning")
        }
        show()
        listOf("I feel", "I feel a", "I feel al").forEach {
            type(it)
            pass(SETTLE_MILLIS * 2 / 3)
            assertEquals(null, spoken())
        }
        pass(SETTLE_MILLIS / 2)
        assertEquals("By meaning", spoken())
        pass(HOLD_MILLIS + 100)
        type("I feel alone")
        pass(SETTLE_MILLIS + 100)
        assertEquals(null, spoken())
    }

    @Test
    fun theSameWordsAreSaidAgainForAnotherSearch() {
        show()
        search("John 3:16", "1 verse")
        pass(SETTLE_MILLIS + 100)
        assertEquals("1 verse", spoken())
        search("John 3:17", "1 verse")
        assertEquals(null, spoken())
        pass(SETTLE_MILLIS + 100)
        assertEquals("1 verse", spoken())
    }

    @Test
    fun comingBackToTheScreenSaysNothingAgain() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Announcer() }
        compose.mainClock.autoAdvance = false
        search("love", "96 verses")
        pass(SETTLE_MILLIS + 100)
        assertEquals("96 verses", spoken())
        // Leaving and coming back both need frames, which a stopped clock doesn't give.
        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.autoAdvance = false
        pass(SETTLE_MILLIS + 100)
        assertEquals(null, spoken())
    }

    private companion object {
        const val TAG = "announcer"
    }
}
