package com.application.bibleapp.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** [fitStep]: the shrink-or-hide rule behind one-line labels at the largest font (#564). */
class FitOnOneLineTextTest {

    @Test
    fun `a label that fits is kept at its size`() {
        assertEquals(FitStep.Fits, fitStep(overflows = false, currentSizeDp = 24f, minSizeDp = 9f))
    }

    @Test
    fun `a label that's too wide shrinks while it's above the minimum`() {
        assertEquals(FitStep.Shrink, fitStep(overflows = true, currentSizeDp = 24f, minSizeDp = 9f))
    }

    @Test
    fun `a label still too wide at the minimum is hidden, not cut`() {
        assertEquals(FitStep.TooLong, fitStep(overflows = true, currentSizeDp = 9f, minSizeDp = 9f))
        assertEquals(FitStep.TooLong, fitStep(overflows = true, currentSizeDp = 8.5f, minSizeDp = 9f))
    }

    @Test
    fun `the minimum is in dp, so the largest font can shrink as far as the normal one`() {
        // labelMedium's 12 sp at 200% is drawn at 24 dp. With the old 9 sp floor (18 dp at 200%)
        // it stopped after four steps; with a 9 dp floor it keeps shrinking to under half.
        var sizeDp = 24f
        var steps = 0
        while (fitStep(overflows = true, currentSizeDp = sizeDp, minSizeDp = 9f) == FitStep.Shrink) {
            sizeDp *= FIT_SHRINK_FACTOR
            steps++
        }
        assert(sizeDp <= 9f) { "stopped at $sizeDp dp" }
        assert(steps > 4) { "only $steps steps" }
    }
}
