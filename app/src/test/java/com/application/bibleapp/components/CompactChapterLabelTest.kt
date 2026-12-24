package com.application.bibleapp.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The landscape chapter label stays inside the top bar at any system font size (#569). */
class CompactChapterLabelTest {

    @Test
    fun `up to the cap the system font scale is left alone`() {
        assertNull(compactLabelFontScale(1.0f))
        assertNull(compactLabelFontScale(0.85f))
        assertNull(compactLabelFontScale(COMPACT_LABEL_MAX_FONT_SCALE))
    }

    @Test
    fun `above the cap the label stops growing`() {
        assertEquals(COMPACT_LABEL_MAX_FONT_SCALE, compactLabelFontScale(1.5f))
        assertEquals(COMPACT_LABEL_MAX_FONT_SCALE, compactLabelFontScale(2.0f))
    }

    @Test
    fun `at the cap both lines fit the compact top bar`() {
        val labelHeightDp = COMPACT_LABEL_LINES_SP * COMPACT_LABEL_MAX_FONT_SCALE
        assertTrue("$labelHeightDp dp", labelHeightDp <= COMPACT_TOP_BAR_HEIGHT.value)
    }
}
