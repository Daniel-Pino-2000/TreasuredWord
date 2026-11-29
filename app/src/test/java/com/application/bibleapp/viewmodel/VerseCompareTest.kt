package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.PassageVerse
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.YouVersionBibles
import com.application.bibleapp.data.repository.ChapterLoad
import com.application.bibleapp.data.repository.ChapterProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Compare's choices (#436). Placeholder words only: licensed text never goes in this repo. */
class VerseCompareTest {

    private val licensed = YouVersionBibles.all.map { it.id }
    private val request = CompareRequest(bookId = 43, chapter = 3, verses = listOf(16, 18), reference = "John 3:16, 18")

    private fun verse(number: Int, text: String) = VerseUI(id = null, text = text, bookId = 43, chapter = 3, verse = number)

    @Test
    fun `the reader's version comes first, then every version on the phone until one is chosen`() {
        assertEquals(listOf("web", "kjv", "rv1909"), compareVersionIds("web", listOf("kjv", "rv1909", "web"), chosen = null))
    }

    @Test
    fun `a choice keeps the phone's order, and the reader's version even when it isn't chosen`() {
        val ids = compareVersionIds("web", listOf("kjv", "rv1909", "web", "bsb"), chosen = setOf("bsb", "kjv"))
        assertEquals(listOf("web", "kjv", "bsb"), ids)
    }

    @Test
    fun `a chosen version no longer on the phone isn't shown`() {
        assertEquals(listOf("kjv"), compareVersionIds("kjv", listOf("kjv"), chosen = setOf("kjv", "gone")))
    }

    @Test
    fun `only unsaved licensed chapters past the budget wait for a tap`() {
        val ids = listOf("kjv") + licensed.take(3) + EsvBible.ID + "web"
        val unsaved = licensed.take(3).toSet() + EsvBible.ID
        assertEquals(setOf(licensed[2], EsvBible.ID), compareDeferredIds(ids, { it in unsaved }, budget = 2))
        assertEquals(emptySet<String>(), compareDeferredIds(ids, { it in unsaved }, budget = MAX_COMPARE_UNSAVED_LICENSED))
        assertEquals(unsaved, compareDeferredIds(ids, { it in unsaved }, budget = 0))
        assertEquals(unsaved, compareDeferredIds(ids, { it in unsaved }, budget = -1))
    }

    @Test
    fun `a licensed chapter on the phone costs nothing, and other versions never do`() {
        assertTrue(isUnsavedLicensed(licensed.first()) { false })
        assertFalse(isUnsavedLicensed(licensed.first()) { true })
        assertTrue(isUnsavedLicensed(EsvBible.ID) { false })
        assertFalse(isUnsavedLicensed("kjv") { false })
    }

    @Test
    fun `only the selected verses are shown, a verse stored as several rows joined`() {
        val load = ChapterLoad(listOf(verse(16, "First"), verse(16, "part."), verse(17, "Skipped."), verse(18, "Third.")))
        assertEquals(
            CompareText.Loaded(listOf(PassageVerse(16, "First part."), PassageVerse(18, "Third."))),
            compareTextOf(load, request)
        )
    }

    @Test
    fun `a version without the verses says so, and a failed fetch says why`() {
        assertEquals(CompareText.Missing, compareTextOf(ChapterLoad(emptyList()), request))
        assertEquals(CompareText.Missing, compareTextOf(ChapterLoad(listOf(verse(1, "Elsewhere."))), request))
        assertEquals(CompareText.Failed(ChapterProblem.BUSY), compareTextOf(ChapterLoad(emptyList(), ChapterProblem.BUSY), request))
        assertEquals(CompareText.Failed(ChapterProblem.OFFLINE), compareTextOf(ChapterLoad(emptyList(), ChapterProblem.OFFLINE), request))
    }

    @Test
    fun `tapping loads a card that waits or failed, and reads one that loaded`() {
        fun card(text: CompareText) = CompareCard("kjv", "KJV", "KJV", text)
        assertTrue(card(CompareText.TapToLoad).loadsOnTap)
        assertTrue(card(CompareText.Failed(ChapterProblem.OFFLINE)).loadsOnTap)
        assertFalse(card(CompareText.Loaded(emptyList())).loadsOnTap)
        assertFalse(card(CompareText.Missing).loadsOnTap)
    }
}
