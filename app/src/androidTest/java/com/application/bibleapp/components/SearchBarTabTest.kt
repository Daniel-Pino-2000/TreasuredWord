package com.application.bibleapp.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tab and Shift+Tab on a physical keyboard leave the field and never type a tab (#664). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SearchBarTabTest {

    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val field get() = compose.onNode(hasSetTextAction())
    private val clear
        get() = compose.onNodeWithContentDescription(instrumentation.targetContext.getString(R.string.search_clear))
    private val before get() = compose.onNodeWithText("Before")
    private val after get() = compose.onNodeWithText("After")

    private var text by mutableStateOf("grace")
    private var searches by mutableIntStateOf(0)

    // Buttons only take the focus outside touch mode, as they do once a keyboard is used.
    @Before
    fun leaveTouchMode() = instrumentation.setInTouchMode(false)

    @After
    fun restoreTouchMode() = instrumentation.resetInTouchMode()

    private fun show(maxLines: Int) = compose.setContent {
        BibleAppTheme {
            Column {
                TextButton(onClick = {}) { Text("Before") }
                SearchBar(text, onTextChange = { text = it }, maxLines = maxLines, onSearch = { searches++ })
                TextButton(onClick = {}) { Text("After") }
            }
        }
    }

    private fun SemanticsNodeInteraction.tab(shift: Boolean = false) {
        performKeyInput {
            if (shift) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab)
        }
        compose.waitForIdle()
    }

    private fun assertTabGoesThroughTheField(maxLines: Int) {
        show(maxLines)
        field.requestFocus()
        field.tab()
        clear.assertIsFocused()
        clear.tab()
        after.assertIsFocused()
        after.tab(shift = true)
        clear.assertIsFocused()
        clear.tab(shift = true)
        field.assertIsFocused()
        field.tab(shift = true)
        before.assertIsFocused()
        assertEquals("grace", text)
        assertEquals(0, searches)
    }

    @Test
    fun tabMovesThroughAFieldThatWraps() = assertTabGoesThroughTheField(maxLines = 3)

    @Test
    fun tabMovesThroughAOneLineField() = assertTabGoesThroughTheField(maxLines = 1)

    @Test
    fun tabLeavesAnEmptyField() {
        text = ""
        show(maxLines = 3)
        field.requestFocus()
        field.tab()
        after.assertIsFocused()
        assertEquals("", text)
    }

    /** The Library, sign-in and account fields are Material's own: `singleLine` is enough there. */
    @Test
    fun tabMovesThroughMaterialsOneLineField() {
        compose.setContent {
            BibleAppTheme {
                Column {
                    TextButton(onClick = {}) { Text("Before") }
                    OutlinedTextField(text, onValueChange = { text = it }, singleLine = true)
                    TextButton(onClick = {}) { Text("After") }
                }
            }
        }
        field.requestFocus()
        field.tab()
        after.assertIsFocused()
        after.tab(shift = true)
        field.assertIsFocused()
        field.tab(shift = true)
        before.assertIsFocused()
        assertEquals("grace", text)
    }
}
