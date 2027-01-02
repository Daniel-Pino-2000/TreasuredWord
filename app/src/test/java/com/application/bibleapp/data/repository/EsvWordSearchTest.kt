package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.EsvBusyException
import com.application.bibleapp.data.remote.EsvSearchPage
import com.application.bibleapp.data.remote.EsvSearchResult
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.utils.SearchQuery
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

    private val saved = listOf(saved(19, 23, 1, "A saved verse, made up"))

    private fun saved(book: Int, chapter: Int, verse: Int, text: String) =
        VerseUI(id = 1, text = text, bookId = book, chapter = chapter, verse = verse)

    private val WordSearchPage.refs get() = verses.map { it.ref }

    private fun search(online: Boolean = true, saved: List<VerseUI> = emptyList(), pages: suspend (Int) -> EsvSearchPage): Pair<EsvWordSearch, MutableList<Int>> {
        val asked = mutableListOf<Int>()
        return EsvWordSearch(
            searchPage = { _, page -> asked += page; pages(page) },
            searchSaved = { query -> saved.filter { SearchQuery.parse(query).matches(it.text) } },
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
        val (search, asked) = search(online = false, saved = saved) { error("not asked") }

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
            searchSaved = { emptyList() },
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

    @Test
    fun `longer words in the saved chapters are put in Bible order, for no query (#707)`() = runTest {
        val longer = listOf(
            saved(1, 1, 100, "Made-up verse"), // Crossway sends this one too
            saved(1, 2, 1, "Nothing madeup here"),
            saved(2, 1, 7, "A madeup verse"),
            saved(66, 1, 1, "Another madeup one")
        )
        val (search, asked) = search(saved = longer) { page -> fullPage(page, total = 200, hasMore = page < 2) }

        val first = search.search("made")
        assertEquals(100, first.verses.size) // the saved ones are all past Genesis 1:100
        assertEquals(200, first.inBibleOrder!!.total)

        val all = first.loadMore!!.invoke()
        assertEquals(203, all.verses.size)
        assertEquals(first.refs, all.refs.take(100))
        assertEquals(listOf(VerseRef(1, 2, 1), VerseRef(2, 1, 7), VerseRef(2, 2, 1)), all.refs.subList(100, 103))
        assertEquals(VerseRef(66, 1, 1), all.refs.last())
        assertEquals(203, all.inBibleOrder!!.total)
        assertFalse(all.truncated)
        assertTrue(all.mayMissSome)
        assertEquals(listOf(1, 2), asked)
    }

    @Test
    fun `a word Crossway doesn't have is still found in the saved chapters (#707)`() = runTest {
        val (search, asked) = search(saved = listOf(saved(19, 23, 1, "A madeup verse"))) { EsvSearchPage(emptyList(), hasMore = false, total = 0) }

        val page = search.search("madeu")

        assertEquals(listOf(VerseRef(19, 23, 1)), page.refs)
        assertFalse(page.savedChaptersOnly)
        assertEquals(listOf(1), asked)
    }

    @Test
    fun `saved matches never take the list past five hundred, nor cost another query (#707)`() = runTest {
        // Crossway's 450 and 60 longer words in its fifth book: cut in that book.
        val longer = (1..60).map { saved(5, 4, it, "A madeup verse") }
        val (search, asked) = search(saved = longer) { page ->
            val sent = fullPage(page, total = 450, hasMore = page < 5)
            if (page < 5) sent else sent.copy(results = sent.results.take(50), received = 50)
        }

        var page = search.search("made")
        assertFalse(page.inBibleOrder!!.fits) // the bar would stop short of its end
        while (page.loadMore != null) page = page.loadMore!!.invoke()

        assertEquals(EsvWordSearch.MAX_RESULTS, page.verses.size)
        assertEquals(page.refs.size, page.refs.toSet().size)
        assertTrue(page.truncated)
        assertEquals(BibleOrder(VerseRef(5, 5, 40), total = 510, fits = false), page.inBibleOrder)
        assertEquals(listOf(1, 2, 3, 4, 5), asked)
    }

    @Test
    fun `a full list asks for no more pages (#707)`() = runTest {
        val longer = (1..100).map { saved(1, 0, it, "A madeup verse") }
        val (search, asked) = search(saved = longer) { page -> fullPage(page, total = 1234) }

        var page = search.search("made")
        while (page.loadMore != null) page = page.loadMore!!.invoke()

        assertEquals(EsvWordSearch.MAX_RESULTS, page.verses.size)
        assertTrue(page.truncated)
        assertEquals(VerseRef(4, 4, 100), page.inBibleOrder!!.upTo)
        assertEquals(listOf(1, 2, 3, 4), asked)
    }

    @Test
    fun `it says whole words only, except for a finished phrase or the saved chapters (#707)`() = runTest {
        val (search, _) = search { EsvSearchPage(listOf(result(1)), hasMore = false) }
        assertTrue(search.search("made").wholeWordsOnly)
        assertTrue(search.search("made verse").wholeWordsOnly)
        assertFalse(search.search("\"made up\"").wholeWordsOnly) // whole words in every version (#648)
        val (offline, _) = search(online = false, saved = saved) { error("not asked") }
        assertFalse(offline.search("made").wholeWordsOnly)
    }
}
