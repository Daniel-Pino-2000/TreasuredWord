package com.application.bibleapp.verseimage

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.VerseImageLook
import com.application.bibleapp.ui.theme.VerseImageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerseImageModelTest {

    private fun content(vararg texts: String) = VerseImageContent(
        lines = texts.mapIndexed { index, text -> VerseImageLine(16 + index, text) },
        reference = "John 3:16",
        versionLabel = "KJV"
    )

    @Test
    fun fitTextSizePicksTheLargestSizeThatFits() {
        // Fits from 40 down: 76, 74 … 42 are too big.
        assertEquals(40f, fitTextSize(max = 76f, min = 30f, step = 2f) { it <= 40f })
    }

    @Test
    fun fitTextSizeKeepsTheMaximumWhenEverythingFits() {
        assertEquals(76f, fitTextSize(max = 76f, min = 30f, step = 2f) { true })
    }

    @Test
    fun fitTextSizeIsNullWhenEvenTheSmallestDoesNotFit() {
        assertNull(fitTextSize(max = 76f, min = 30f, step = 2f) { false })
    }

    @Test
    fun fitTextSizeTriesTheMinimumItself() {
        val tried = mutableListOf<Float>()
        fitTextSize(max = 34f, min = 30f, step = 2f) { tried += it; false }
        assertEquals(listOf(34f, 32f, 30f), tried)
    }

    @Test
    fun aNoticeKeepsItsSizeWhileTheVerseIsComfortable() {
        val fit = fitVerseImage(76f, hasNotice = true, canGrowBand = false) { it.verseSize <= 40f }
        assertEquals(VerseImageFit(verseSize = 40f), fit)
    }

    @Test
    fun aNoticeShrinksOnlyAsFarAsTheVerseNeeds() {
        // Each step of the notice gives the verse 4 more: 34 at 26, 38 at 24, 42 at 22.
        val fit = fitVerseImage(76f, hasNotice = true, canGrowBand = false) {
            it.verseSize <= 34f + (NOTICE_SIZE - it.noticeSize) * 2
        }
        assertEquals(VerseImageFit(verseSize = 42f, noticeSize = 22f), fit)
    }

    @Test
    fun aSmallerNoticeThatDoesNotHelpTheVerseIsNotUsed() {
        val fit = fitVerseImage(76f, hasNotice = true, canGrowBand = false) { it.verseSize <= 32f }
        assertEquals(VerseImageFit(verseSize = 32f), fit)
    }

    @Test
    fun aTightImageGivesUpItsMarksThenAWallpaperTakesMoreScreen() {
        val plain = fitVerseImage(76f, hasNotice = true, canGrowBand = false) { !it.decorated && it.verseSize <= 30f }
        assertEquals(VerseImageFit(30f, NOTICE_MIN_SIZE, decorated = false), plain)
        val tall = fitVerseImage(64f, hasNotice = true, canGrowBand = true) { it.tallBand && it.verseSize <= 50f }
        assertEquals(VerseImageFit(50f, NOTICE_MIN_SIZE, decorated = false, tallBand = true), tall)
    }

    @Test
    fun theVerseIsCutOnlyWhenNothingElseIsLeft() {
        val smaller = fitVerseImage(76f, hasNotice = true, canGrowBand = false) { it.verseSize <= 26f }
        assertEquals(26f, smaller.verseSize)
        assertTrue(smaller.fits)
        assertFalse(fitVerseImage(76f, hasNotice = true, canGrowBand = false) { false }.fits)
    }

    @Test
    fun withoutANoticeOnlyTheVerseChanges() {
        assertEquals(VerseImageFit(50f), fitVerseImage(76f, hasNotice = false, canGrowBand = true) { it.verseSize <= 50f })
        assertEquals(
            VerseImageFit(VERSE_MIN_SIZE, fits = false),
            fitVerseImage(76f, hasNotice = false, canGrowBand = true) { false }
        )
    }

    @Test
    fun creditLineWritesTheNetBibleAsItsLicenseAsks() { // (#617)
        assertEquals("John 3:16 (NET)", verseImageCreditLine("John 3:16", "NET"))
    }

    @Test
    fun creditLineJoinsReferenceAndTranslation() {
        assertEquals("John 3:16 · KJV", content("For God so loved the world").creditLine)
        assertEquals("Juan 3:16-18", verseImageCreditLine("Juan 3:16-18", ""))
    }

    @Test
    fun aSingleVerseHasNoVerseNumbers() {
        assertFalse(content("For God so loved the world").hasSeveralVerses)
        assertTrue(content("For God…", "For God sent not…").hasSeveralVerses)
    }

    @Test
    fun tooLongCountsTheVerseTextOnly() {
        val atLimit = content("a".repeat(MAX_VERSE_IMAGE_CHARS))
        assertFalse(atLimit.isTooLongForImage)
        val over = content("a".repeat(MAX_VERSE_IMAGE_CHARS - 10), "b".repeat(11))
        assertTrue(over.isTooLongForImage)
    }

    @Test
    fun storedFormatFallsBackToSquare() {
        assertEquals(VerseImageFormat.STORY, VerseImageFormat.fromStored("STORY"))
        assertEquals(VerseImageFormat.SQUARE, VerseImageFormat.fromStored(null))
        assertEquals(VerseImageFormat.SQUARE, VerseImageFormat.fromStored("POSTER"))
    }

    @Test
    fun matchAppThemeDrawsTheThemesLookAndAFixedStyleItsOwn() {
        val themeLook = VerseImageLook.matching(ThemePalette.SAGE, isDark = true)
        // Once the screen has filled in the theme's look (#434).
        assertEquals(themeLook, VerseImageOptions(matchTheme = true, themeLook = themeLook).look)
        // Before it has, the fixed style rather than nothing.
        assertEquals(VerseImageStyle.ROSE.look, VerseImageOptions(style = VerseImageStyle.ROSE, matchTheme = true).look)
        // A picked style wins over a look left in the options.
        assertEquals(
            VerseImageStyle.INK.look,
            VerseImageOptions(style = VerseImageStyle.INK, matchTheme = false, themeLook = themeLook).look
        )
    }

    @Test
    fun matchAppThemeFollowsLightAndDark() {
        ThemePalette.entries.forEach { palette ->
            val light = VerseImageLook.matching(palette, isDark = false)
            val dark = VerseImageLook.matching(palette, isDark = true)
            assertTrue(palette.name, Color(light.background).luminance() > Color(dark.background).luminance())
            assertEquals(VerseImageStyle.forPalette(palette).decoration, dark.decoration)
        }
    }
}
