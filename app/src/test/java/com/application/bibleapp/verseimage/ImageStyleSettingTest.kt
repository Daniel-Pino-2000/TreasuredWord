package com.application.bibleapp.verseimage

import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.VerseImageLook
import com.application.bibleapp.ui.theme.VerseImageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings › Image style (#597). That Home draws the shared image itself is checked on a device,
 *  in VerseOfTheDayImageTest: JVM tests have no Canvas. */
class ImageStyleSettingTest {

    @Test
    fun everyChoiceIsSavedAndReadBack() {
        ImageStyleSetting.all.forEach { assertEquals(it, ImageStyleSetting.fromStored(it.stored)) }
        assertEquals(ImageStyleSetting.all.size, ImageStyleSetting.all.map { it.stored }.toSet().size)
    }

    @Test
    fun nothingSavedMeansTheColorThemesOwnStyle() {
        assertEquals(ImageStyleSetting.ThemeStyle, ImageStyleSetting.fromStored(null))
        assertEquals(ImageStyleSetting.ThemeStyle, ImageStyleSetting.fromStored("GONE"))
        ThemePalette.entries.forEach { palette ->
            val options = verseOfTheDayImageOptions(ImageStyleSetting.ThemeStyle, palette)
            assertEquals(VerseImageStyle.forPalette(palette).look, options.look)
        }
    }

    @Test
    fun aFixedStyleIsTheSameInEveryTheme() {
        VerseImageStyle.entries.forEach { style ->
            ThemePalette.entries.forEach { palette ->
                assertEquals(style.look, verseOfTheDayImageOptions(ImageStyleSetting.Fixed(style), palette).look)
            }
        }
    }

    @Test
    fun verseOfTheDayHasTheFullLayout() {
        ImageStyleSetting.all.forEach { setting ->
            val options = verseOfTheDayImageOptions(setting, ThemePalette.SAGE)
            assertEquals(VerseImageFormat.SQUARE, options.format)
            assertTrue(options.showVerseNumbers && options.centered && options.showMark && options.showLabel)
        }
    }

    @Test
    fun anotherShareKeepsItsLayoutAndTakesTheStyle() {
        val last = VerseImageOptions(
            style = VerseImageStyle.ROSE, matchTheme = true, format = VerseImageFormat.STORY, centered = false
        )
        val next = last.withStyle(ImageStyleSetting.Fixed(VerseImageStyle.INK), ThemePalette.SAGE)
        assertEquals(VerseImageStyle.INK, next.style)
        assertFalse(next.matchTheme)
        assertEquals(VerseImageFormat.STORY, next.format)
        assertFalse(next.centered)
    }

    @Test
    fun theWallpapersOldStyleIsKeptOnlyIfItWasChosen() {
        val sage = ThemePalette.SAGE
        assertEquals(ImageStyleSetting.ThemeStyle, ImageStyleSetting.fromWallpaper(null, sage))
        assertEquals(ImageStyleSetting.ThemeStyle, ImageStyleSetting.fromWallpaper(VerseImageStyle.SAGE, sage))
        assertEquals(
            ImageStyleSetting.Fixed(VerseImageStyle.SLATE),
            ImageStyleSetting.fromWallpaper(VerseImageStyle.SLATE, sage)
        )
    }

    @Test
    fun theWallpaperFillsInTheThemesLookItself() {
        listOf(true, false).forEach { dark ->
            assertEquals(
                VerseImageLook.matching(ThemePalette.ROSE, dark),
                wallpaperImageOptions(ImageStyleSetting.MatchTheme, ThemePalette.ROSE, dark).look
            )
        }
        assertEquals(
            VerseImageStyle.ROSE.look,
            wallpaperImageOptions(ImageStyleSetting.ThemeStyle, ThemePalette.ROSE, isDark = true).look
        )
    }

    @Test
    fun aNewStyleRedrawsTheWallpaper() {
        val content = VerseImageContent(listOf(VerseImageLine(1, "Text")), "John 1:1", "KJV")
        fun key(drawnAs: String) = DailyWallpaper.appliedKey(content, WallpaperTarget.BOTH, drawnAs, 1080, 2340)
        assertEquals(key("SAGE"), key("SAGE"))
        assertNotEquals(key("SAGE"), key("MATCH_SAGE_true"))
    }
}
