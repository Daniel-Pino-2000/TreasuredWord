package com.application.bibleapp.screens

import android.content.res.Configuration
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.components.PairLayout
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.viewmodel.SearchMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Turning the phone leaves the focus and the text in Search's field (#680). */
@RunWith(AndroidJUnit4::class)
class SearchHeaderRotationTest {

    @get:Rule
    val compose = createComposeRule()

    private val field get() = compose.onNode(hasSetTextAction())
    private var heightDp by mutableStateOf(PORTRAIT)
    private var text by mutableStateOf("grace")

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val configuration = Configuration(LocalConfiguration.current).apply { screenHeightDp = heightDp }
        CompositionLocalProvider(LocalConfiguration provides configuration) { BibleAppTheme(content = content) }
    }

    private fun showHeader() = show {
        SearchHeader(
            searchText = text,
            onTextChange = { text = it },
            onSearch = {},
            mode = SearchMode.WORDS,
            meaningEnabled = true,
            onModeChange = {}
        )
    }

    private fun turnTo(height: Int) {
        heightDp = height
        compose.waitForIdle()
    }

    /** The switch is under the field in portrait and beside it in landscape. */
    private fun assertLayout(landscape: Boolean) {
        val label = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.search_mode_words)
        val switch = compose.onNode(isSelectable() and hasText(label)).getUnclippedBoundsInRoot()
        val bar = field.getUnclippedBoundsInRoot()
        if (landscape) assertTrue(switch.left >= bar.right - 1.dp && switch.top < bar.bottom)
        else assertTrue(switch.top >= bar.bottom - 1.dp)
    }

    @Test
    fun theFieldKeepsTheFocusBothWays() {
        showHeader()
        field.requestFocus()
        assertLayout(landscape = false)
        turnTo(LANDSCAPE)
        field.assertIsFocused().assertTextContains("grace")
        assertLayout(landscape = true)
        turnTo(PORTRAIT)
        field.assertIsFocused().assertTextContains("grace")
        assertLayout(landscape = false)
    }

    @Test
    fun turningDoesNotFocusTheField() {
        showHeader()
        turnTo(LANDSCAPE)
        field.assertIsNotFocused()
        turnTo(PORTRAIT)
        field.assertIsNotFocused()
    }

    /** As in Library, where the field comes second. */
    @Test
    fun aFieldThatComesSecondKeepsItToo() {
        show {
            PairLayout(
                sideBySide = isCompactHeight(),
                first = { Text("Tabs") },
                second = { OutlinedTextField(text, onValueChange = { text = it }, singleLine = true) }
            )
        }
        field.requestFocus()
        turnTo(LANDSCAPE)
        field.assertIsFocused()
        assertTrue(field.getUnclippedBoundsInRoot().left > compose.onNodeWithText("Tabs").getUnclippedBoundsInRoot().left)
        turnTo(PORTRAIT)
        field.assertIsFocused()
    }

    private companion object {
        const val PORTRAIT = 800
        const val LANDSCAPE = 360
    }
}
