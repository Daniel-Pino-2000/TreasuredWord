package com.application.bibleapp.components

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.ui.theme.BibleAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** In landscape a long search takes one line, so the results get the room (#654). */
@RunWith(AndroidJUnit4::class)
class SearchBarLandscapeTest {

    @get:Rule
    val compose = createComposeRule()

    private val field get() = compose.onNode(hasSetTextAction())
    private var text by mutableStateOf("hope")

    private fun show(heightDp: Int) = compose.setContent {
        val configuration = Configuration(LocalConfiguration.current).apply { screenHeightDp = heightDp }
        CompositionLocalProvider(LocalConfiguration provides configuration) {
            BibleAppTheme { SearchBar(text, onTextChange = { text = it }, maxLines = 3) }
        }
    }

    private fun heightWith(newText: String): Dp {
        text = newText
        compose.waitForIdle()
        return field.getUnclippedBoundsInRoot().height
    }

    @Test
    fun aLongSearchStaysOnOneLineInLandscape() {
        show(heightDp = 360)
        assertEquals(heightWith("hope").value, heightWith(LONG).value, 0.5f)
        // Shortened only on the screen: TalkBack and editing have all of it.
        field.assertTextContains(LONG)
    }

    @Test
    fun aLongSearchStillWrapsInPortrait() {
        show(heightDp = 800)
        assertTrue(heightWith(LONG) > heightWith("hope"))
    }

    private companion object {
        const val LONG = "what does the Bible say about being patient with difficult people at work and at home every day"
    }
}
