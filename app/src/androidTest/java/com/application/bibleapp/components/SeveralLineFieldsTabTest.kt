package com.application.bibleapp.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.data.remote.AiReportResult
import com.application.bibleapp.screens.QuestionField
import com.application.bibleapp.screens.TypeFromMemory
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.utils.practiceWords
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * In the app's fields that hold several lines, Tab and Shift+Tab on a physical keyboard leave the
 * field without typing a tab, and Enter still adds a line (#675). Search's field, where Enter
 * searches, has its own tests.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SeveralLineFieldsTabTest {

    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val inputMode = InputModeSwitch(instrumentation, compose)
    private val field get() = compose.onNode(hasSetTextAction())
    private val fieldText get() = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private val before get() = compose.onNodeWithText("Before")
    private val after get() = compose.onNodeWithText("After")

    private var text by mutableStateOf("grace")

    @After
    fun restoreTouchMode() = inputMode.reset()

    private fun string(id: Int) = instrumentation.targetContext.getString(id)

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { inputMode.Content { BibleAppTheme { content() } } }
        inputMode.useKeyboard()
    }

    private fun showBetweenButtons(content: @Composable () -> Unit) = show {
        Column {
            TextButton(onClick = {}) { Text("Before") }
            content()
            TextButton(onClick = {}) { Text("After") }
        }
    }

    private fun SemanticsNodeInteraction.tab(shift: Boolean = false) {
        performKeyInput {
            if (shift) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab)
        }
        compose.waitForIdle()
    }

    /** Enter in the field, then Tab to [next] and back, then Shift+Tab to [previous]. */
    private fun assertKeysWork(previous: SemanticsNodeInteraction, next: SemanticsNodeInteraction) {
        field.requestFocus()
        field.performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        val written = fieldText
        assertEquals("Enter adds one line", 1, written.count { it == '\n' })
        assertEquals("grace", written.replace("\n", ""))

        field.assertIsFocused()
        field.tab()
        next.assertIsFocused()
        next.tab(shift = true)
        field.assertIsFocused()
        field.tab(shift = true)
        previous.assertIsFocused()
        assertEquals(written, fieldText)
    }

    @Test
    fun bibleHelpersQuestion() {
        showBetweenButtons { QuestionField(text, canSend = true, onDraftChange = { text = it }, onSend = {}) }
        assertKeysWork(before, compose.onNodeWithContentDescription(string(R.string.ai_action_send)))
    }

    /** Send is disabled then, so the focus has to go past it. */
    @Test
    fun bibleHelpersEmptyQuestion() {
        text = ""
        showBetweenButtons { QuestionField(text, canSend = false, onDraftChange = { text = it }, onSend = {}) }
        field.requestFocus()
        field.tab()
        after.assertIsFocused()
        assertEquals("", text)
    }

    @Test
    fun note() {
        showBetweenButtons { NoteTextField(text, onTextChange = { text = it }, minLines = 4, compactPadding = false) }
        assertKeysWork(before, after)
    }

    @Test
    fun verseTypedFromMemory() {
        show {
            Box(Modifier.height(480.dp)) {
                TypeFromMemory(
                    words = practiceWords("Grace and peace"),
                    finished = false,
                    header = { TextButton(onClick = {}) { Text("Before") } },
                    result = {},
                    onFinished = {}
                )
            }
        }
        field.performTextInput("grace")
        assertKeysWork(before, compose.onNodeWithText(string(R.string.practice_type_check)))
    }

    @Test
    fun answerReportsComment() {
        show { AiReportSheet(send = { _, _ -> AiReportResult.Sent }, onSent = {}, onDismiss = {}) }
        val reason = compose.onNodeWithText(string(R.string.ai_report_reason_other))
        // Send is only enabled once there's a reason.
        reason.performClick()
        inputMode.useKeyboard()
        field.performTextInput("grace")
        assertKeysWork(reason, compose.onNodeWithText(string(R.string.ai_report_send)))
    }
}
