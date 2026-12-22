package com.application.bibleapp.screens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Landscape Home's verse image size (#483). */
class HomeLandscapeCardTest {
    @Test
    fun `an S23 on its side gets a square about as tall as the screen`() {
        // 1080x2340 at 480 dpi: 360 dp tall, minus the status bar, inside the 600 dp column.
        assertEquals(304.dp, landscapeVerseImageSide(viewportHeight = 336.dp, contentWidth = 568.dp))
    }

    @Test
    fun `a tall screen stops at the maximum`() {
        assertEquals(340.dp, landscapeVerseImageSide(viewportHeight = 500.dp, contentWidth = 568.dp))
    }

    @Test
    fun `a short screen keeps the minimum`() {
        assertEquals(240.dp, landscapeVerseImageSide(viewportHeight = 200.dp, contentWidth = 568.dp))
    }

    @Test
    fun `a narrow column leaves room for the greeting and buttons`() {
        assertEquals(264.dp, landscapeVerseImageSide(viewportHeight = 400.dp, contentWidth = 480.dp))
    }
}
