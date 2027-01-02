package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.repository.WordSearchPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VerseSearchTest {

    /** Records every search it runs and answers with one verse naming the query and version. */
    private class FakeSearch(private val latencyMillis: Long = 0) {
        val calls = mutableListOf<Pair<String, String>>()
        var failWith: Exception? = null

        suspend fun search(query: String, versionId: String): WordSearchPage {
            calls += query to versionId
            delay(latencyMillis)
            failWith?.let { throw it }
            return WordSearchPage(listOf(VerseUI(id = null, text = "$query@$versionId", bookId = 1, chapter = 1, verse = 1)))
        }
    }

    private fun TestScope.verseSearch(fake: FakeSearch, versionId: () -> String = { "kjv" }) =
        VerseSearch(this, fake::search, versionId)

    @Test
    fun `typing does not show no results before a search has run`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onQueryChange("love")
        advanceTimeBy(VerseSearch.DEBOUNCE_MILLIS - 1)
        runCurrent()

        assertEquals("love", search.query.value)
        assertEquals(SearchUiState(), search.state.value)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun `search runs once typing pauses, only for the final text`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onQueryChange("lo")
        advanceTimeBy(100)
        search.onQueryChange("lov")
        advanceTimeBy(100)
        search.onQueryChange("love")
        advanceUntilIdle()

        assertEquals(listOf("love" to "kjv"), fake.calls)
        assertEquals("love", search.state.value.query)
        assertEquals(listOf("love@kjv"), search.state.value.results.map { it.text })
        assertFalse(search.state.value.isSearching)
    }

    @Test
    fun `shows searching while the query runs, keeping previous results`() = runTest {
        val fake = FakeSearch(latencyMillis = 1_000)
        val search = verseSearch(fake)
        search.onQueryChange("love")
        advanceUntilIdle()

        search.onQueryChange("faith")
        advanceTimeBy(VerseSearch.DEBOUNCE_MILLIS + 1)

        assertTrue(search.state.value.isSearching)
        assertEquals("love", search.state.value.query)
        assertEquals(listOf("love@kjv"), search.state.value.results.map { it.text })
    }

    @Test
    fun `a slow earlier search never overwrites a newer one`() = runTest {
        val fake = FakeSearch(latencyMillis = 1_000)
        val search = verseSearch(fake)

        search.onQueryChange("love")
        search.submit()
        advanceTimeBy(500) // "love" is mid-search
        search.onQueryChange("faith")
        search.submit()
        advanceUntilIdle()

        assertEquals("faith", search.state.value.query)
        assertEquals(listOf("faith@kjv"), search.state.value.results.map { it.text })
    }

    @Test
    fun `submit searches right away`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onQueryChange("love")
        search.submit()
        runCurrent()

        assertEquals(listOf("love" to "kjv"), fake.calls)
        assertEquals("love", search.state.value.query)
    }

    @Test
    fun `one character only searches when submitted`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onQueryChange("a")
        advanceUntilIdle()
        assertTrue(fake.calls.isEmpty())

        search.submit()
        advanceUntilIdle()
        assertEquals(listOf("a" to "kjv"), fake.calls)
    }

    @Test
    fun `one Chinese character is a word, so it searches as typed`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onQueryChange("爱")
        advanceUntilIdle()
        assertEquals(listOf("爱" to "kjv"), fake.calls)
    }

    @Test
    fun `clearing the text goes back to idle and cancels a pending search`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)
        search.onQueryChange("love")
        advanceUntilIdle()

        search.onQueryChange("faith")
        search.onQueryChange("")
        advanceUntilIdle()

        assertEquals(SearchUiState(), search.state.value)
        assertEquals(listOf("love" to "kjv"), fake.calls)
    }

    @Test
    fun `trailing whitespace does not search again`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)
        search.onQueryChange("love")
        advanceUntilIdle()

        search.onQueryChange("love ")
        advanceUntilIdle()

        assertEquals(1, fake.calls.size)
    }

    @Test
    fun `a failed search reports an error instead of no results`() = runTest {
        val fake = FakeSearch().apply { failWith = IllegalStateException("DB not initialized") }
        val search = verseSearch(fake)

        search.onQueryChange("love")
        advanceUntilIdle()

        assertTrue(search.state.value.hasError)
        assertEquals("love", search.state.value.query)

        fake.failWith = null
        search.submit()
        advanceUntilIdle()
        assertFalse(search.state.value.hasError)
        assertEquals(listOf("love@kjv"), search.state.value.results.map { it.text })
    }

    @Test
    fun `switching version searches the shown query again in the new version`() = runTest {
        val fake = FakeSearch()
        var version = "kjv"
        val search = verseSearch(fake) { version }
        search.onQueryChange("love")
        advanceUntilIdle()

        version = "bsb"
        search.onVersionChange()
        advanceUntilIdle()

        assertEquals(listOf("love@bsb"), search.state.value.results.map { it.text })
    }

    @Test
    fun `switching version drops the old results at once, and results carry their version (#646)`() = runTest {
        val fake = FakeSearch(latencyMillis = 1_000)
        var version = "kjv"
        val search = verseSearch(fake) { version }
        search.onQueryChange("love")
        advanceUntilIdle()
        assertEquals("kjv", search.state.value.versionId)

        version = "yv-1"
        search.onVersionChange()

        // Before the new search has even started, let alone answered.
        val waiting = SearchUiState(query = "love", versionId = "yv-1", isSearching = true)
        assertEquals(waiting, search.state.value)
        advanceTimeBy(999)
        assertEquals(waiting, search.state.value)

        advanceUntilIdle()
        assertEquals("yv-1", search.state.value.versionId)
        assertEquals(listOf("love@yv-1"), search.state.value.results.map { it.text })
        assertFalse(search.state.value.isSearching)
    }

    /** Every state [search] shows has only verses of the version it names; returns what to stop. */
    private fun TestScope.checkVersions(search: VerseSearch) = launch {
        search.state.collect { state ->
            state.results.forEach { assertEquals(state.versionId, it.text.substringAfter('@')) }
        }
    }

    @Test
    fun `an old version's search still running never shows under the new one (#646)`() = runTest {
        var version = "slow"
        // The slow version's answer comes even after it's cancelled, as an answer or an error.
        for (fails in listOf(false, true)) {
            version = "slow"
            val search = VerseSearch(this, { query, versionId ->
                withContext(NonCancellable) { delay(if (versionId == "slow") 5_000 else 100) }
                if (versionId == "slow" && fails) throw IllegalStateException("closed")
                WordSearchPage(listOf(VerseUI(id = null, text = "$query@$versionId", bookId = 1, chapter = 1, verse = 1)))
            }, { version })
            val check = checkVersions(search)
            search.onQueryChange("love")
            search.submit()
            advanceTimeBy(1_000)

            version = "fast"
            search.onVersionChange()
            advanceUntilIdle()

            assertEquals("fast", search.state.value.versionId)
            assertEquals(listOf("love@fast"), search.state.value.results.map { it.text })
            assertFalse(search.state.value.hasError)
            check.cancel()
        }
    }

    @Test
    fun `switching version while more results load drops the old batch (#646, #636)`() = runTest {
        var version = "nasb"
        fun verse(versionId: String, n: Int) = VerseUI(id = null, text = "$n@$versionId", bookId = 1, chapter = 1, verse = n)
        val search = VerseSearch(this, { _, versionId ->
            WordSearchPage(listOf(verse(versionId, 1)), loadMore = {
                withContext(NonCancellable) { delay(LOAD_MILLIS) }
                WordSearchPage(listOf(verse(versionId, 1), verse(versionId, 2)))
            })
        }, { version })
        val check = checkVersions(search)
        val screen = launch { search.loadAll() }
        search.onQueryChange("love")
        search.submit()
        advanceTimeBy(LOAD_MILLIS / 2)
        assertTrue(search.state.value.isLoadingMore)

        version = "esv"
        search.onVersionChange()
        assertTrue(search.state.value.results.isEmpty())
        advanceUntilIdle()

        assertEquals("esv", search.state.value.versionId)
        assertEquals(listOf("1@esv", "2@esv"), search.state.value.results.map { it.text })
        assertTrue(search.state.value.isComplete)
        screen.cancel()
        check.cancel()
    }

    @Test
    fun `switching version while typing searches the typed words, not the shown ones (#646)`() = runTest {
        val fake = FakeSearch()
        var version = "kjv"
        val search = verseSearch(fake) { version }
        search.onQueryChange("love")
        advanceUntilIdle()

        search.onQueryChange("faith")
        version = "bsb"
        search.onVersionChange()
        advanceUntilIdle()

        assertEquals(listOf("love" to "kjv", "faith" to "bsb"), fake.calls)
        assertEquals("faith", search.state.value.query)
    }

    @Test
    fun `switching version with nothing searched does nothing`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)

        search.onVersionChange()
        advanceUntilIdle()

        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun `loadMore shows the next results, says when it fails, and retries (#382)`() = runTest {
        val first = VerseUI(id = null, text = "a", bookId = 1, chapter = 1, verse = 1)
        val second = VerseUI(id = null, text = "b", bookId = 1, chapter = 1, verse = 2)
        var fail = true
        val last = WordSearchPage(listOf(first, second))
        lateinit var more: suspend () -> WordSearchPage
        more = { if (fail) WordSearchPage(listOf(first), loadMore = more, moreFailed = true) else last }
        val search = VerseSearch(this, { _, _ -> WordSearchPage(listOf(first), loadMore = more) }, { "yv-89" })

        search.onQueryChange("amor")
        advanceUntilIdle()
        assertTrue(search.state.value.canLoadMore)

        search.loadMore()
        advanceUntilIdle()
        assertTrue(search.state.value.moreFailed)
        assertEquals(1, search.state.value.results.size)

        fail = false
        search.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(first, second), search.state.value.results)
        assertFalse(search.state.value.canLoadMore)
        assertFalse(search.state.value.moreFailed)

        search.loadMore() // nothing more: no-op
        advanceUntilIdle()
        assertEquals(2, search.state.value.results.size)
    }

    @Test
    fun `in By meaning only the text changes, no word search runs (#435)`() = runTest {
        val fake = FakeSearch()
        val search = verseSearch(fake)
        search.onQueryChange("love")
        advanceUntilIdle()

        search.onQueryChange("I feel alone", search = false)
        advanceUntilIdle()

        assertEquals("I feel alone", search.query.value)
        assertEquals(SearchUiState(), search.state.value)
        assertEquals(listOf("love" to "kjv"), fake.calls)

        search.submit() // back to Exact words
        advanceUntilIdle()
        assertEquals("I feel alone" to "kjv", fake.calls.last())
    }

    /** A licensed version's search: [total] verses, one more with each load, each taking [LOAD_MILLIS]. */
    private class FakePagedSearch(private val total: Int) {
        val loads = mutableListOf<String>()
        var failAt: Int? = null

        fun search(query: String): WordSearchPage = page(query, 1, failed = false)

        private fun page(query: String, count: Int, failed: Boolean): WordSearchPage = WordSearchPage(
            verses = (1..count).map { VerseUI(id = null, text = "$query $it", bookId = 1, chapter = 1, verse = it) },
            loadMore = if (count == total) null else ({
                loads += query
                delay(LOAD_MILLIS)
                if (failAt == count + 1) page(query, count, failed = true) else page(query, count + 1, failed = false)
            }),
            moreFailed = failed
        )
    }

    @Test
    fun `all results load without a scroll while the screen is shown (#636)`() = runTest {
        val fake = FakePagedSearch(total = 5)
        val search = VerseSearch(this, { query, _ -> fake.search(query) }, { "yv-89" })
        val screen = launch { search.loadAll() }

        search.onQueryChange("amor")
        search.submit()
        runCurrent()
        assertEquals(1, search.state.value.results.size)
        assertTrue(search.state.value.isFindingMore)

        advanceTimeBy(LOAD_MILLIS + 1)
        assertEquals(2, search.state.value.results.size)
        assertFalse(search.state.value.isComplete)

        advanceUntilIdle()
        assertEquals(5, search.state.value.results.size)
        assertTrue(search.state.value.isComplete)
        assertEquals(4, fake.loads.size)
        screen.cancel()
    }

    @Test
    fun `a licensed version's count stays a minimum on the screen (#703)`() = runTest {
        val found = listOf(VerseUI(id = null, text = "made up", bookId = 1, chapter = 1, verse = 1))
        val search = VerseSearch(this, { query, _ -> WordSearchPage(found, mayMissSome = query == "amor") }, { "yv-89" })
        search.onQueryChange("amor")
        advanceUntilIdle()
        assertFalse(search.state.value.isComplete)

        search.onQueryChange("gracia")
        advanceUntilIdle()
        assertTrue(search.state.value.isComplete)
    }

    @Test
    fun `a failed load stops until Retry, which then finds the rest (#636)`() = runTest {
        val fake = FakePagedSearch(total = 5).apply { failAt = 3 }
        val search = VerseSearch(this, { query, _ -> fake.search(query) }, { "yv-89" })
        val screen = launch { search.loadAll() }

        search.onQueryChange("amor")
        advanceUntilIdle()
        assertTrue(search.state.value.moreFailed)
        assertEquals(2, search.state.value.results.size)
        assertEquals(2, fake.loads.size) // never asked again by itself

        fake.failAt = null
        search.loadMore()
        advanceUntilIdle()
        assertEquals(5, search.state.value.results.size)
        assertTrue(search.state.value.isComplete)
        screen.cancel()
    }

    @Test
    fun `leaving the screen or searching something else stops the loading (#636)`() = runTest {
        val fake = FakePagedSearch(total = 50)
        val search = VerseSearch(this, { query, _ -> fake.search(query) }, { "yv-89" })
        val screen = launch { search.loadAll() }
        search.onQueryChange("amor")
        search.submit()
        advanceTimeBy(LOAD_MILLIS * 3 + 1)

        search.onQueryChange("gracia")
        val before = fake.loads.count { it == "amor" }
        advanceTimeBy(VerseSearch.DEBOUNCE_MILLIS + LOAD_MILLIS * 2 + 1)
        assertEquals(before, fake.loads.count { it == "amor" })
        assertTrue(fake.loads.count { it == "gracia" } > 1)

        screen.cancel()
        advanceUntilIdle()
        val left = fake.loads.size
        advanceTimeBy(LOAD_MILLIS * 10)
        assertEquals(left, fake.loads.size)
        assertFalse(search.state.value.isComplete)

        val back = launch { search.loadAll() } // coming back carries on
        advanceUntilIdle()
        assertTrue(search.state.value.isComplete)
        back.cancel()
    }

    private companion object {
        const val LOAD_MILLIS = 1_000L
    }
}
