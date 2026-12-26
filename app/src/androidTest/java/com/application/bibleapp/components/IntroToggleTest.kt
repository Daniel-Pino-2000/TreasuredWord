package com.application.bibleapp.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** About this book's "Read the full introduction" toggle tells TalkBack whether it's open (#584). */
@RunWith(AndroidJUnit4::class)
class IntroToggleTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun s(id: Int) = context.getString(id)

    private fun state(id: Int) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, s(id))

    @Test
    fun announcesAndTogglesItsState() {
        compose.setContent {
            BibleAppTheme {
                var expanded by remember { mutableStateOf(false) }
                IntroToggle(expanded, onExpandedChange = { expanded = it })
            }
        }
        compose.onNodeWithText(s(R.string.about_book_intro_read_more))
            .assert(state(R.string.about_book_intro_collapsed))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
            .performClick()
        compose.onNodeWithText(s(R.string.about_book_intro_show_less))
            .assert(state(R.string.about_book_intro_expanded))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
            .performSemanticsAction(SemanticsActions.Collapse)
        compose.onNodeWithText(s(R.string.about_book_intro_read_more))
            .assert(state(R.string.about_book_intro_collapsed))
    }
}
