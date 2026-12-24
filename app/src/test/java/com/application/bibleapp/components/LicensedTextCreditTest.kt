package com.application.bibleapp.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one-line credit's fallback to the whole credit when too little of it fits (#572). */
class LicensedTextCreditTest {

    @Test
    fun prefixKeepsTheWholeTagAndTheNoticeStart() {
        val notice = "New American Standard Bible – NASB 2020 Copyright © 1960"
        assertEquals("NASB 2020 · New American Standard Bi…", creditPrefix("NASB 2020", notice))
    }

    @Test
    fun shortNoticeIsKeptWhole() {
        assertEquals("AMP · Amplified…", creditPrefix("AMP", "Amplified"))
    }

    @Test
    fun fitsWhenThePrefixIsNoWiderThanTheLine() {
        assertTrue(creditFitsOnOneLine(prefixWidth = 300, availableWidth = 300))
        assertTrue(creditFitsOnOneLine(prefixWidth = 120, availableWidth = 900))
    }

    @Test
    fun showsWholeWhenThePrefixIsWider() {
        assertFalse(creditFitsOnOneLine(prefixWidth = 1100, availableWidth = 984))
    }
}
