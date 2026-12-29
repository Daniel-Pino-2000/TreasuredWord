package com.application.bibleapp.viewmodel

import com.application.bibleapp.R
import com.application.bibleapp.data.local.CommentarySource
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.data.local.StudyNotesSource
import com.application.bibleapp.data.local.StudyNotesUnreadableException
import com.application.bibleapp.data.local.StudySourceChoice
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.CommentarySection
import com.application.bibleapp.data.model.StudyArticle
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBookIntro
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.utils.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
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

    /** Made-up commentary chapters (#503): John 3 in Matthew Henry, nothing else. */
    private class FakeCommentaries : CommentarySource {
        var failure: Exception? = null
        val john3 = CommentaryChapter("Outline", listOf(CommentarySection(1, 21, "Nicodemus"), CommentarySection(22, null, "John")))
        override suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryChapter? {
            failure?.let { throw it }
            return john3.takeIf { commentary == Commentary.MATTHEW_HENRY && bookId == 43 && chapter == 3 }
        }
        override suspend fun bookIntroduction(commentary: Commentary, bookId: Int): String? {
            failure?.let { throw it }
            return "About John".takeIf { bookId == 43 }
        }
    }

    private class FakeChoice(var saved: Commentary? = null) : StudySourceChoice {
        override fun load() = saved
        override fun save(commentary: Commentary?) { saved = commentary }
    }

    private fun viewModelWith(
        source: StudyNotesSource,
        commentaries: CommentarySource = FakeCommentaries(),
        choice: StudySourceChoice = FakeChoice()
    ) = StudyNotesViewModel(source, commentaries, choice)

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `a commentary chapter loads without Tyndale's download, and says when it has none`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource()))
        val loaded = viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 43, 3) as CommentaryContent.Loaded
        assertEquals(2, loaded.chapter.sections.size)
        assertEquals(CommentaryContent.Missing, viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 22, 1))
    }

    @Test
    fun `offline before a commentary chapter is kept, it says so`() = runTest {
        val commentaries = FakeCommentaries().apply { failure = NoInternetException() }
        val viewModel = main.track(viewModelWith(FakeSource(), commentaries))
        val failed = viewModel.commentaryChapter(Commentary.JAMIESON_FAUSSET_BROWN, 43, 3) as CommentaryContent.Failed
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)
    }

    @Test
    fun `the open tab is kept between sheets`() {
        val viewModel = main.track(viewModelWith(FakeSource()))
        assertEquals(null, viewModel.commentary.value)
        viewModel.selectCommentary(Commentary.JAMIESON_FAUSSET_BROWN)
        viewModel.open(StudyPage.Passage(43, 3, listOf(16)))
        viewModel.close()
        assertEquals(Commentary.JAMIESON_FAUSSET_BROWN, viewModel.commentary.value)
    }

    @Test
    fun `the chosen source is remembered for the next start, and Tyndale's too`() {
        val choice = FakeChoice()
        main.track(viewModelWith(FakeSource(), choice = choice)).selectCommentary(Commentary.MATTHEW_HENRY)
        val restarted = main.track(viewModelWith(FakeSource(), choice = choice))
        assertEquals(Commentary.MATTHEW_HENRY, restarted.commentary.value)
        restarted.selectCommentary(null)
        assertEquals(null, main.track(viewModelWith(FakeSource(), choice = choice)).commentary.value)
    }

    @Test
    fun `a commentary's introduction loads without Tyndale's download, and says when it has none`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource()))
        assertEquals(CommentaryIntro.Loaded("About John"), viewModel.commentaryIntro(Commentary.MATTHEW_HENRY, 43))
        assertEquals(CommentaryIntro.Missing, viewModel.commentaryIntro(Commentary.MATTHEW_HENRY, 22))
    }

    @Test
    fun `offline before the introductions are kept, it says so, and Retry works`() = runTest {
        val commentaries = FakeCommentaries().apply { failure = NoInternetException() }
        val viewModel = main.track(viewModelWith(FakeSource(), commentaries))
        val failed = viewModel.commentaryIntro(Commentary.MATTHEW_HENRY, 43) as CommentaryIntro.Failed
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)
        commentaries.failure = null
        assertEquals(CommentaryIntro.Loaded("About John"), viewModel.commentaryIntro(Commentary.MATTHEW_HENRY, 43))
    }

    @Test
    fun `before the download, pages and the book hub offer it instead`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource()))
        assertEquals(StudyDownloadState.NotDownloaded(), viewModel.download.value)
        assertEquals(StudyPageContent.NotDownloaded, viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        assertEquals(null, viewModel.bookStudy(43))
    }

    @Test
    fun `after the download, a passage shows its notes and articles`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource()))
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
        val viewModel = main.track(viewModelWith(FakeSource(downloaded = true)))
        assertEquals(2L, (viewModel.content(StudyPage.Note(2)) as StudyPageContent.Note).note.id)
        assertEquals("A theme", (viewModel.content(StudyPage.Article(9)) as StudyPageContent.Article).article.title)
        assertEquals(StudyPageContent.Missing, viewModel.content(StudyPage.Note(404)))
        assertEquals("<p>Body</p>", (viewModel.content(StudyPage.Intro(43)) as StudyPageContent.Intro).intro.body)
    }

    @Test
    fun `offline, the download says so and can be tried again`() = runTest {
        val source = FakeSource().apply { failure = NoInternetException() }
        val viewModel = main.track(viewModelWith(source))
        viewModel.startDownload()
        val failed = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)

        source.failure = null
        viewModel.startDownload()
        assertEquals(StudyDownloadState.Ready, viewModel.download.value)
    }

    @Test
    fun `a failed download gets the generic message, never the exception's text`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource().apply { failure = IOException("Study notes download returned 404") }))
        viewModel.startDownload()
        val failed = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_unknown, (failed.error as UiText.Res).id)
    }

    @Test
    fun `a damaged file is offered for download again`() = runTest {
        val source = FakeSource(downloaded = true).apply { unreadable = true }
        val viewModel = main.track(viewModelWith(source))
        assertEquals(StudyPageContent.NotDownloaded, viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        val state = viewModel.download.value as StudyDownloadState.NotDownloaded
        assertEquals(R.string.study_notes_damaged, (state.error as UiText.Res).id)
    }

    @Test
    fun `the sheet opens for a selection and closes`() {
        val viewModel = main.track(viewModelWith(FakeSource()))
        viewModel.open(StudyPage.Passage(43, 3, emptyList()))
        assertEquals(null, viewModel.sheet.value)
        viewModel.open(StudyPage.Passage(43, 3, listOf(16, 17)))
        assertEquals(StudyPage.Passage(43, 3, listOf(16, 17)), viewModel.sheet.value)
        viewModel.close()
        assertEquals(null, viewModel.sheet.value)
    }

    @Test
    fun `a page that was loaded is there at once when it comes back`() = runTest {
        val commentaries = FakeCommentaries()
        val viewModel = main.track(viewModelWith(FakeSource(downloaded = true), commentaries))
        val passage = StudyPage.Passage(43, 3, listOf(16))
        assertEquals(null, viewModel.loadedContent(passage))
        assertEquals(null, viewModel.loadedChapter(Commentary.MATTHEW_HENRY, 43, 3))
        assertEquals(null, viewModel.loadedIntro(Commentary.MATTHEW_HENRY, 43))

        val content = viewModel.content(passage)
        val chapter = viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 43, 3)
        val intro = viewModel.commentaryIntro(Commentary.MATTHEW_HENRY, 43)
        // Nothing is read again, so a lost connection doesn't matter either.
        commentaries.failure = NoInternetException()
        assertEquals(content, viewModel.loadedContent(passage))
        assertEquals(chapter, viewModel.loadedChapter(Commentary.MATTHEW_HENRY, 43, 3))
        assertEquals(chapter, viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 43, 3))
        assertEquals(intro, viewModel.loadedIntro(Commentary.MATTHEW_HENRY, 43))
        // Another commentary, chapter or selection is its own page.
        assertEquals(null, viewModel.loadedChapter(Commentary.JAMIESON_FAUSSET_BROWN, 43, 3))
        assertEquals(null, viewModel.loadedContent(StudyPage.Passage(43, 3, listOf(17))))
    }

    @Test
    fun `a failed chapter isn't kept, so it's tried again`() = runTest {
        val commentaries = FakeCommentaries().apply { failure = NoInternetException() }
        val viewModel = main.track(viewModelWith(FakeSource(), commentaries))
        viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 43, 3)
        assertEquals(null, viewModel.loadedChapter(Commentary.MATTHEW_HENRY, 43, 3))
        commentaries.failure = null
        assertTrue(viewModel.commentaryChapter(Commentary.MATTHEW_HENRY, 43, 3) is CommentaryContent.Loaded)
    }

    @Test
    fun `before the download, a page is known to need it`() {
        val viewModel = main.track(viewModelWith(FakeSource()))
        assertEquals(StudyPageContent.NotDownloaded, viewModel.loadedContent(StudyPage.Passage(43, 3, listOf(16))))
    }
}
