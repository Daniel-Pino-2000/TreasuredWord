package com.application.bibleapp.server.esv

import kotlinx.coroutines.runBlocking
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The recordings' addresses kept for a few minutes (#422), so pausing doesn't cost a query. */
class EsvAudioLinksTest {
    private val clock = EsvQuotaTest.MovableClock(Instant.parse("2027-01-04T10:00:00Z"))

    @Test
    fun anAddressIsKeptForAWhileThenAskedForAgain() = runBlocking {
        val links = EsvAudioLinks(clock, keepFor = Duration.ofMinutes(10))
        var asked = 0
        val fetch: suspend () -> String? = { asked++; "https://audio.example/$asked.mp3" }

        assertEquals("https://audio.example/1.mp3", links.get(1, 1, fetch))
        clock.now = clock.now.plus(Duration.ofMinutes(9))
        assertTrue(links.isFresh(1, 1))
        assertEquals("https://audio.example/1.mp3", links.get(1, 1, fetch))
        clock.now = clock.now.plus(Duration.ofMinutes(2))
        assertFalse(links.isFresh(1, 1))
        assertEquals("https://audio.example/2.mp3", links.get(1, 1, fetch))
        assertEquals(2, asked)
    }

    @Test
    fun onlyTheLastFewChaptersAreKept() = runBlocking {
        val links = EsvAudioLinks(clock, maxEntries = 2)
        links.get(1, 1) { "a" }
        links.get(1, 2) { "b" }
        links.get(1, 3) { "c" }
        assertFalse(links.isFresh(1, 1))
        assertTrue(links.isFresh(1, 2))
        assertTrue(links.isFresh(1, 3))
    }
}
