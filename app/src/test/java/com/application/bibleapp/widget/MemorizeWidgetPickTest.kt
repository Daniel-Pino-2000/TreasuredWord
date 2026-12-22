package com.application.bibleapp.widget

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Memorize widget's and Home tile's first-letter hint (#364). Which passage they show is
 *  today's verse to memorize, tested in DailyMemoryVerseTest (#525). */
class MemorizeWidgetPickTest {

    @Test
    fun `the hint keeps first letters and punctuation`() {
        assertEquals(
            "F G s l t w, t h g h o b S,",
            firstLettersHint("For God so loved the world, that he gave his only begotten Son,")
        )
    }

    @Test
    fun `the hint keeps verse numbers, quotes and dashes`() {
        assertEquals("¹⁶ “F G s l.” — J", firstLettersHint("¹⁶ “For God so loved.” — Jesus"))
        assertEquals("T L i m s; I s n w.",firstLettersHint("The LORD is my shepherd; I shall not want."))
        assertEquals("L h", firstLettersHint("Lord's  house"))
    }
}
