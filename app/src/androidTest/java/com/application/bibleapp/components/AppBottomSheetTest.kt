package com.application.bibleapp.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Dragging a bottom sheet away by its text (#609); RestingSheetGlidesTest has the rule behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
class AppBottomSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private var dismissed = false

    private fun showSheet() {
        compose.setContent {
            BibleAppTheme {
                AppBottomSheet(onDismissRequest = { dismissed = true }) {
                    Column(Modifier.testTag("text").height(400.dp).verticalScroll(rememberScrollState())) {
                        repeat(12) { Text("Line $it", Modifier.fillMaxWidth().height(60.dp)) }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun draggingTheTextDownFromItsTopStillDismisses() {
        showSheet()
        compose.onNodeWithTag("text").performTouchInput { swipeDown(durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }
}
