package com.application.bibleapp.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** The verse selection toolbar's actions: icon and label centered on their buttons (#269), and
 *  landscape's one row with its More menu (#484). */
@RunWith(AndroidJUnit4::class)
class VerseSelectionToolbarTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun showToolbar() {
        compose.setContent {
            BibleAppTheme {
                VerseSelectionToolbar(
                    selectionCount = 1,
                    onColorSelected = {},
                    onCopy = {},
                    onShare = {},
                    onShareImage = {},
                    onAddNote = {},
                    onMemorize = {},
                    onCompare = {},
                    onStudy = {},
                    onCancel = {},
                    onAsk = {}
                )
            }
        }
    }

    @Test
    fun everyActionIsCenteredOnItsButton() {
        showToolbar()
        val contents = compose.onAllNodes(hasTestTag(SELECTION_ACTION_CONTENT_TAG), useUnmergedTree = true)
            .fetchSemanticsNodes()
        // Copy, Share, Ask, Memorize and Note.
        assertEquals(5, contents.size)
        val tolerance = with(compose.density) { 2.dp.toPx() }
        contents.forEach { content ->
            // The Box between them has no semantics, so the parent is the button (its Surface).
            val button = content.parent ?: error("action content has no button")
            val offset = content.boundsInRoot.center.x - button.boundsInRoot.center.x
            assertTrue(
                "action off-center by ${offset}px in a ${button.boundsInRoot.width}px button",
                abs(offset) <= tolerance
            )
        }
    }

    @Test
    fun shareStillOpensItsTextOrImageMenu() {
        showToolbar()
        compose.onNodeWithText(context.getString(R.string.action_share)).performClick()
        compose.onNodeWithText(context.getString(R.string.share_as_image)).assertExists()
    }

    /** Portrait's card in a window [width] wide, with [count] verses selected (#557). */
    private fun showPortraitToolbar(width: Dp, count: Int = 1, onStudy: () -> Unit = {}) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width, 800.dp))) {
                BibleAppTheme {
                    Box(Modifier.fillMaxWidth()) {
                        VerseSelectionToolbar(
                            selectionCount = count,
                            onColorSelected = {},
                            onCopy = {},
                            onShare = {},
                            onShareImage = {},
                            onAddNote = {},
                            onMemorize = {},
                            onCompare = {},
                            onStudy = onStudy,
                            onCancel = {},
                            onAsk = {}
                        )
                    }
                }
            }
        }
    }

    @Test
    fun portraitShowsStudyBesideCompareAndItOpensStudyNotes() {
        var studied = false
        showPortraitToolbar(480.dp, onStudy = { studied = true })
        // Compare and Study both with their labels.
        compose.onAllNodes(hasTestTag(HEADER_LABEL_TAG), useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithContentDescription(context.getString(R.string.action_compare)).assertExists()
        // No more one-item More menu in portrait.
        compose.onNodeWithContentDescription(context.getString(R.string.selection_more)).assertDoesNotExist()
        // TalkBack reads what it opens.
        compose.onNodeWithContentDescription(context.getString(R.string.study_notes_menu)).performClick()
        assertTrue(studied)
    }

    @Test
    fun aPhoneWidthKeepsStudysLabelAndTurnsCompareIntoAnIcon() {
        showPortraitToolbar(328.dp) // The card's width on a 360 dp phone
        compose.onAllNodes(hasTestTag(HEADER_LABEL_TAG), useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription(context.getString(R.string.study_notes_menu)).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.action_compare)).assertExists()
    }

    @Test
    fun narrowPortraitTurnsCompareAndStudyIntoIconButtonsRatherThanWrapping() {
        showPortraitToolbar(260.dp, count = 99)
        compose.onAllNodes(hasTestTag(HEADER_LABEL_TAG), useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithContentDescription(context.getString(R.string.study_notes_menu)).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.action_compare)).assertExists()
    }

    /** Landscape's row, in a window [width] wide: a phone's height makes it compact (#484).
     *  ForcedSize shrinks the density so the row fits on the device whatever its orientation. */
    private fun showLandscapeToolbar(width: Dp) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width, 360.dp))) {
                val landscape = Configuration(LocalConfiguration.current).apply {
                    screenHeightDp = 360
                    screenWidthDp = width.value.toInt()
                    orientation = Configuration.ORIENTATION_LANDSCAPE
                }
                CompositionLocalProvider(LocalConfiguration provides landscape) {
                    BibleAppTheme {
                        Box(Modifier.fillMaxWidth()) {
                            VerseSelectionToolbar(
                                selectionCount = 1,
                                onColorSelected = {},
                                onCopy = {},
                                onShare = {},
                                onShareImage = {},
                                onAddNote = {},
                                onMemorize = {},
                                onCompare = {},
                                onStudy = {},
                                onCancel = {},
                                onAsk = {}
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun landscapeKeepsFourLabeledActionsAndPutsMemorizeAndCompareInMore() {
        showLandscapeToolbar(760.dp)
        listOf(R.string.action_copy, R.string.action_share, R.string.title_ask, R.string.title_note).forEach {
            compose.onNodeWithText(context.getString(it)).assertExists()
        }
        compose.onAllNodesWithText(context.getString(R.string.action_memorize)).assertCountEquals(0)
        compose.onNodeWithContentDescription(context.getString(R.string.selection_more)).performClick()
        compose.onNodeWithText(context.getString(R.string.action_memorize)).assertExists()
        compose.onNodeWithText(context.getString(R.string.compare_title)).assertExists()
    }

    @Test
    fun landscapeColorsKeepTheirFullTouchAreas() {
        showLandscapeToolbar(760.dp)
        val swatch = compose.onNodeWithContentDescription(context.getString(R.string.highlight_color_yellow))
            .fetchSemanticsNode()
        assertFullTouchArea(swatch.boundsInRoot.width)
    }

    @Test
    fun narrowLandscapeMovesNoteIntoMoreRatherThanSqueezingTheColors() {
        showLandscapeToolbar(560.dp)
        compose.onAllNodesWithText(context.getString(R.string.title_note)).assertCountEquals(0)
        compose.onNodeWithContentDescription(context.getString(R.string.selection_more)).performClick()
        compose.onNodeWithText(context.getString(R.string.title_note)).assertExists()
        val swatch = compose.onNodeWithContentDescription(context.getString(R.string.highlight_color_yellow))
            .fetchSemanticsNode()
        assertFullTouchArea(swatch.boundsInRoot.width)
    }

    /** A swatch is at least as wide as Close, a 48dp icon button: ForcedSize changes the density,
     *  so it's compared in the toolbar's own pixels. */
    private fun assertFullTouchArea(swatchWidth: Float) {
        val close = compose.onNodeWithContentDescription(context.getString(R.string.selection_cancel))
            .fetchSemanticsNode().boundsInRoot.width
        assertTrue("swatch ${swatchWidth}px wide, Close ${close}px", swatchWidth >= close - 1f)
    }
}
