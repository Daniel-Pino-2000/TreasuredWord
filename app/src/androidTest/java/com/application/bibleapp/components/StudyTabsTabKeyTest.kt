package com.application.bibleapp.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.withKeyDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.data.local.CommentarySource
import com.application.bibleapp.data.local.StudyNotesSource
import com.application.bibleapp.data.local.StudySourceChoice
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.CommentarySection
import com.application.bibleapp.data.model.StudyArticle
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBookIntro
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.utils.rememberExternalLinks
import com.application.bibleapp.viewmodel.StudyNotesViewModel
import com.application.bibleapp.viewmodel.StudyPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tab and Shift+Tab go through the study sheet's tabs and the open commentary's links, and never
 * slide to the commentary beside it (#686). The notes are made up, so nothing is fetched.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StudyTabsTabKeyTest {

    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val inputMode = InputModeSwitch(instrumentation, compose)
    private val choice = FakeChoice()
    private val tabs = listOf(string(R.string.study_notes_tab, StudyEdition.ENGLISH.sourceName)) +
        Commentary.entries.filter { it.isEnglish }.map { it.shortName }

    @After
    fun restoreTouchMode() = inputMode.reset()

    private fun string(id: Int, vararg args: Any) = instrumentation.targetContext.getString(id, *args)

    private fun show(open: Commentary?, heightDp: Int) {
        choice.saved = open
        val viewModel = StudyNotesViewModel({ FakeNotes }, FakeCommentaries, choice)
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply { screenHeightDp = heightDp }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                inputMode.Content {
                    BibleAppTheme {
                        Column {
                            TextButton(onClick = {}) { Text("Before") }
                            Box(Modifier.weight(1f)) {
                                StudyPassageTabs(
                                    passage = StudyPage.Passage(43, 3, listOf(16)), viewModel = viewModel,
                                    bookName = { "John" }, links = rememberExternalLinks {},
                                    onLink = {}, onWholeChapter = {}, onEnglishNotes = {}
                                )
                            }
                            TextButton(onClick = {}) { Text("After") }
                        }
                    }
                }
            }
        }
        inputMode.useKeyboard()
        compose.waitForIdle()
    }

    private fun tab(name: String) = compose.onNode(isSelectable() and hasText(name))

    /** Tabs from [from] to [to], checking the open tab after every key; returns the names of what had the focus. */
    private fun walk(open: String, from: String, to: String, shift: Boolean): List<String> {
        compose.onNodeWithText(from).requestFocus()
        val seen = mutableListOf<String>()
        while (to !in seen) {
            assertTrue("$to not reached, only $seen", seen.size < 30)
            compose.onRoot().performKeyInput {
                if (shift) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab)
            }
            compose.waitForIdle()
            tab(open).assertIsSelected()
            // A link inside a text has no name of its own.
            val config = compose.onAllNodes(isFocused()).fetchSemanticsNodes().singleOrNull()?.config
            seen += config?.getOrNull(SemanticsProperties.Text)?.joinToString { it.text } ?: LINK
        }
        return seen
    }

    /** Both ways through the sheet with [open] showing: every tab, its [button] and the two links in its credit. */
    private fun assertStays(open: Commentary?, heightDp: Int, button: String) {
        show(open, heightDp)
        val name = open?.shortName ?: tabs.first()
        listOf(walk(name, "Before", "After", shift = false), walk(name, "After", "Before", shift = true)).forEach { seen ->
            assertTrue("tabs not all in $seen", seen.containsAll(tabs))
            assertTrue("$button not in $seen", button in seen)
            assertEquals("links in $seen", 2, seen.count { it == LINK })
        }
        assertEquals("remembered source", open, choice.saved)
    }

    private fun assertStaysInCommentary(open: Commentary, heightDp: Int) =
        assertStays(open, heightDp, string(R.string.commentary_whole_chapter))

    @Test
    fun theStudyNotes() = assertStays(null, PORTRAIT, ARTICLE)

    @Test
    fun theStudyNotesInLandscape() = assertStays(null, LANDSCAPE, ARTICLE)

    @Test
    fun aCommentaryInTheMiddle() = assertStaysInCommentary(Commentary.MATTHEW_HENRY, PORTRAIT)

    @Test
    fun aCommentaryInTheMiddleInLandscape() = assertStaysInCommentary(Commentary.MATTHEW_HENRY, LANDSCAPE)

    @Test
    fun theLastCommentary() = assertStaysInCommentary(Commentary.JAMIESON_FAUSSET_BROWN, PORTRAIT)

    @Test
    fun theLastCommentaryInLandscape() = assertStaysInCommentary(Commentary.JAMIESON_FAUSSET_BROWN, LANDSCAPE)

    /** The ways to another commentary still work: Enter on its tab, and a swipe (#602). */
    @Test
    fun enterOnATabAndASwipeStillChangeTheCommentary() {
        show(null, PORTRAIT)
        tab(Commentary.MATTHEW_HENRY.shortName).requestFocus().performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        tab(Commentary.MATTHEW_HENRY.shortName).assertIsSelected()
        assertEquals(Commentary.MATTHEW_HENRY, choice.saved)

        compose.onNodeWithText(noteOn(Commentary.MATTHEW_HENRY)).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        tab(Commentary.JAMIESON_FAUSSET_BROWN.shortName).assertIsSelected()
        compose.onNodeWithText(noteOn(Commentary.JAMIESON_FAUSSET_BROWN)).assertExists()
        assertEquals(Commentary.JAMIESON_FAUSSET_BROWN, choice.saved)
    }

    private class FakeChoice(var saved: Commentary? = null) : StudySourceChoice {
        override fun load() = saved
        override fun save(commentary: Commentary?) { saved = commentary }
    }

    private object FakeCommentaries : CommentarySource {
        override suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int) = CommentaryChapter(
            introduction = null,
            sections = listOf(CommentarySection(1, 21, noteOn(commentary)), CommentarySection(22, null, "Another note"))
        )
        override suspend fun bookIntroduction(commentary: Commentary, bookId: Int): String? = null
    }

    private object FakeNotes : StudyNotesSource {
        private val article = StudyArticle(9, StudyArticleKind.THEME, ARTICLE, 43, StudyRange(3, 16, 3, 18), "<p>Theme</p>")
        override fun isDownloaded() = true
        override suspend fun download(onProgress: (Float) -> Unit) = Unit
        override suspend fun notesTouching(bookId: Int, chapter: Int) =
            listOf(StudyNote(2, 43, StudyRange(3, 16, 3, 16), "<p>One verse</p>"))
        override suspend fun note(id: Long): StudyNote? = null
        override suspend fun article(id: Long): StudyArticle? = null
        override suspend fun articlesTouching(bookId: Int, chapter: Int) = listOf(article)
        override suspend fun articlesForBook(bookId: Int): List<StudyArticleSummary> = emptyList()
        override suspend fun intro(bookId: Int): StudyBookIntro? = null
    }

    private companion object {
        const val LINK = "link"
        const val ARTICLE = "A theme"
        const val PORTRAIT = 800
        const val LANDSCAPE = 360

        fun noteOn(commentary: Commentary) = "A note by ${commentary.shortName}"
    }
}
