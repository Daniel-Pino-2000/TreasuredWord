package com.application.bibleapp.screens

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.VerseImageLook
import com.application.bibleapp.verseimage.ImageStyleSetting
import com.application.bibleapp.verseimage.VerseImageContent
import com.application.bibleapp.verseimage.VerseImageLine
import com.application.bibleapp.verseimage.VerseImageRenderer
import com.application.bibleapp.verseimage.verseOfTheDayImageOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home's verse card is the shared image, pixel for pixel, in every Image style (#597). */
@RunWith(AndroidJUnit4::class)
class VerseOfTheDayImageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content = VerseImageContent(
        lines = listOf(
            VerseImageLine(5, "Trust in the LORD with all thine heart; and lean not unto thine own understanding."),
            VerseImageLine(6, "In all thy ways acknowledge him, and he shall direct thy paths.")
        ),
        reference = "Proverbs 3:5-6",
        versionLabel = "KJV",
        label = "Verse of the Day"
    )

    @Test
    fun drawsTheSharedImageInEveryStyle() {
        var setting by mutableStateOf<ImageStyleSetting>(ImageStyleSetting.ThemeStyle)
        val palette = ThemePalette.SLATE
        // 540 dp at density 1: a size that fits any test device's window.
        val side = 540
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                BibleAppTheme(darkTheme = true, palette = palette) {
                    VerseOfTheDayImage(
                        content, verseOfTheDayImageOptions(setting, palette), DESCRIPTION, onOpen = {}, Modifier.size(side.dp)
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription(DESCRIPTION).assertHasClickAction()
        ImageStyleSetting.all.forEach { choice ->
            composeRule.runOnIdle { setting = choice }
            val options = verseOfTheDayImageOptions(choice, palette)
                .let { if (it.matchTheme) it.copy(themeLook = VerseImageLook.matching(palette, isDark = true)) else it }
            val shared = VerseImageRenderer.renderScaled(content, options, side)
            // It's drawn off the main thread, so wait for the new style to arrive.
            composeRule.waitUntil(timeoutMillis = 5_000) { differentPixels(card(), shared) == 0 }
        }
    }

    @Test
    fun atFullSizeItIsTheVeryImageShareMakes() {
        ImageStyleSetting.all.forEach { choice ->
            val options = verseOfTheDayImageOptions(choice, ThemePalette.PARCHMENT)
            val shared = VerseImageRenderer.render(content, options)
            val home = VerseImageRenderer.renderScaled(content, options, options.format.width)
            assertTrue(choice.stored, shared.sameAs(home))
        }
    }

    @Test
    fun scaledItKeepsTheImagesShape() {
        val image = VerseImageRenderer.renderScaled(content, verseOfTheDayImageOptions(ImageStyleSetting.ThemeStyle, ThemePalette.INK), 700)
        assertEquals(700 to 700, image.width to image.height)
    }

    private fun card(): Bitmap =
        composeRule.onNodeWithContentDescription(DESCRIPTION).captureToImage().asAndroidBitmap()
            .copy(Bitmap.Config.ARGB_8888, false)

    /** Pixels that differ inside the card's rounded corners. */
    private fun differentPixels(card: Bitmap, shared: Bitmap): Int {
        if (card.width != shared.width || card.height != shared.height) return Int.MAX_VALUE
        val corner = 40
        var different = 0
        for (y in 0 until card.height) for (x in 0 until card.width) {
            val inCorner = (x < corner || x >= card.width - corner) && (y < corner || y >= card.height - corner)
            if (!inCorner && card.getPixel(x, y) != shared.getPixel(x, y)) different++
        }
        return different
    }

    private companion object {
        const val DESCRIPTION = "Verse of the Day. Trust in the LORD. Proverbs 3:5-6"
    }
}
