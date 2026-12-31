package com.application.bibleapp.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Enter on a physical keyboard searches, like the on-screen Search key (#651). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SearchBarEnterTest {

    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val field get() = compose.onNode(hasSetTextAction())
    private val clear
        get() = compose.onNodeWithContentDescription(instrumentation.targetContext.getString(R.string.search_clear))

    private var text by mutableStateOf("grace")
    private var searches by mutableIntStateOf(0)

    private fun show(maxLines: Int) = compose.setContent {
        BibleAppTheme {
            Column {
                TextButton(onClick = {}) { Text("Before") }
                SearchBar(text, onTextChange = { text = it }, maxLines = maxLines, onSearch = { searches++ })
            }
        }
    }

    private fun press(key: Key) {
        field.performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun assertEnterSearches(maxLines: Int) {
        show(maxLines)
        field.performClick()
        press(Key.Enter)
        assertEquals(1, searches)
        press(Key.NumPadEnter)
        assertEquals(2, searches)
        assertEquals("grace", text)
    }

    @After
    fun restoreTouchMode() = instrumentation.resetInTouchMode()

    @Test
    fun enterSearchesInAFieldThatWraps() = assertEnterSearches(maxLines = 3)

    @Test
    fun enterSearchesInAOneLineField() = assertEnterSearches(maxLines = 1)

    @Test
    fun theOnScreenSearchKeyStillSearches() {
        show(maxLines = 3)
        field.performImeAction()
        compose.waitForIdle()
        assertEquals(1, searches)
        assertEquals("grace", text)
    }

    @Test
    fun pastedLineBreaksStillBecomeSpaces() {
        text = ""
        show(maxLines = 3)
        field.performTextInput("grace\nand\r\npeace")
        compose.waitForIdle()
        assertEquals("grace and peace", text)
        assertEquals(0, searches)
    }

    /** The ✕ goes away with the text, which sent the focus to the first control around it (#676). */
    private fun assertEnterOnClearLeavesTheFocusInTheField(maxLines: Int) {
        // Buttons only take the focus outside touch mode, as they do once a keyboard is used.
        instrumentation.setInTouchMode(false)
        show(maxLines)
        clear.requestFocus()
        clear.assertIsFocused()
        clear.performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals("", text)
        assertEquals(0, searches)
        field.assertIsFocused()
        // Ready for the next search.
        press(Key.G)
        assertEquals("g", text)
    }

    @Test
    fun enterOnTheClearButtonClearsAFieldThatWraps() = assertEnterOnClearLeavesTheFocusInTheField(maxLines = 3)

    @Test
    fun enterOnTheClearButtonClearsAOneLineField() = assertEnterOnClearLeavesTheFocusInTheField(maxLines = 1)

    /** Focusing the field would open the on-screen keyboard. */
    @Test
    fun aTapOnTheClearButtonDoesNotFocusTheField() {
        instrumentation.setInTouchMode(true)
        show(maxLines = 3)
        clear.performClick()
        compose.waitForIdle()
        assertEquals("", text)
        field.assertIsNotFocused()
    }

    /** Someone who used a keyboard and then taps: the ✕ may still have the focus. */
    @Test
    fun aTapOnTheFocusedClearButtonDoesNotFocusTheField() {
        instrumentation.setInTouchMode(false)
        show(maxLines = 3)
        clear.requestFocus()
        clear.assertIsFocused()
        instrumentation.setInTouchMode(true)
        compose.waitForIdle()
        clear.performClick()
        compose.waitForIdle()
        assertEquals("", text)
        field.assertIsNotFocused()
    }
}
