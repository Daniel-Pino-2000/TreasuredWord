package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.PassageVerse
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.YouVersionBibles
import com.application.bibleapp.utils.CRISIS_COMFORT_VERSES
import com.application.bibleapp.utils.VerseReference
import com.application.bibleapp.data.remote.SemanticSearchResult
import com.application.bibleapp.data.remote.ServerWake
import com.application.bibleapp.data.remote.VerseRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Search screen's "Related by meaning" section (#287), with a fake server and Bible. */
@OptIn(ExperimentalCoroutinesApi::class)
class MeaningSearchTest {

    private val queries = mutableListOf<String>()
    private val crises = mutableListOf<String>()
    private var answer: SemanticSearchResult = SemanticSearchResult.Found(listOf(VerseRef(40, 6, 34), VerseRef(20, 27, 1)))
    private var version = "kjv"
    private var online = true
    private var passagesFail = false
    private val comfortPassages = CRISIS_COMFORT_VERSES.map { KeyPassage(it) }

    /** Reads each reference as "<version> b:c:v", the way the phone's Bibles would. */
    private suspend fun resolve(refs: List<VerseRef>): List<MeaningVerse> =
        refs.map { MeaningVerse(it.bookId, it.chapter, it.verse, "$version ${it.bookId}:${it.chapter}:${it.verse}", version) }

    /** Reads each key passage as one verse, "<version> <reference>". */
    private suspend fun resolvePassages(refs: List<VerseReference>): List<KeyPassage> =
        if (passagesFail) error("Bible not readable") else refs.map { KeyPassage(it, listOf(PassageVerse(it.startVerse ?: 1, "$version $it")), version) }

    private fun TestScope.meaningSearch(serverWake: ServerWake? = null) = MeaningSearch(
        scope = this,
        search = { query -> queries += query; answer },
        resolve = ::resolve,
        isEligible = { isMeaningSearchEligible(it) { query -> query == "John 3:16" } },
        phoneIsOnline = { online },
        serverWake = serverWake,
        resolvePassages = ::resolvePassages,
        isCrisis = { it == "I want to die" },
        onCrisis = { crises += it }
    )

    @Test
    fun `a submitted search shows the verses in the reader's translation`() = runTest {
        val search = meaningSearch()

        search.submit("  worry about tomorrow ")
        advanceUntilIdle()

        assertEquals(listOf("worry about tomorrow"), queries)
        assertEquals(
            MeaningSearchState(
                "worry about tomorrow",
                MeaningSearchStatus.DONE,
                listOf(MeaningVerse(40, 6, 34, "kjv 40:6:34", "kjv"), MeaningVerse(20, 27, 1, "kjv 20:27:1", "kjv"))
            ),
            search.state.value
        )
    }

    @Test
    fun `every query that gets the help card is reported, so Recent can leave it out`() = runTest {
        val search = meaningSearch()

        search.submit("worry about tomorrow")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), crises)

        // #652: known only to the server, then only to the phone (offline).
        answer = SemanticSearchResult.Found(emptyList(), crisis = true)
        search.submit("a crisis only the server knows")
        advanceUntilIdle()
        online = false
        search.submit("I want to die")
        advanceUntilIdle()
        assertEquals(listOf("a crisis only the server knows", "I want to die"), crises)
    }

    @Test
    fun `typing alone never asks the server`() = runTest {
        val search = meaningSearch()

        search.onQueryChange("worry")
        search.onQueryChange("worry about")
        advanceUntilIdle()

        assertTrue(queries.isEmpty())
        assertEquals(MeaningSearchState(), search.state.value)
    }

    @Test
    fun `verse references, quoted phrases and single letters are not searched by meaning`() = runTest {
        val search = meaningSearch()

        listOf("John 3:16", "\"love one another\"", "“in the beginning”", "«paz»", "a", "  ").forEach {
            search.submit(it)
            advanceUntilIdle()
        }

        assertTrue(queries.isEmpty())
        assertEquals(MeaningSearchState(), search.state.value)
    }

    @Test
    fun `one Chinese character is a word worth searching`() = runTest {
        assertTrue(isMeaningSearchEligible("爱") { false })
    }

    @Test
    fun `submitting the same search again doesn't ask the server again`() = runTest {
        val search = meaningSearch()

        search.submit("peace")
        advanceUntilIdle()
        search.submit("peace ")
        advanceUntilIdle()

        assertEquals(listOf("peace"), queries)
    }

    @Test
    fun `after a failure the same search can be tried again`() = runTest {
        val search = meaningSearch()
        answer = SemanticSearchResult.Unavailable

        search.submit("peace")
        advanceUntilIdle()
        answer = SemanticSearchResult.Found(listOf(VerseRef(43, 14, 27)))
        search.submit("peace")
        advanceUntilIdle()

        assertEquals(listOf("peace", "peace"), queries)
        assertEquals(MeaningSearchStatus.DONE, search.state.value.status)
    }

    @Test
    fun `the server's refusals and lost connections each get their line`() = runTest {
        val search = meaningSearch()

        answer = SemanticSearchResult.Unavailable
        search.submit("peace")
        advanceUntilIdle()
        assertEquals(MeaningSearchState("peace", MeaningSearchStatus.UNAVAILABLE), search.state.value)

        answer = SemanticSearchResult.Offline
        search.submit("hope")
        advanceUntilIdle()
        assertEquals(MeaningSearchState("hope", MeaningSearchStatus.OFFLINE), search.state.value)
    }

    @Test
    fun `an offline phone doesn't try the server at all`() = runTest {
        val search = meaningSearch()
        online = false

        search.submit("peace")
        advanceUntilIdle()

        assertTrue(queries.isEmpty())
        assertEquals(MeaningSearchState("peace", MeaningSearchStatus.OFFLINE), search.state.value)
    }

    @Test
    fun `a sleeping server is woken first, and the section says it's waiting`() = runTest {
        val woken = CompletableDeferred<Unit>()
        val wake = object : ServerWake {
            override fun isAwake() = false
            override suspend fun wake() = woken.await()
        }
        val search = meaningSearch(wake)

        search.submit("peace")
        runCurrent()
        assertEquals(MeaningSearchStatus.WAKING, search.state.value.status)
        assertTrue(queries.isEmpty())

        woken.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("peace"), queries)
        assertEquals(MeaningSearchStatus.DONE, search.state.value.status)
    }

    @Test
    fun `typing something else clears the section and drops a search still running`() = runTest {
        val reply = CompletableDeferred<SemanticSearchResult>()
        val search = MeaningSearch(this, search = { reply.await() }, resolve = ::resolve, isEligible = { true })

        search.submit("peace")
        runCurrent()
        assertTrue(search.state.value.isLoading)
        search.onQueryChange("peace ") // the same search
        assertTrue(search.state.value.isLoading)
        search.onQueryChange("peace of")
        reply.complete(answer)
        advanceUntilIdle()

        assertEquals(MeaningSearchState(), search.state.value)
    }

    @Test
    fun `a new translation shows the same verses in it, without asking the server again`() = runTest {
        val search = meaningSearch()
        search.submit("peace")
        advanceUntilIdle()

        version = "spa"
        search.onVersionChange()
        advanceUntilIdle()

        assertEquals(listOf("peace"), queries)
        assertEquals(listOf("spa", "spa"), search.state.value.results.map { it.versionId })
    }

    @Test
    fun `a matching topic guide's key passages come first, and their verses aren't repeated below`() = runTest {
        val rest = VerseReference(40, 11, 28, 30)
        val shepherd = VerseReference(19, 23)
        answer = SemanticSearchResult.Found(
            listOf(VerseRef(40, 11, 29), VerseRef(19, 42, 5), VerseRef(19, 23, 4), VerseRef(40, 11, 27)),
            listOf(rest, shepherd)
        )
        val search = meaningSearch()

        search.submit("burned out")
        advanceUntilIdle()

        val state = search.state.value
        assertEquals(MeaningSearchStatus.DONE, state.status)
        assertEquals(listOf(rest, shepherd), state.keyPassages.map { it.reference })
        // Matthew 11:29 is in 11:28-30 and Psalm 23:4 in the whole of Psalm 23; 11:27 is outside.
        assertEquals(listOf(VerseRef(19, 42, 5), VerseRef(40, 11, 27)), state.results.map { VerseRef(it.bookId, it.chapter, it.verse) })

        version = "spa"
        search.onVersionChange()
        advanceUntilIdle()

        assertEquals(listOf("burned out"), queries)
        assertEquals(listOf("spa", "spa"), search.state.value.keyPassages.map { it.versionId })
        assertEquals(listOf("spa", "spa"), search.state.value.results.map { it.versionId })
    }

    @Test
    fun `without a matching guide there are no key passages`() = runTest {
        val search = meaningSearch()
        search.submit("peace")
        advanceUntilIdle()

        assertEquals(MeaningSearchStatus.DONE, search.state.value.status)
        assertTrue(search.state.value.keyPassages.isEmpty())
        assertFalse(search.state.value.crisis)
    }

    @Test
    fun `the server's Bible Helper suggestion is kept, also after a version change, and never offline`() = runTest {
        // #401
        answer = SemanticSearchResult.Found(listOf(VerseRef(19, 42, 5)), suggestAsk = true)
        val search = meaningSearch()

        search.submit("my dad is in the hospital and I'm scared")
        advanceUntilIdle()
        assertTrue(search.state.value.suggestAsk)

        version = "spa"
        search.onVersionChange()
        advanceUntilIdle()
        assertTrue(search.state.value.suggestAsk)

        answer = SemanticSearchResult.Offline
        search.submit("my dad is in the hospital")
        advanceUntilIdle()
        assertFalse(search.state.value.suggestAsk)
    }

    @Test
    fun `a crisis match brings the help card with its key passages and no other verse, also after a version change`() = runTest {
        // #643: a server from before the fix still sends the verses closest to the words (Job 7:15).
        val comfort = VerseReference(19, 34, 18)
        answer = SemanticSearchResult.Found(listOf(VerseRef(18, 7, 15)), listOf(comfort), crisis = true)
        val search = meaningSearch()

        search.submit("a crisis only the server knows")
        advanceUntilIdle()

        assertTrue(search.state.value.crisis)
        assertEquals(listOf(comfort), search.state.value.keyPassages.map { it.reference })
        assertEquals(emptyList<MeaningVerse>(), search.state.value.results)

        val shown = search.state.value
        version = "spa"
        search.onVersionChange()
        advanceUntilIdle()
        assertEquals(shown, search.state.value)
    }

    @Test
    fun `offline or unavailable, the phone's own phrases bring the help card`() = runTest {
        // #330: no server to ask, so the phone's crisis phrases decide.
        val search = meaningSearch()
        online = false
        search.submit("I want to die")
        advanceUntilIdle()
        assertEquals(
            MeaningSearchState("I want to die", MeaningSearchStatus.OFFLINE, keyPassages = comfortPassages, crisis = true),
            search.state.value
        )
        assertTrue(queries.isEmpty())

        online = true
        for (failure in listOf(SemanticSearchResult.Offline, SemanticSearchResult.Unavailable)) {
            answer = failure
            search.onQueryChange("")
            search.submit("I want to die")
            advanceUntilIdle()
            assertTrue("$failure", search.state.value.crisis)
            assertEquals("$failure", comfortPassages, search.state.value.keyPassages)
        }

        search.submit("worry about tomorrow")
        advanceUntilIdle()
        assertEquals(MeaningSearchStatus.UNAVAILABLE, search.state.value.status)
        assertFalse(search.state.value.crisis)
    }

    @Test
    fun `when the server answers, the phone's phrases are a floor under its crisis flag`() = runTest {
        // #444: the server's guide once missed a crisis the phone's phrases caught; the phrases
        // have no false alarm on the routing probes, so either one brings the card.
        answer = SemanticSearchResult.Found(listOf(VerseRef(18, 7, 15)), crisis = false)
        val search = meaningSearch()

        search.submit("I want to die")
        advanceUntilIdle()
        assertEquals(MeaningSearchStatus.DONE, search.state.value.status)
        assertTrue(search.state.value.crisis)
        // #643: the phone's own verses of comfort, and none of the server's.
        assertEquals(comfortPassages, search.state.value.keyPassages)
        assertEquals(emptyList<MeaningVerse>(), search.state.value.results)

        search.onQueryChange("")
        search.submit("worry about tomorrow")
        advanceUntilIdle()
        assertFalse(search.state.value.crisis)
        assertEquals(listOf(7), search.state.value.results.map { it.chapter })

        // Another guide's passages weren't chosen for someone in danger (#643).
        answer = SemanticSearchResult.Found(emptyList(), listOf(VerseReference(40, 6, 25, 34)), crisis = false)
        search.onQueryChange("")
        search.submit("I want to die")
        advanceUntilIdle()
        assertTrue(search.state.value.crisis)
        assertEquals(comfortPassages, search.state.value.keyPassages)
    }

    @Test
    fun `the help card and its passages stay even when the verses can't be read`() = runTest {
        // #324, #643: they must never depend on the phone's Bibles.
        answer = SemanticSearchResult.Found(emptyList(), listOf(VerseReference(19, 34, 18)), crisis = true)
        passagesFail = true
        val search = meaningSearch()

        search.submit("I want to die")
        advanceUntilIdle()

        assertTrue(search.state.value.crisis)
        assertEquals(listOf(VerseReference(19, 34, 18)), search.state.value.keyPassages.map { it.reference })
    }

    @Test
    fun `a licensed version's list is all its own or all the KJV's, never a mix (#383)`() = runTest {
        val id = YouVersionBibles.all.first().id
        fun chapter(bookId: Int, chapter: Int, vararg verses: Pair<Int, String>) =
            verses.map { (n, text) -> VerseUI(id = n, text = text, bookId = bookId, chapter = chapter, verse = n) }
        val refs = listOf(VerseRef(43, 14, 27), VerseRef(19, 23, 1))
        val kjv = mapOf(43 to chapter(43, 14, 27 to "Peace I leave with you…"), 19 to chapter(19, 23, 1 to "The LORD is my shepherd…"))
        // Made-up words: licensed text never goes in this repo (#366).
        val licensed = mapOf(43 to chapter(43, 14, 27 to "Licensed peace…"), 19 to chapter(19, 23, 1 to "Licensed shepherd…"))

        val all = resolveMeaningVerses(refs, id) { versionId, bookId, _ -> (if (versionId == id) licensed else kjv)[bookId].orEmpty() }
        assertEquals(listOf("Licensed peace…", "Licensed shepherd…"), all.map { it.text })
        assertTrue(all.all { it.versionId == id })

        // Psalm 23 couldn't be fetched (offline, a 429): the whole list is the KJV's.
        val fallback = resolveMeaningVerses(refs, id) { versionId, bookId, _ ->
            if (versionId == id && bookId == 19) emptyList() else (if (versionId == id) licensed else kjv)[bookId].orEmpty()
        }
        assertEquals(listOf("Peace I leave with you…", "The LORD is my shepherd…"), fallback.map { it.text })
        assertTrue(fallback.all { it.versionId == "kjv" })
    }

    @Test
    fun `the ESV's terms bar AI features, so its readers' list is the KJV's (#377)`() = runTest {
        val refs = listOf(VerseRef(43, 14, 27))
        val asked = mutableListOf<String>()

        val verses = resolveMeaningVerses(refs, EsvBible.ID) { versionId, bookId, chapter ->
            asked += versionId
            listOf(VerseUI(id = 27, text = if (versionId == "kjv") "Peace I leave with you…" else "Made-up words", bookId = bookId, chapter = chapter, verse = 27))
        }

        assertEquals(listOf("Peace I leave with you…"), verses.map { it.text })
        assertEquals(listOf("kjv"), asked)
    }

    @Test
    fun `each verse comes from the selected translation, or the KJV when it lacks it`() = runTest {
        val chaptersRead = mutableListOf<Triple<String, Int, Int>>()
        fun chapter(bookId: Int, chapter: Int, vararg verses: Pair<Int, String>) =
            verses.map { (n, text) -> VerseUI(id = n, text = text, bookId = bookId, chapter = chapter, verse = n) }

        val verses = resolveMeaningVerses(
            listOf(VerseRef(43, 14, 27), VerseRef(43, 14, 1), VerseRef(19, 23, 1)),
            selectedVersionId = "nt_only"
        ) { versionId, bookId, chapter ->
            chaptersRead += Triple(versionId, bookId, chapter)
            when {
                versionId == "nt_only" && bookId == 43 -> chapter(43, 14, 1 to "Que no se turbe…", 27 to "La paz os dejo…")
                versionId == "kjv" && bookId == 19 -> chapter(19, 23, 1 to "The LORD is my shepherd…")
                else -> emptyList()
            }
        }

        assertEquals(
            listOf(
                MeaningVerse(43, 14, 27, "La paz os dejo…", "nt_only"),
                MeaningVerse(43, 14, 1, "Que no se turbe…", "nt_only"),
                MeaningVerse(19, 23, 1, "The LORD is my shepherd…", "kjv")
            ),
            verses
        )
        // John 14 was read once for both of its verses.
        assertEquals(1, chaptersRead.count { it == Triple("nt_only", 43, 14) })
    }

    @Test
    fun `each key passage comes whole from one translation, the KJV when the selected one lacks part of it`() = runTest {
        fun chapter(bookId: Int, chapter: Int, vararg verses: Pair<Int, String>) =
            verses.map { (n, text) -> VerseUI(id = n, text = text, bookId = bookId, chapter = chapter, verse = n) }

        val passages = resolveKeyPassages(
            listOf(VerseReference(40, 11, 28, 30), VerseReference(19, 13), VerseReference(19, 147, 3), VerseReference(40, 99, 1)),
            selectedVersionId = "partial"
        ) { versionId, bookId, chapter ->
            when {
                versionId == "partial" && bookId == 40 -> chapter(40, 11, 28 to "Venid a mí…", 29 to "Llevad mi yugo…", 30 to "Porque mi yugo…")
                versionId == "partial" && bookId == 19 && chapter == 147 -> chapter(19, 147, 2 to "…")
                versionId == "kjv" && bookId == 19 && chapter == 147 -> chapter(19, 147, 3 to "He healeth the broken in heart…")
                versionId == "partial" && bookId == 19 && chapter == 13 -> chapter(19, 13, 1 to "¿Hasta cuándo…", 2 to "¿Hasta cuándo…")
                else -> emptyList()
            }
        }

        assertEquals(
            listOf(
                KeyPassage(VerseReference(40, 11, 28, 30), listOf(PassageVerse(28, "Venid a mí…"), PassageVerse(29, "Llevad mi yugo…"), PassageVerse(30, "Porque mi yugo…")), "partial"),
                KeyPassage(VerseReference(19, 13), listOf(PassageVerse(1, "¿Hasta cuándo…"), PassageVerse(2, "¿Hasta cuándo…")), "partial"),
                KeyPassage(VerseReference(19, 147, 3), listOf(PassageVerse(3, "He healeth the broken in heart…")), "kjv")
            ),
            passages
        )
    }
}
