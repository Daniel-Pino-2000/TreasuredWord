package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the You tab asks Google for a picture a pre-1.9 session never saved (#447). */
class MissingGooglePictureTest {

    private fun should(
        isLoggedIn: Boolean = true,
        hasGoogle: Boolean? = true,
        pictureUrl: String? = null,
        email: String? = "reader@example.com",
        triedInVersion: Int = 0,
        appVersion: Int = 11
    ) = shouldFetchMissingPicture(isLoggedIn, hasGoogle, pictureUrl, email, triedInVersion, appVersion)

    @Test
    fun `a Google session without a picture asks once`() {
        assertTrue(should())
    }

    @Test
    fun `never twice in the same version`() {
        assertFalse(should(triedInVersion = 11))
        // The next update tries again.
        assertTrue(should(triedInVersion = 10, appVersion = 11))
    }

    @Test
    fun `email accounts and unknown methods never ask`() {
        assertFalse(should(hasGoogle = false))
        assertFalse(should(hasGoogle = null))
    }

    @Test
    fun `a saved picture, a signed-out phone or no email never ask`() {
        assertFalse(should(pictureUrl = "https://lh3.googleusercontent.com/a/abc=s96-c"))
        assertFalse(should(isLoggedIn = false))
        assertFalse(should(email = null))
        assertFalse(should(email = " "))
    }

    @Test
    fun `only the signed-in account's picture is kept`() {
        val url = "https://lh3.googleusercontent.com/a/abc=s96-c"
        assertEquals(url, pictureForAccount("Reader@Example.com", "reader@example.com", url))
        assertNull(pictureForAccount("someone.else@example.com", "reader@example.com", url))
        assertNull(pictureForAccount("reader@example.com", "reader@example.com", null))
    }
}
