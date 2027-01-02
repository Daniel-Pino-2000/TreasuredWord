package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.EsvBusyException
import com.application.bibleapp.data.remote.EsvSearchPage
import com.application.bibleapp.data.remote.EsvSearchResult
import com.application.bibleapp.data.remote.VerseRef
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Word search in the ESV goes through Crossway's search, one page at a time (#377). Made-up text. */
class EsvWordSearchTest {

    private fun result(verse: Int) = EsvSearchResult(VerseRef(43, 1, verse), "Made-up verse $verse")

    private val saved = listOf(VerseUI(id = 1, text = "A saved verse", bookId = 19, chapter = 23, verse = 1))

    private fun search(online: Boolean = true, pages: suspend (Int) -> EsvSearchPage): Pair<EsvWordSearch, MutableList<Int>> {
        val asked = mutableListOf<Int>()
        return EsvWordSearch(
            searchPage = { _, page -> asked += page; pages(page) },
            searchSaved = { saved },
            isOnline = { online }
        ) to asked
    }

    @Test
    fun `the first page is shown, and the next asked for by loadMore`() = runTest {
        val (search, asked) = search { page -> EsvSearchPage(listOf(result(page * 2 - 1), result(page * 2)), hasMore = page < 2) }

        val first = search.search("made")
        assertEquals(listOf(1, 2), first.verses.map { it.verse })
        assertEquals(listOf(1), asked)

        val second = first.loadMore!!.invoke()
        assertEquals(listOf(1, 2, 3, 4), second.verses.map { it.verse })
        assertNull(second.loadMore)
        assertEquals(listOf(1, 2), asked)
    }

    @Test
    fun `offline it searches the saved chapters and says so`() = runTest {
        val (search, asked) = search(online = false) { error("not asked") }

        val page = search.search("made")

        assertTrue(page.savedChaptersOnly)
        assertEquals(saved, page.verses)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `throttled, it falls back to the saved chapters`() = runTest {
        val (search, _) = search { throw EsvBusyException(30) }

        assertTrue(search.search("made").savedChaptersOnly)
    }

    @Test
    fun `a later page that fails offers Retry and keeps what's shown`() = runTest {
        val (search, _) = search { page -> if (page == 1) EsvSearchPage(listOf(result(1)), hasMore = true) else throw EsvBusyException(null) }

        val failed = search.search("made").loadMore!!.invoke()

        assertTrue(failed.moreFailed)
        assertEquals(listOf(1), failed.verses.map { it.verse })
        assertNotNull(failed.loadMore)
    }

    /** A hundred made-up verses a page, as the server sends them: a chapter of [book] each. */
    @Test
    fun `the count is a minimum online, as Crossway leaves out longer words (#703)`() = runTest {
        val (search, _) = search { EsvSearchPage(listOf(result(1)), hasMore = false, total = 1) }
        assertTrue(search.search("made").mayMissSome)
    }

    private fun fullPage(page: Int, book: Int = page, total: Int? = null, hasMore: Boolean = true) =
        EsvSearchPage((1..100).map { EsvSearchResult(VerseRef(book, page, it), "Made-up verse") }, hasMore, total)

    @Test
    fun `a common word is listed whole, a query for every hundred verses (#645)`() = runTest {
        val (search, asked) = search { page ->
            if (page < 3) fullPage(page, total = 245) else EsvSearchPage((1..45).map { result(it) }, hasMore = false, total = 245)
        }

        var page = search.search("made")
        assertEquals(BibleOrder(VerseRef(1, 1, 100), total = 245, fits = true), page.inBibleOrder)
        assertFalse(page.truncated)
        while (page.loadMore != null) page = page.loadMore!!.invoke()

        assertEquals(245, page.verses.size)
        assertFalse(page.truncated)
        assertEquals(listOf(1, 2, 3), asked)
    }

    @Test
    fun `no more than five hundred are listed, for five queries, and it says where it stopped (#645)`() = runTest {
        val (search, asked) = search { page -> fullPage(page, total = 1234) }

        var page = search.search("made")
        while (page.loadMore != null) page = page.loadMore!!.invoke()

        assertEquals(EsvWordSearch.MAX_RESULTS, page.verses.size)
        assertTrue(page.truncated) // so Search doesn't say the ESV has just five hundred (#596)
        assertFalse(page.moreFailed)
        assertEquals(BibleOrder(VerseRef(5, 5, 100), total = 1234, fits = false), page.inBibleOrder)
        assertEquals(listOf(1, 2, 3, 4, 5), asked)
    }

    @Test
    fun `verses left out never cost more queries, and end the exact total (#645)`() = runTest {
        val (search, asked) = search { page ->
            val sent = fullPage(page, total = 1234)
            sent.copy(results = sent.results.map { if (it.ref.verse % 2 == 0) it.copy(text = "Another verse") else it })
        }

        var page = search.search("made")
        assertNull(page.inBibleOrder!!.total)
        while (page.loadMore != null) page = page.loadMore!!.invoke()

        assertEquals(250, page.verses.size)
        assertTrue(page.truncated)
        assertEquals(5, asked.size)
    }

    @Test
    fun `a result that couldn't be read ends the exact total too (#645)`() = runTest {
        val (search, _) = search { EsvSearchPage(listOf(result(1)), hasMore = true, total = 300, received = 2) }

        assertNull(search.search("made").inBibleOrder!!.total)
    }

    @Test
    fun `a phrase is asked for Crossway's way, and verses without it are left out (#644, #648)`() = runTest {
        val asked = mutableListOf<String>()
        val search = EsvWordSearch(
            searchPage = { query, _ ->
                asked += query
                EsvSearchPage(listOf(result(1), EsvSearchResult(VerseRef(43, 1, 2), "A verse made up")), hasMore = false)
            },
            searchSaved = { saved },
            isOnline = { true }
        )

        assertEquals(listOf(1), search.search("“made up verse”").verses.map { it.verse })
        assertEquals(listOf("\"made up verse\""), asked)
    }

    @Test
    fun `the verses with several words together are known, on every page (#648)`() = runTest {
        val (search, _) = search { page ->
            EsvSearchPage(listOf(result(page), EsvSearchResult(VerseRef(43, 2, page), "A verse made up")), hasMore = page < 2)
        }

        val first = search.search("made up verse").markPhrases("made up verse")
        assertEquals(2, first.verses.size)
        assertEquals(setOf(VerseRef(43, 1, 1)), first.phraseVerses)
        assertEquals(setOf(VerseRef(43, 1, 1), VerseRef(43, 1, 2)), first.loadMore!!.invoke().phraseVerses)
        assertTrue(search.search("made").markPhrases("made").phraseVerses.isEmpty())
    }
}
