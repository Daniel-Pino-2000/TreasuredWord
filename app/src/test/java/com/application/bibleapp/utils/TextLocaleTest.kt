package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which versions' text justifies, and in which language it hyphenates (#439). */
class TextLocaleTest {

    // A few of the pattern files Android 16 ships in /system/usr/hyphen-data.
    private val patterns = listOf("hyph-de-1996.hyb", "hyph-en-us.hyb", "hyph-es.hyb", "hyph-fr.hyb", "hyph-pt.hyb", "hyph-mn-cyrl.hyb")

    @Test
    fun `languages with hyphenation patterns justify`() {
        assertTrue(justifiesEvenly("es", patterns))
        assertTrue(justifiesEvenly("de", patterns))
        assertTrue(justifiesEvenly("en", patterns))
        assertTrue(justifiesEvenly("mn", patterns))
    }

    @Test
    fun `Chinese, Japanese and Korean justify without hyphenation`() {
        assertTrue(justifiesEvenly("zh", emptyList()))
        assertTrue(justifiesEvenly("ko", emptyList()))
        assertTrue(justifiesEvenly("ja", emptyList()))
    }

    @Test
    fun `languages Android can't hyphenate are set left-aligned`() {
        assertFalse(justifiesEvenly("id", patterns))
        assertFalse(justifiesEvenly("in", patterns))
        assertFalse(justifiesEvenly("sw", patterns))
        assertFalse(justifiesEvenly("fil", patterns))
        // A prefix of another language's file doesn't count.
        assertFalse(justifiesEvenly("e", patterns))
        assertFalse(justifiesEvenly("es", emptyList()))
    }

    @Test
    fun `catalog language codes become locales`() {
        assertEquals("es", localeForLanguageCode("spa")?.language)
        assertEquals("zh", localeForLanguageCode("cmn")?.language)
        assertEquals("ko", localeForLanguageCode("kor")?.language)
        assertEquals("fil", localeForLanguageCode("tgl")?.language)
        assertEquals(null, localeForLanguageCode(null))
        assertEquals(null, localeForLanguageCode(""))
    }
}
