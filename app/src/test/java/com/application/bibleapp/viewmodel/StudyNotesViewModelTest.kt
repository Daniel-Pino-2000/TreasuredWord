package com.application.bibleapp.viewmodel

import com.application.bibleapp.R
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.data.local.StudyNotesSource
import com.application.bibleapp.data.local.StudyNotesUnreadableException
import com.application.bibleapp.data.model.StudyArticle
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBookIntro
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.utils.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The study notes' download and pages (#487), offline, with made-up notes. */
@OptIn(ExperimentalCoroutinesApi::class)
class StudyNotesViewModelTest {

    private class FakeSource(var downloaded: Boolean = false) : StudyNotesSource {
        var failure: Exception? = null
        var unreadable = false
        val notes = listOf(
            StudyNote(1, 43, StudyRange(3, 1, 3, 21), "<p>A section</p>"),
            StudyNote(2, 43, StudyRange(3, 16, 3, 16), "<p>One verse</p>"),
            StudyNote(3, 43, StudyRange(3, 30, 3, 30), "<p>Later</p>")
        )
        val article = StudyArticle(9, StudyArticleKind.THEME, "A theme", 43, StudyRange(3, 16, 3, 18), "<p>Theme</p>")

        override fun isDownloaded() = downloaded
        override suspend fun download(onProgress: (Float) -> Unit) {
            failure?.let { throw it }
            onProgress(0.5f)
            downloaded = true
        }
        private fun check() { if (unreadable) throw StudyNotesUnreadableException(IOException("bad")) }
        override suspend fun notesTouching(bookId: Int, chapter: Int) = notes.also { check() }
        override suspend fun note(id: Long) = notes.find { it.id == id }.also { check() }
        override suspend fun article(id: Long) = article.takeIf { it.id == id }.also { check() }
        override suspend fun articlesTouching(bookId: Int, chapter: Int) = listOf(article).also { check() }
        override suspend fun articlesForBook(bookId: Int) = listOf(StudyArticleSummary(9, StudyArticleKind.THEME, "A theme", true))
        override suspend fun intro(bookId: Int) = StudyBookIntro(bookId, "<p>Summary</p>", "<p>Body</p>")
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `before the download, pages and the book hub offer it instead`() = runTest {
        val viewModel = StudyNotesViewModel(FakeSource())
        assertEquals(StudyDownloadState.NotDownloaded(), viewModel.download.value)
        assertEquals(StudyPageContent.NotDownloaded, viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        assertEquals(null, viewModel.bookStudy(43))
    }

    @Test
    fun `after the download, a passage shows its notes and articles`() = runTest {
        val viewModel = StudyNotesViewModel(FakeSource())
        viewModel.startDownload()
        assertEquals(StudyDownloadState.Ready, viewModel.download.value)

        val page = viewModel.content(StudyPage.Passage(43, 3, listOf(16))) as StudyPageContent.Passage
        assertEquals(listOf(1L, 2L), page.notes.notes.map { it.id })
        assertEquals(listOf(9L), page.articles.map { it.id })

        val outside = viewModel.content(StudyPage.Passage(43, 3, listOf(26))) as StudyPageContent.Passage
        assertTrue(outside.notes.notes.isEmpty())
        assertEquals(3L, outside.notes.nearest?.id)
    }

    @Test
    fun `links open notes and articles, and an unknown one says so`() = runTest {
        val viewModel = StudyNotesViewModel(FakeSource(downloaded = true))
        assertEquals(2L, (viewModel.content(StudyPage.Note(2)) as StudyPageContent.Note).note.id)
        assertEquals("A theme", (viewModel.content(StudyPage.Article(9)) as StudyPageContent.Article).article.title)
        assertEquals(StudyPageContent.Missing, viewModel.content(StudyPage.Note(404)))
        assertEquals("<p>Body</p>", (viewModel.content(StudyPage.Intro(43)) as StudyPageContent.Intro).intro.body)
    }

    @Test
    fun `offline, the download says so and can be tried again`() = runTest {
        val source = FakeSource().apply { failure = NoInternetException() }
        val viewModel = StudyNotesViewModel(source)
        viewModel.startDownload()
        val failed = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)

        source.failure = null
        viewModel.startDownload()
        assertEquals(StudyDownloadState.Ready, viewModel.download.value)
    }

    @Test
    fun `a failed download gets the generic message, never the exception's text`() = runTest {
        val viewModel = StudyNotesViewModel(FakeSource().apply { failure = IOException("Study notes download returned 404") })
        viewModel.startDownload()
        val failed = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_unknown, (failed.error as UiText.Res).id)
    }

    @Test
    fun `a damaged file is offered for download again`() = runTest {
        val source = FakeSource(downloaded = true).apply { unreadable = true }
        val viewModel = StudyNotesViewModel(source)
        assertEquals(StudyPageContent.NotDownloaded, viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        val state = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.study_notes_damaged, (state.error as UiText.Res).id)
    }

    @Test
    fun `the sheet opens for a selection and closes`() {
        val viewModel = StudyNotesViewModel(FakeSource())
        viewModel.open(StudyPage.Passage(43, 3, emptyList()))
        assertEquals(null, viewModel.sheet.value)
        viewModel.open(StudyPage.Passage(43, 3, listOf(16, 17)))
        assertEquals(StudyPage.Passage(43, 3, listOf(16, 17)), viewModel.sheet.value)
        viewModel.close()
        assertEquals(null, viewModel.sheet.value)
    }
}
