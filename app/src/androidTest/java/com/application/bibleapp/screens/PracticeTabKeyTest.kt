package com.application.bibleapp.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.withKeyDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.components.InputModeSwitch
import com.application.bibleapp.components.PagerPage
import com.application.bibleapp.data.model.MemoryStatus
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.data.model.PracticePage
import com.application.bibleapp.ui.theme.BibleAppTheme
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tab and Shift+Tab go through a Memorize game, its tabs and the bar below, and never slide to the
 * game or the passage beside it (#683). The passage has one before it and one after it.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(AndroidJUnit4::class)
class PracticeTabKeyTest {

    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val inputMode = InputModeSwitch(instrumentation, compose)
    private lateinit var passages: PagerState

    @After
    fun restoreTouchMode() = inputMode.reset()

    private fun string(id: Int) = instrumentation.targetContext.getString(id)

    private fun show(game: PracticeGame, heightDp: Int) {
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply { screenHeightDp = heightDp }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                // No on-screen keyboard: it opens with the field, and hides the bar and the tabs.
                InterceptPlatformTextInput({ _, _ -> awaitCancellation() }) { inputMode.Content {
                    BibleAppTheme {
                        Column {
                            TextButton(onClick = {}) { Text("Before") }
                            passages = rememberPagerState(initialPage = 1) { 3 }
                            VerticalPager(passages, Modifier.weight(1f)) { index ->
                                PagerPage(passages, index) { Passage(index, game) }
                            }
                            TextButton(onClick = {}) { Text("After") }
                        }
                    }
                } }
            }
        }
        inputMode.useKeyboard()
    }

    @Composable
    private fun Passage(index: Int, game: PracticeGame) = PracticePassagePage(
        verse = MemoryVerse(
            localId = index.toLong(), remoteId = null, versionId = "eng_kjv", bookId = 43, chapter = 11,
            verseStart = 35, verseEnd = 35, status = MemoryStatus.LEARNING, level = 1,
            lastPracticedAt = "2026-12-01T00:00:00Z", createdAt = "2026-12-01T00:00:00Z", updatedAt = "2026-12-01T00:00:00Z"
        ),
        page = PracticePage.Game(index.toLong(), game, bonus = false),
        mixed = false, learn = false, today = false, pageNumber = index + 1, pageCount = 3,
        upNext = UpNext.Finish, text = "Jesus wept.", shownInKjv = false, languageCode = "eng", seed = 1,
        roundOf = { 0 }, playsOf = { 9 }, outcomeOf = { null }, isFirst = false, bookName = { "John" },
        allPassages = emptyList(), chapterVerses = 57, passageTextOf = { "" }, onOpenInBible = {},
        onFinished = { _, _, _ -> }, onTryAgain = {}, onNextVerse = {}
    )

    private fun gameTab(game: PracticeGame) = compose.onNode(isSelectable() and hasText(string(practiceGameName(game))))

    /** Tabs from [from] to [to], checking the page after every key; returns the names of what had the focus. */
    private fun walk(game: PracticeGame, from: String, to: String, shift: Boolean): List<String> {
        compose.onNodeWithText(from).requestFocus()
        val seen = mutableListOf<String>()
        while (to !in seen) {
            assertTrue("$to not reached, only $seen", seen.size < 60)
            compose.onRoot().performKeyInput {
                if (shift) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab)
            }
            compose.waitForIdle()
            assertEquals("passage after $seen", 1, passages.currentPage)
            gameTab(game).assertIsSelected()
            // Lamp's letter keys replace their semantics, so they don't say they have the focus.
            val config = compose.onAllNodes(isFocused()).fetchSemanticsNodes().singleOrNull()?.config
            seen += if (config == null) LETTER_KEY else config.getOrNull(SemanticsProperties.EditableText)?.let { "field" }
                ?: config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
                ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
        }
        return seen
    }

    private fun assertStays(game: PracticeGame, heightDp: Int, check: (seen: List<String>) -> Unit) {
        show(game, heightDp)
        listOf(walk(game, "Before", "After", shift = false), walk(game, "After", "Before", shift = true)).forEach { seen ->
            assertTrue("tab not in $seen", string(practiceGameName(game)) in seen)
            assertTrue("up next not in $seen", string(R.string.practice_up_next_finish) in seen)
            check(seen)
        }
    }

    private fun assertStaysInLamp(heightDp: Int) = assertStays(PracticeGame.LAMP, heightDp) { seen ->
        assertEquals("letter keys in $seen", 26, seen.count { it == LETTER_KEY })
    }

    private fun assertStaysInTypeFromMemory(heightDp: Int) = assertStays(PracticeGame.TYPE_FROM_MEMORY, heightDp) { seen ->
        assertTrue("field not in $seen", "field" in seen)
    }

    @Test
    fun aGameInTheMiddle() = assertStaysInLamp(PORTRAIT)

    @Test
    fun aGameInTheMiddleInLandscape() = assertStaysInLamp(LANDSCAPE)

    @Test
    fun theLastGame() = assertStaysInTypeFromMemory(PORTRAIT)

    @Test
    fun theLastGameInLandscape() = assertStaysInTypeFromMemory(LANDSCAPE)

    /** Off-screen games aren't laid out for the keyboard, but a swipe still finds them, and what was typed. */
    @Test
    fun swipingStillWorksAndKeepsWhatWasTyped() {
        show(PracticeGame.TYPE_FROM_MEMORY, PORTRAIT)
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Jesus")
        field.requestFocus()
        field.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        compose.waitForIdle()
        gameTab(PracticeGame.TYPE_FROM_MEMORY).assertIsSelected()

        compose.onNodeWithText(string(R.string.practice_type_check)).performTouchInput { swipeRight() }
        compose.waitForIdle()
        gameTab(PracticeGame.LAMP_ALL).assertIsSelected()
        compose.onNodeWithContentDescription("A").assertExists()

        gameTab(PracticeGame.TYPE_FROM_MEMORY).requestFocus().assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        gameTab(PracticeGame.TYPE_FROM_MEMORY).assertIsSelected()
        field.assertTextContains("Jesus")
    }

    private companion object {
        const val LETTER_KEY = "letter key"
        const val PORTRAIT = 800
        const val LANDSCAPE = 360
    }
}
