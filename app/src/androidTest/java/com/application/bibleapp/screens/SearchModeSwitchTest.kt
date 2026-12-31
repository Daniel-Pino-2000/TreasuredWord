package com.application.bibleapp.screens

import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.R
import com.application.bibleapp.viewmodel.SearchMode
import com.application.bibleapp.ui.theme.BibleAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Exact words / By meaning labels can be read in full in large text (#673). */
@RunWith(AndroidJUnit4::class)
class SearchModeSwitchTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var labels: List<String>
    private var mode by mutableStateOf(SearchMode.WORDS)

    private fun show(language: String, fontScale: Float) {
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                setLocales(LocaleList(Locale.forLanguageTag(language)))
                this.fontScale = fontScale
            }
            val context = LocalContext.current.createConfigurationContext(configuration)
            labels = listOf(context.getString(R.string.search_mode_words), context.getString(R.string.search_mode_meaning))
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalContext provides context,
                LocalResources provides context.resources,
                LocalDensity provides Density(LocalDensity.current.density, fontScale)
            ) {
                BibleAppTheme {
                    SearchModeSwitch(mode, meaningEnabled = true, onSelect = {}, Modifier.width(SWITCH_WIDTH))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun layoutOf(label: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.first()
    }

    /** With either half chosen: the chosen label is bold, so wider, when the icons are left out. */
    private fun assertReadInFull() = SearchMode.entries.forEach {
        mode = it
        compose.waitForIdle()
        for (label in labels) {
            val layout = layoutOf(label)
            assertFalse("$label is cut", layout.hasVisualOverflow || layout.isLineEllipsized(layout.lineCount - 1))
        }
        val heights = labels.map { compose.onNode(isSelectable() and hasText(it)).getUnclippedBoundsInRoot().height.value }
        assertEquals("The halves have different heights", heights[0], heights[1], 0.5f)
    }

    @Test fun englishAt200() = show("en", 2f).also { assertReadInFull() }

    @Test fun spanishAt200() = show("es", 2f).also { assertReadInFull() }

    @Test fun germanAt200() = show("de", 2f).also { assertReadInFull() }

    @Test fun filipinoAt200() = show("fil", 2f).also { assertReadInFull() }

    @Test
    fun oneLineAtTheUsualSize() {
        show("de", 1f)
        assertReadInFull()
        labels.forEach { assertEquals(1, layoutOf(it).lineCount) }
    }

    private companion object {
        /** The switch on a 360 dp phone, less the screen's margins. */
        val SWITCH_WIDTH = 328.dp
    }
}
