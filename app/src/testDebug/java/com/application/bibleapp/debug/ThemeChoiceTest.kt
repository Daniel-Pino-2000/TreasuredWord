package com.application.bibleapp.debug

import com.application.bibleapp.ui.theme.ThemeMode
import com.application.bibleapp.ui.theme.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The adb theme command's argument (#612). */
class ThemeChoiceTest {

    @Test
    fun everyPaletteAndModeCanBeSet() {
        for (palette in ThemePalette.entries) for (mode in ThemeMode.entries) {
            assertEquals(ThemeChoice(palette, mode), parseThemeChoice("$palette,$mode").getOrThrow())
        }
    }

    @Test
    fun eitherOneCanBeLeftOut_inAnyOrderAndCase() {
        assertEquals(ThemeChoice(ThemePalette.SAGE, null), parseThemeChoice("SAGE").getOrThrow())
        assertEquals(ThemeChoice(null, ThemeMode.DARK), parseThemeChoice("dark").getOrThrow())
        assertEquals(ThemeChoice(ThemePalette.INK, ThemeMode.LIGHT), parseThemeChoice("light, ink").getOrThrow())
    }

    @Test
    fun aMistakeFailsInsteadOfBeingSkipped() {
        for (arg in listOf("", ",", "INKK,DARK", "INK,DRAK", "INK,SAGE", "LIGHT,DARK")) {
            assertTrue(arg, parseThemeChoice(arg).isFailure)
        }
    }
}
