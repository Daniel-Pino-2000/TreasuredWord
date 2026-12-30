package com.application.bibleapp.viewmodel

import com.application.bibleapp.utils.isUnsupportedReference
import com.application.bibleapp.utils.parseVerseReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the "No results" page offers (#649). */
class NoResultsTest {

    private fun step(query: String, savedChaptersOnly: Boolean = false) =
        noResultsStep(SearchUiState(query = query, savedChaptersOnly = savedChaptersOnly)) {
            parseVerseReference(it, emptyMap()) != null || isUnsupportedReference(it, emptyMap())
        }

    @Test
    fun `words go to By meaning, which sees through a misspelling`() {
        assertEquals(NoResultsStep.MEANING, step("forgivness"))
        assertEquals(NoResultsStep.MEANING, step("愛"))
    }

    @Test
    fun `a quoted phrase is tried without its quotes`() {
        assertEquals(NoResultsStep.WITHOUT_QUOTES, step("\"love your dog\""))
        assertEquals(NoResultsStep.WITHOUT_QUOTES, step("love \"your dog\""))
    }

    @Test
    fun `a search of saved chapters only is tried again, whatever it was`() {
        assertEquals(NoResultsStep.RETRY, step("forgivness", savedChaptersOnly = true))
        assertEquals(NoResultsStep.RETRY, step("\"love your dog\"", savedChaptersOnly = true))
        assertEquals(NoResultsStep.RETRY, step("John 3:16", savedChaptersOnly = true))
    }

    @Test
    fun `no other search finds a reference`() {
        assertNull(step("John 3:99"))
        assertNull(step("Matthew 5-7"))
        assertNull(step("x"))
    }
}
