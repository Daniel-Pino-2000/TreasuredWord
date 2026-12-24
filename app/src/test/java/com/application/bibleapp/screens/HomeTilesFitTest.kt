package com.application.bibleapp.screens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Home's Continue reading and memorize tiles share a row (#573). */
class HomeTilesFitTest {
    @Test
    fun `each tile's text gets half the row less the gap and its padding`() {
        // An S23 in portrait: 360 dp, less Home's 16 dp padding each side.
        assertEquals(136.dp, homeTileTextWidth(rowWidth = 328.dp, gap = 8.dp, padding = 12.dp))
    }

    @Test
    fun `a row too narrow for any text leaves none rather than a negative width`() {
        assertEquals(0.dp, homeTileTextWidth(rowWidth = 20.dp, gap = 8.dp, padding = 12.dp))
    }

    @Test
    fun `short references and a one-line status stay side by side`() {
        assertTrue(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(200, 180), statusLines = 1))
    }

    @Test
    fun `a reference exactly as wide as the tile still fits`() {
        assertTrue(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(300, 120), statusLines = 0))
    }

    @Test
    fun `a status on two lines wraps instead of stacking`() {
        assertTrue(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(200, 180), statusLines = 2))
    }

    @Test
    fun `either reference too wide for one line stacks them`() {
        assertFalse(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(301, 180), statusLines = 1))
        assertFalse(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(200, 450), statusLines = 1))
    }

    @Test
    fun `a status needing three lines stacks them`() {
        assertFalse(homeTilesFitSideBySide(textWidth = 300, referenceWidths = listOf(200, 180), statusLines = 3))
    }
}
