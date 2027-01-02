package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseRef
import com.application.bibleapp.data.remote.YouVersionBusyException
import com.application.bibleapp.data.remote.YouVersionSearchPage
import com.application.bibleapp.utils.SearchQuery
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Word search in a licensed version through YouVersion (#382). Verse text here is made up, never
 * licensed Scripture (CLAUDE.md): each verse is "word<chapter>_<verse>", plus "amor" where a test
 * wants a match.
 */
class LicensedWordSearchTest {

    private val pages = mutableListOf<YouVersionSearchPage>()
    private val pageRequests = mutableListOf<String?>()
    private val chapterRequests = mutableListOf<Pair<Int, Int>>()
    private val saved = mutableSetOf<Pair<Int, Int>>()
    private val busyChapters = mutableSetOf<Pair<Int, Int>>()
    private var busyAsked = 0
    private var online = true
    private var searchFails: Exception? = null
    /** Verses whose text has the word "amor"; null: every verse has it. */
    private var matching: Set<VerseRef>? = null
    /** What the phone's own search of the saved chapters finds. */
    private var savedSearch = emptyList<VerseUI>()
    private var fullySaved = false

    private fun verse(ref: VerseRef, text: String) =
        VerseUI(id = null, text = text, bookId = ref.bookId, chapter = ref.chapter, verse = ref.verse)

    private fun chapterText(bookId: Int, chapter: Int) = (1..30).map { v ->
        val ref = VerseRef(bookId, chapter, v)
        verse(ref, if (matching == null || ref in matching!!) "el amor $chapter $v" else "otra cosa $chapter $v")
    }

    private val search = LicensedWordSearch(
        searchPage = { _, token ->
            pageRequests += token
            searchFails?.let { throw it }
            pages.removeAt(0)
        },
        loadChapter = { bookId, chapter ->
            val key = bookId to chapter
            when {
                key in saved -> ChapterLoad(chapterText(bookId, chapter))
                key in busyChapters -> {
                    busyAsked++
                    ChapterLoad(emptyList(), ChapterProblem.BUSY)
                }
                else -> {
                    chapterRequests += key
                    saved += key
                    ChapterLoad(chapterText(bookId, chapter))
                }
            }
        },
        searchSaved = { savedSearch },
        isFullySaved = { fullySaved },
        isOnline = { online }
    )

    private fun page(vararg refs: VerseRef, next: String? = null, insteadFor: String? = null) =
        YouVersionSearchPage(refs.toList(), insteadFor, next)

    private fun refs(count: Int, start: Int = 1) = (start until start + count).map { VerseRef(43, it, 1) }.toTypedArray()

    @Test
    fun `finds verses in chapters never opened, with their text, in YouVersion's order`() = runTest {
        pages += page(VerseRef(62, 4, 8), VerseRef(43, 3, 16))

        val result = search.search("amor")

        assertEquals(listOf(VerseRef(62, 4, 8), VerseRef(43, 3, 16)), result.verses.map { VerseRef(it.bookId!!, it.chapter!!, it.verse!!) })
        assertEquals("el amor 4 8", result.verses.first().text)
        assertFalse(result.savedChaptersOnly)
        assertNull(result.loadMore)
    }

    @Test
    fun `a saved chapter costs no request, and one chapter is fetched once for many verses`() = runTest {
        saved += 43 to 3
        pages += page(VerseRef(43, 3, 16), VerseRef(43, 3, 17), VerseRef(62, 4, 8), VerseRef(62, 4, 16))

        search.search("amor")

        assertEquals(listOf(62 to 4), chapterRequests)
    }

    @Test
    fun `the first batch comes at once, the rest a batch at a time`() = runTest {
        pages += page(*refs(20))

        val first = search.search("amor")
        assertEquals(LicensedWordSearch.BATCH_SIZE, first.verses.size)
        assertEquals(LicensedWordSearch.BATCH_SIZE, chapterRequests.size)

        val second = first.loadMore!!()
        assertEquals(2 * LicensedWordSearch.BATCH_SIZE, second.verses.size)
        val third = second.loadMore!!()
        assertEquals(20, third.verses.size)
        assertNull(third.loadMore)
    }

    @Test
    fun `the next page is asked for only when the batch needs it`() = runTest {
        pages += page(*refs(10), next = "p2")
        pages += page(*refs(10, start = 11))

        val first = search.search("amor")
        assertEquals(listOf<String?>(null), pageRequests)

        first.loadMore!!()
        assertEquals(listOf(null, "p2"), pageRequests)
    }

    @Test
    fun `a verse on two pages is listed once`() = runTest {
        pages += page(VerseRef(43, 3, 16), next = "p2")
        pages += page(VerseRef(43, 3, 16), VerseRef(43, 3, 17))

        val result = search.search("amor")

        assertEquals(listOf(16, 17), result.verses.map { it.verse })
    }

    @Test
    fun `verses that only relate to the words are left out, and a batch of only those ends the list`() = runTest {
        matching = setOf(VerseRef(58, 7, 1), VerseRef(58, 7, 17))
        val related = (2..16).map { VerseRef(58, 7, it) }
        pages += page(VerseRef(58, 7, 1), VerseRef(58, 7, 17), *related.toTypedArray(), next = "p2")

        var result = search.search("amor")
        while (result.loadMore != null) result = result.loadMore!!()

        assertEquals(listOf(1, 17), result.verses.map { it.verse })
        assertEquals(listOf<String?>(null), pageRequests) // never asked for page 2
    }

    @Test
    fun `a corrected spelling keeps every result and says so`() = runTest {
        matching = emptySet()
        pages += page(VerseRef(43, 3, 16), insteadFor = "amorr")

        val result = search.search("amorr")

        assertEquals(1, result.verses.size)
        assertEquals("amorr", result.closeMatchesFor)
    }

    @Test
    fun `offline it searches the saved chapters and says so`() = runTest {
        savedSearch = listOf(verse(VerseRef(1, 1, 1), "amor guardado"))
        online = false

        val result = search.search("amor")

        assertEquals(savedSearch, result.verses)
        assertTrue(result.savedChaptersOnly)
        assertTrue(pageRequests.isEmpty())
    }

    @Test
    fun `too many requests falls back to the saved chapters`() = runTest {
        savedSearch = listOf(verse(VerseRef(1, 1, 1), "amor guardado"))
        searchFails = YouVersionBusyException(retryAfterSeconds = 30)

        val result = search.search("amor")

        assertEquals(savedSearch, result.verses)
        assertTrue(result.savedChaptersOnly)
    }

    @Test
    fun `when not even the first chapter loads, the saved chapters are searched`() = runTest {
        busyChapters += 43 to 3
        pages += page(VerseRef(43, 3, 16))

        val result = search.search("amor")

        assertTrue(result.savedChaptersOnly)
    }

    @Test
    fun `a chapter that can't load later keeps what was found and retries from there`() = runTest {
        pages += page(*refs(12))
        busyChapters += 43 to 10

        val first = search.search("amor")
        val failed = first.loadMore!!()
        assertEquals(9, failed.verses.size) // chapter 9, then 10 is busy
        assertTrue(failed.moreFailed)
        assertNotNull(failed.loadMore)

        busyChapters.clear()
        val retried = failed.loadMore!!()
        assertEquals(12, retried.verses.size)
        assertFalse(retried.moreFailed)
        assertNull(retried.loadMore)
    }

    @Test
    fun `after a 429 the rest of the batch isn't asked for (#636)`() = runTest {
        pages += page(*refs(16))
        val first = search.search("amor")
        busyChapters += (9..16).map { 43 to it }
        chapterRequests.clear()

        val failed = first.loadMore!!()

        assertTrue(failed.moreFailed)
        assertEquals(8, failed.verses.size)
        assertEquals(1, busyAsked) // the fake answers at once, so the first refusal stops the rest
    }

    @Test
    fun `one search never looks at more than its limit (#636)`() = runTest {
        matching = (1..2000).filter { it % 8 == 1 }.map { VerseRef(43, it, 1) }.toSet() // one in eight has the word
        repeat(10) { n -> pages += page(*refs(99, start = n * 99 + 1), next = "p${n + 2}") }

        var result = search.search("amor")
        while (result.loadMore != null) result = result.loadMore!!()

        assertTrue(result.truncated)
        assertEquals(6, pageRequests.size)
        assertTrue(chapterRequests.size < LicensedWordSearch.MAX_RESULTS + LicensedWordSearch.BATCH_SIZE)
    }

    @Test
    fun `a batch with the words but not the phrase doesn't end the list (#648)`() = runTest {
        // "el amor <chapter> 1": only chapter 1's has the phrase, and it comes in the second batch.
        pages += page(*refs(LicensedWordSearch.BATCH_SIZE, start = 2), VerseRef(43, 1, 1))

        var result = search.search("\"amor 1\"")
        assertEquals(emptyList<VerseUI>(), result.verses)
        while (result.loadMore != null) result = result.loadMore!!()

        assertEquals(listOf(1), result.verses.map { it.chapter })
    }

    /** The phone's own search over made-up saved verses, by the rule every version shares. */
    private fun savedMatches(query: String, verses: List<VerseUI>) = verses.filter { SearchQuery.parse(query).matches(it.text) }

    @Test
    fun `online finds the longer words the saved chapters have, as offline does (#659)`() = runTest {
        val chapter = listOf(
            verse(VerseRef(20, 1, 1), "a wicked fox ran"),
            verse(VerseRef(20, 1, 2), "the fox and its wickedness"),
            verse(VerseRef(20, 1, 3), "an unwicked hen slept"),
            verse(VerseRef(20, 1, 4), "the hen slept")
        )
        // YouVersion's order: the whole word, then verses that only relate to it.
        val related = (2..18).map { VerseRef(43, it, 1) }
        pages += page(VerseRef(20, 1, 1), *related.toTypedArray(), next = "p2")
        val search = LicensedWordSearch(
            searchPage = { _, _ -> pages.removeAt(0) },
            loadChapter = { book, number -> ChapterLoad(if (book == 20) chapter else listOf(verse(VerseRef(book, number, 1), "a quiet field"))) },
            searchSaved = { savedMatches(it, chapter) },
            isFullySaved = { false },
            isOnline = { online }
        )

        var found = search.search("wicked")
        while (found.loadMore != null) found = found.loadMore!!()
        online = false
        val offline = search.search("wicked")

        assertEquals(listOf(1, 2), found.verses.map { it.verse }) // each once, not "unwicked" (#95)
        assertEquals(found.verses.map { it.ref }, offline.verses.map { it.ref })
        assertFalse(found.truncated)
        assertFalse(found.savedChaptersOnly)
    }

    @Test
    fun `saved matches wait for YouVersion's list to end (#659)`() = runTest {
        savedSearch = listOf(verse(VerseRef(1, 1, 1), "amores guardados"))
        pages += page(*refs(12))

        val first = search.search("amor")
        assertEquals(LicensedWordSearch.BATCH_SIZE, first.verses.size)

        val all = first.loadMore!!()
        assertEquals(13, all.verses.size)
        assertEquals(VerseRef(1, 1, 1), all.verses.last().ref)
    }

    @Test
    fun `saved matches never take the list past its limit (#659)`() = runTest {
        savedSearch = (1..LicensedWordSearch.MAX_RESULTS).map { verse(VerseRef(1, it, 1), "amores $it") }
        pages += page(VerseRef(43, 3, 16))

        val result = search.search("amor")

        assertEquals(LicensedWordSearch.MAX_RESULTS, result.verses.size)
        assertTrue(result.truncated)

        online = false
        assertTrue(search.search("amor").truncated) // offline too
    }

    @Test
    fun `the count is a minimum until every chapter is saved (#703)`() = runTest {
        pages += page(*refs(12))
        val first = search.search("amor")
        assertFalse(first.mayMissSome) // still loading: that's what loadMore says
        val all = first.loadMore!!()
        assertEquals(null, all.loadMore)
        assertTrue(all.mayMissSome)
        assertFalse(all.truncated) // it didn't stop at the limit, so nothing says so

        fullySaved = true
        pages += page(*refs(12))
        assertFalse(search.search("amor").loadMore!!().mayMissSome)
    }

    @Test
    fun `close matches and the saved chapters alone aren't a minimum (#703)`() = runTest {
        pages += page(VerseRef(43, 3, 16), insteadFor = "amro")
        assertFalse(search.search("amro").mayMissSome)

        online = false
        assertFalse(search.search("amor").mayMissSome)
    }

    @Test
    fun `the minimum is kept when the phrases are marked (#703)`() = runTest {
        pages += page(VerseRef(43, 3, 16))
        assertTrue(search.search("el amor").markPhrases("el amor").mayMissSome)
    }

    @Test
    fun `a version is fully saved only with every chapter it has (#703)`() {
        val structure = mapOf(1 to mapOf(1 to 31, 2 to 25), 65 to mapOf(1 to 25))
        assertTrue(LicensedWordSearch.isFullySaved(structure, setOf(1 to 1, 1 to 2, 65 to 1)))
        assertFalse(LicensedWordSearch.isFullySaved(structure, setOf(1 to 1, 1 to 2)))
        assertFalse(LicensedWordSearch.isFullySaved(structure, setOf(1 to 1, 1 to 3, 65 to 1)))
        assertFalse(LicensedWordSearch.isFullySaved(emptyMap(), setOf(1 to 1)))
    }

    @Test
    fun `a phrase none of the verses looked at have isn't said to be nowhere (#649)`() = runTest {
        // Every verse has both words, never together.
        repeat(10) { n -> pages += page(*refs(99, start = n * 99 + 1), next = "p${n + 2}") }

        var result = search.search("\"amor el\"")
        while (result.loadMore != null) result = result.loadMore!!()

        assertEquals(emptyList<VerseUI>(), result.verses)
        assertTrue(result.truncated)
    }
}
