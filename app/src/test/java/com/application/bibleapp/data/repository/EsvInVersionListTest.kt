package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.TextDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/** The version list follows the ESV's status check after it was built (#561). */
class EsvInVersionListTest {

    private fun version(id: String) = BibleTranslation(
        id = id, displayName = id, nativeName = id, languageName = "English", languageCode = "eng", textDirection = TextDirection.LTR
    )

    private val catalog = listOf(version("eng_web"), version("spa_rvg"))

    @Test
    fun `the ESV joins a list built before the server said yes`() {
        assertEquals(catalog.map { it.id } + EsvBible.ID, BibleRepository.withEsv(catalog, available = true).map { it.id })
    }

    @Test
    fun `the ESV leaves when the server says no`() {
        val withEsv = catalog + EsvBible.toTranslation()
        assertEquals(catalog, BibleRepository.withEsv(withEsv, available = false))
    }

    @Test
    fun `it's never listed twice`() {
        val withEsv = catalog + EsvBible.toTranslation()
        assertEquals(1, BibleRepository.withEsv(withEsv, available = true).count { EsvBible.isEsv(it.id) })
    }
}
