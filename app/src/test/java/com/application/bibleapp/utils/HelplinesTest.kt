package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/** Find A Helpline at the phone's country (#444). */
class HelplinesTest {

    @Test
    fun `a country with a page opens it`() {
        assertEquals("https://findahelpline.com/countries/us", Helplines.url("us"))
        assertEquals("https://findahelpline.com/countries/ph", Helplines.url("PH"))
        assertEquals("https://findahelpline.com/countries/kr", Helplines.url(" kr "))
    }

    @Test
    fun `no country, or one without a page, opens the directory`() {
        listOf(null, "", "  ", "xx", "usa", "zz").forEach { assertEquals(it.toString(), Helplines.HOME_URL, Helplines.url(it)) }
    }

    @Test
    fun `every link is https`() {
        listOf("us", "de", null).forEach { assert(Helplines.url(it).startsWith("https://")) }
    }
}
