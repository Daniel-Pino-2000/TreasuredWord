package com.application.bibleapp.screens

import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.R
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.ui.theme.BibleAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The book picker opens with the current book in full under the pinned testament header (#693). */
@RunWith(AndroidJUnit4::class)
class BookListOpeningTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var oldTestament: String
    private lateinit var newTestament: String

    private var listSize by mutableStateOf(PORTRAIT)

    private fun show(bookId: Int, fontScale: Float, size: DpSize = PORTRAIT, language: String = "en", recent: Boolean = false) {
        listSize = size
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                setLocales(LocaleList(Locale.forLanguageTag(language)))
                this.fontScale = fontScale
            }
            val context = LocalContext.current.createConfigurationContext(configuration)
            oldTestament = context.getString(R.string.book_section_old_testament)
            newTestament = context.getString(R.string.book_section_new_testament)
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalContext provides context,
                LocalResources provides context.resources,
                LocalDensity provides Density(LocalDensity.current.density, fontScale)
            ) {
                BibleAppTheme {
                    Box(Modifier.requiredSize(listSize).testTag(LIST)) {
                        BookList(
                            books = BibleBooks.allBooks,
                            nameOf = { it.name },
                            chaptersOf = { BibleBooks.getChapterCount(it.id) },
                            currentBook = bookId,
                            currentChapter = 1,
                            onChapterClick = { _, _ -> },
                            recent = if (recent) {
                                { Text(RECENT, Modifier.height(48.dp)) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun row(bookId: Int) =
        compose.onNode(hasText(BibleBooks.getBookById(bookId)!!.name) and hasClickAction())

    private fun assertInFullUnderHeader(bookId: Int) {
        val header = compose.onNode(hasText(if (bookId <= 39) oldTestament else newTestament))
            .getUnclippedBoundsInRoot()
        val list = compose.onNodeWithTag(LIST).getUnclippedBoundsInRoot()
        val row = row(bookId).getUnclippedBoundsInRoot()
        assertTrue("Row at ${row.top}, header ends at ${header.bottom}", row.top >= header.bottom - 1.dp)
        assertTrue("Row ends at ${row.bottom}, list at ${list.bottom}", row.bottom <= list.bottom + 1.dp)
    }

    private fun tap(bookId: Int) {
        row(bookId).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test fun johnAt100() = show(JOHN, 1f).also { assertInFullUnderHeader(JOHN) }

    @Test fun johnAt130() = show(JOHN, 1.3f).also { assertInFullUnderHeader(JOHN) }

    @Test fun johnAt200() = show(JOHN, 2f).also { assertInFullUnderHeader(JOHN) }

    @Test fun johnAt200InLandscape() = show(JOHN, 2f, LANDSCAPE).also { assertInFullUnderHeader(JOHN) }

    @Test fun johnAt200InGerman() = show(JOHN, 2f, language = "de").also { assertInFullUnderHeader(JOHN) }

    @Test fun johnAt200InKorean() = show(JOHN, 2f, language = "ko").also { assertInFullUnderHeader(JOHN) }

    @Test fun psalmsAt200() = show(PSALMS, 2f).also { assertInFullUnderHeader(PSALMS) }

    @Test fun firstBookOfTheOldTestamentAt200() = show(GENESIS, 2f).also { assertInFullUnderHeader(GENESIS) }

    @Test fun firstBookOfTheNewTestamentAt200() = show(MATTHEW, 2f).also { assertInFullUnderHeader(MATTHEW) }

    @Test fun firstBookOfAGroupAt200() = show(ROMANS, 2f).also { assertInFullUnderHeader(ROMANS) }

    @Test fun revelationAt200() = show(REVELATION, 2f).also { assertInFullUnderHeader(REVELATION) }

    /** In landscape the bars are still moving when the picker opens, so the list gets shorter. */
    @Test fun revelationStaysInFullWhenTheListGetsShorter() {
        show(REVELATION, 2f, DpSize(584.dp, 165.dp))
        listSize = DpSize(584.dp, 130.dp)
        compose.waitForIdle()
        assertInFullUnderHeader(REVELATION)
    }

    @Test fun scrolledListIsLeftAloneWhenItGetsShorter() {
        show(JOHN, 2f)
        compose.onNode(hasScrollToNodeAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -600f) }
        compose.waitForIdle()
        val top = row(JOHN).getUnclippedBoundsInRoot().top
        listSize = DpSize(360.dp, 540.dp)
        compose.waitForIdle()
        val listTop = compose.onNodeWithTag(LIST).getUnclippedBoundsInRoot().top
        // The box is centered, so a shorter one starts lower; the book moves with it and no more.
        assertEquals(top.value + 10f, row(JOHN).getUnclippedBoundsInRoot().top.value, 11f)
        assertTrue("Back at the top", row(JOHN).getUnclippedBoundsInRoot().top > listTop + 150.dp)
    }

    /** Its grid is taller than the screen, so the list scrolls as far as the name's place. */
    @Test fun revelationOpenedInLandscapeAt200() {
        show(REVELATION, 2f, LANDSCAPE)
        tap(REVELATION)
        assertInFullUnderHeader(REVELATION)
    }

    /** A row scrolled half under the header comes out from under it when it's tapped. */
    @Test fun halfCoveredBookOpenedAt200() {
        show(JOHN, 2f)
        val header = compose.onNode(hasText(newTestament)).getUnclippedBoundsInRoot()
        val row = row(ACTS).getUnclippedBoundsInRoot()
        val distance = with(compose.density) { (row.top - header.bottom + (row.bottom - row.top) / 2).toPx() }
        compose.onNode(hasScrollToNodeAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        compose.waitForIdle()
        assertTrue("Not covered", row(ACTS).getUnclippedBoundsInRoot().top < header.bottom - 1.dp)
        tap(ACTS)
        assertInFullUnderHeader(ACTS)
    }

    @Test fun recentStaysAboveTheListWhenThereIsRoom() {
        show(JOHN, 2f, recent = true)
        compose.onNodeWithText(RECENT).assertExists()
        assertInFullUnderHeader(JOHN)
    }

    /** What a small phone in landscape leaves for Recent and the list. */
    @Test fun recentStepsAsideWhenTheBookWouldNotFit() {
        show(JOHN, 2f, DpSize(584.dp, 130.dp), recent = true)
        compose.onNodeWithText(RECENT).assertDoesNotExist()
        assertInFullUnderHeader(JOHN)
    }

    private companion object {
        const val RECENT = "Recent places"
        const val LIST = "list"
        const val GENESIS = 1
        const val PSALMS = 19
        const val MATTHEW = 40
        const val JOHN = 43
        const val ACTS = 44
        const val ROMANS = 45
        const val REVELATION = 66
        val PORTRAIT = DpSize(360.dp, 560.dp)
        val LANDSCAPE = DpSize(700.dp, 240.dp)
    }
}
