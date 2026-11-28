package com.application.bibleapp.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** The shimmer over Search's placeholder results (#438) enters and leaves out of sight. */
class SearchResultPlaceholderTest {

    @Test
    fun `the band starts just off the left of the row`() {
        assertEquals(-100f, shimmerBandStart(sweep = 0f, rowWidth = 1000f, band = 100f), 0.001f)
    }

    @Test
    fun `the band ends just off the right of the row`() {
        assertEquals(1000f, shimmerBandStart(sweep = 1f, rowWidth = 1000f, band = 100f), 0.001f)
    }

    @Test
    fun `every placeholder suggests at least one line of verse text`() {
        assert(SEARCH_PLACEHOLDER_LINES.isNotEmpty() && SEARCH_PLACEHOLDER_LINES.all { it >= 1 })
    }
}
