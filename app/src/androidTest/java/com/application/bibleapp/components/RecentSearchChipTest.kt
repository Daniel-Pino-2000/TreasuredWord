package com.application.bibleapp.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One recent search can be removed on its own, by long press and from TalkBack (#652). */
@RunWith(AndroidJUnit4::class)
class RecentSearchChipTest {

    @get:Rule
    val compose = createComposeRule()

    private val remove = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.search_recent_remove)
    private val chip get() = compose.onNodeWithText("grace")

    private var runs by mutableIntStateOf(0)
    private var removals by mutableIntStateOf(0)

    @Before
    fun show() = compose.setContent {
        BibleAppTheme { RecentSearchChip("grace", onClick = { runs++ }, onRemove = { removals++ }) }
    }

    @Test
    fun aTapRunsTheSearch() {
        chip.performClick()
        compose.waitForIdle()
        assertEquals(1 to 0, runs to removals)
    }

    @Test
    fun aLongPressOffersToRemoveIt() {
        chip.performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals("nothing until it's chosen", 0 to 0, runs to removals)
        compose.onNodeWithText(remove).performClick()
        compose.waitForIdle()
        assertEquals(0 to 1, runs to removals)
    }

    @Test
    fun talkBackHasARemoveAction() {
        val action = chip.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().single { it.label == remove }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
        assertEquals(0 to 1, runs to removals)
    }
}
