package com.application.bibleapp.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** ESV recordings' addresses (#422): looked up on our server, kept a few minutes, https only. */
class EsvAudioLinksTest {
    private val prefix = "https://server.example/api/v1/esv/audio/"
    private var time = 0L
    private val asked = mutableListOf<String>()
    private var answer = "https://audio.example/made-up.mp3"
    private val links = EsvAudioLinks(prefix, now = { time }, lookUp = { asked += it; answer })

    @Test
    fun `only our server's ESV addresses are looked up`() {
        assertTrue(links.handles(prefix + "43/3"))
        assertFalse(links.handles("https://audio.bible.helloao.org/api/BSB/JHN/3/audio/souer.mp3"))
    }

    @Test
    fun `an address is kept for a while, so pausing costs no query`() {
        assertEquals(answer, links.resolve(prefix + "43/3"))
        time += EsvAudioLinks.KEEP_MS - 1
        assertEquals(answer, links.resolve(prefix + "43/3"))
        assertEquals(1, asked.size)

        time += 1
        links.resolve(prefix + "43/3")
        assertEquals(2, asked.size)
    }

    @Test
    fun `an address that isn't https is refused and not kept`() {
        answer = "http://audio.example/made-up.mp3"
        assertThrows(IOException::class.java) { links.resolve(prefix + "1/1") }
        answer = "https://audio.example/made-up.mp3"
        assertEquals(answer, links.resolve(prefix + "1/1"))
        assertEquals(2, asked.size)
    }
}
