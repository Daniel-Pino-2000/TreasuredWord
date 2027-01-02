package com.application.bibleapp.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.data.model.StudyLink
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** With a keyboard, the focused link in a note is marked, and it's the one Enter opens (#701). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LinkTextFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private val inputMode = InputModeSwitch(InstrumentationRegistry.getInstrumentation(), compose)
    private val opened = mutableListOf<StudyLink>()
    private var fill = Color.Unspecified

    @After
    fun restoreTouchMode() = inputMode.reset()

    private fun press(key: Key, shift: Boolean = false) {
        compose.onRoot().performKeyInput { if (shift) withKeyDown(Key.ShiftLeft) { pressKey(key) } else pressKey(key) }
        compose.waitForIdle()
    }

    /** The links of the note with the focus mark's fill under them, found in what's drawn. */
    private fun marked(): List<String> {
        val note = compose.onNode(hasText("See", substring = true))
        val layouts = mutableListOf<TextLayoutResult>()
        note.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val text = layout.layoutInput.text
        val pixels = note.captureToImage().toPixelMap()
        return text.getLinkAnnotations(0, text.length).filter { link ->
            val box = layout.getPathForRange(link.start, link.end).getBounds()
            (box.left.toInt() + 1 until box.right.toInt()).any { x ->
                (box.top.toInt() + 1 until box.bottom.toInt()).any { y -> pixels[x, y] == fill }
            }
        }.map { text.substring(it.start, it.end) }
    }

    @Test
    fun theFocusedLinkIsMarkedAndEnterOpensIt() {
        compose.setContent {
            inputMode.Content {
                BibleAppTheme {
                    fill = MaterialTheme.colorScheme.primaryContainer
                    Column {
                        TextButton(onClick = {}) { Text("Before") }
                        StudyBody(
                            markup = """<p>See <a href="ref:43.3.16">John 3:16</a> and <a href="ref:45.5.8">Romans 5:8</a>.</p>""",
                            onLink = { opened += it }
                        )
                    }
                }
            }
        }
        inputMode.useKeyboard()
        compose.onNodeWithText("Before").requestFocus()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), marked())

        press(Key.Tab)
        assertEquals(listOf("John 3:16"), marked())
        press(Key.Tab)
        assertEquals(listOf("Romans 5:8"), marked())
        press(Key.Enter)
        assertEquals(listOf<StudyLink>(StudyLink.Verse(45, 5, 8)), opened)

        press(Key.Tab, shift = true)
        assertEquals(listOf("John 3:16"), marked())
        press(Key.Enter)
        assertEquals(StudyLink.Verse(43, 3, 16), opened.last())
    }
}
