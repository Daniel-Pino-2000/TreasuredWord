package com.application.bibleapp.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** The reader's "Aa" settings (#439) are saved as strings and read back. */
class ReadingSettingsTest {

    @Test
    fun `the defaults are a justified book page in paragraphs`() {
        val settings = ReadingSettings.DEFAULT
        assertEquals(VerseTextScale.DEFAULT, settings.textScale)
        assertEquals(ReadingAlignment.JUSTIFIED, settings.alignment)
        assertEquals(ReadingLineSpacing.NORMAL, settings.lineSpacing)
        assertEquals(ReadingLayout.PARAGRAPHS, settings.layout)
    }

    @Test
    fun `saved settings read back the same`() {
        val settings = ReadingSettings(
            textScale = VerseTextScale.LARGE,
            alignment = ReadingAlignment.LEFT,
            lineSpacing = ReadingLineSpacing.RELAXED,
            layout = ReadingLayout.VERSE_PER_LINE
        )
        val saved = settings.toPrefs()
        assertEquals(settings, ReadingSettings.fromPrefs(VerseTextScale.LARGE) { saved[it] })
    }

    @Test
    fun `nothing saved yet gives the defaults with the size already chosen`() {
        assertEquals(
            ReadingSettings.DEFAULT.copy(textScale = VerseTextScale.SMALL),
            ReadingSettings.fromPrefs(VerseTextScale.SMALL) { null }
        )
    }

    @Test
    fun `an unknown saved value falls back to that setting's default only`() {
        val saved = mapOf(
            ReadingSettings.KEY_ALIGNMENT to "CENTERED",
            ReadingSettings.KEY_LINE_SPACING to ReadingLineSpacing.COMPACT.name,
            ReadingSettings.KEY_LAYOUT to ""
        )
        val settings = ReadingSettings.fromPrefs(VerseTextScale.DEFAULT) { saved[it] }
        assertEquals(ReadingAlignment.JUSTIFIED, settings.alignment)
        assertEquals(ReadingLineSpacing.COMPACT, settings.lineSpacing)
        assertEquals(ReadingLayout.PARAGRAPHS, settings.layout)
    }

    @Test
    fun `normal line spacing keeps the reader's height from before`() {
        assertEquals(31f, ReadingStyle.VerseText.fontSize.value * ReadingLineSpacing.NORMAL.multiplier, 0.01f)
    }
}
