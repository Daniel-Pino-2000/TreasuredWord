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
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.utils.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale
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
    ) = StudyNotesViewModel({ source }, commentaries, choice)

    /** The app in Spanish (#613), with its own notes and Tyndale's. */
    private fun spanishViewModel(spanish: StudyNotesSource, english: StudyNotesSource) = StudyNotesViewModel(
        { if (it == StudyEdition.SPANISH) spanish else english }, FakeCommentaries(), FakeChoice()
    ).also { it.useEdition(StudyEdition.SPANISH) }

    /** Made-up Spanish notes: on John 3 only, and no translation of the English theme. */
    private class SpanishSource(downloaded: Boolean = false, private val english: FakeSource = FakeSource(downloaded)) :
        StudyNotesSource by english {
        var failure: Exception? by english::failure
        val own = StudyNote(StudyEdition.SPANISH.noteIdBase + 1, 43, StudyRange(3, 16, 3, 16), "<p>Un versículo</p>")
        val profile = StudyArticle(5, StudyArticleKind.PROFILE, "Nicodemo", 43, StudyRange(3, 1, 3, 21), "<p>Perfil</p>")
        /** Biblica's (#614), on a passage that runs into John 3, which has its own. */
        val biblica = StudyNote(StudyEdition.SPANISH.biblicaIdBase + 1, 43, StudyRange(3, 1, 4, 54), "<p>Un pasaje</p>")
        override suspend fun notesTouching(bookId: Int, chapter: Int) = when {
            bookId == 43 && chapter == 3 -> listOf(own, biblica)
            bookId == 43 && chapter == 4 -> listOf(biblica)
            else -> emptyList()
        }
        override suspend fun note(id: Long) = listOf(own, biblica).find { it.id == id }
        override suspend fun article(id: Long) = profile.takeIf { it.id == id }
        override suspend fun articlesTouching(bookId: Int, chapter: Int) = listOf(profile).filter { bookId == 43 }
        override suspend fun articlesForBook(bookId: Int) = listOf(StudyArticleSummary(5, StudyArticleKind.PROFILE, "Nicodemo", false))
        override suspend fun intro(bookId: Int) = StudyBookIntro(bookId, "<p>Resumen</p>", "<p>Texto</p>")
    }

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
        assertEquals(StudyDownloadState.NotDownloaded(), viewModel.downloads.value[StudyEdition.ENGLISH])
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        assertEquals(null, viewModel.bookStudy(43))
    }

    @Test
    fun `after the download, a passage shows its notes and articles`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource()))
        viewModel.startDownload(StudyEdition.ENGLISH)
        assertEquals(StudyDownloadState.Ready, viewModel.downloads.value[StudyEdition.ENGLISH])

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
        viewModel.startDownload(StudyEdition.ENGLISH)
        val failed = viewModel.downloads.value[StudyEdition.ENGLISH] as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)

        source.failure = null
        viewModel.startDownload(StudyEdition.ENGLISH)
        assertEquals(StudyDownloadState.Ready, viewModel.downloads.value[StudyEdition.ENGLISH])
    }

    @Test
    fun `a failed download gets the generic message, never the exception's text`() = runTest {
        val viewModel = main.track(viewModelWith(FakeSource().apply { failure = IOException("Study notes download returned 404") }))
        viewModel.startDownload(StudyEdition.ENGLISH)
        val failed = viewModel.downloads.value[StudyEdition.ENGLISH] as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_unknown, (failed.error as UiText.Res).id)
    }

    @Test
    fun `a damaged file is offered for download again`() = runTest {
        val source = FakeSource(downloaded = true).apply { unreadable = true }
        val viewModel = main.track(viewModelWith(source))
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(StudyPage.Passage(43, 3, listOf(16))))
        val state = viewModel.downloads.value[StudyEdition.ENGLISH] as StudyDownloadState.NotDownloaded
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
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.loadedContent(StudyPage.Passage(43, 3, listOf(16))))
    }

    private val john316 = StudyPage.Passage(43, 3, listOf(16))
    private val isaiah1 = StudyPage.Passage(23, 1, listOf(1))

    @Test
    fun `in Spanish with nothing downloaded, the Spanish notes are offered`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(), FakeSource()))
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.SPANISH), viewModel.content(john316))
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.SPANISH), viewModel.loadedContent(john316))
        assertEquals(null, viewModel.bookStudy(43))
    }

    @Test
    fun `English notes already on the phone show until the Spanish ones are downloaded`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(), FakeSource(downloaded = true)))
        assertEquals(StudyEdition.ENGLISH, (viewModel.content(john316) as StudyPageContent.Passage).edition)

        viewModel.startDownload(StudyEdition.SPANISH)
        // The English page isn't kept.
        assertEquals(null, viewModel.loadedContent(john316))
        val page = viewModel.content(john316) as StudyPageContent.Passage
        assertEquals(StudyEdition.SPANISH, page.edition)
        assertEquals(listOf("<p>Un versículo</p>"), page.notes.notes.map { it.body })
    }

    @Test
    fun `a chapter with no Spanish notes shows the English ones, or offers them`() = runTest {
        val english = FakeSource()
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), english))
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(isaiah1))
        // The Spanish chapters don't need it.
        assertEquals(StudyEdition.SPANISH, (viewModel.content(john316) as StudyPageContent.Passage).edition)

        viewModel.startDownload(StudyEdition.ENGLISH)
        assertEquals(StudyEdition.ENGLISH, (viewModel.content(isaiah1) as StudyPageContent.Passage).edition)
    }

    @Test
    fun `Biblica's notes show, and are credited, only where the Spanish ones have none`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), FakeSource()))
        val john3 = viewModel.content(john316) as StudyPageContent.Passage
        assertEquals(listOf("<p>Un versículo</p>"), john3.notes.notes.map { it.body })
        assertFalse(john3.biblica)

        val john4 = viewModel.content(StudyPage.Passage(43, 4, listOf(10))) as StudyPageContent.Passage
        assertEquals(listOf("<p>Un pasaje</p>"), john4.notes.notes.map { it.body })
        assertTrue(john4.biblica)
        assertEquals(StudyEdition.SPANISH, john4.edition) // in the app's language, so no line about English
        assertTrue(john4.credits.isEmpty())

        val note = viewModel.content(StudyPage.Note(StudyEdition.SPANISH.biblicaIdBase + 1)) as StudyPageContent.Note
        assertEquals(StudyEdition.SPANISH, note.edition)
    }

    @Test
    fun `where the notes are Biblica's, Tyndale's open in English, or their download`() = runTest {
        val english = FakeSource()
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), english))
        val john4 = StudyPage.Passage(43, 4, listOf(10))
        val inEnglish = StudyPage.EnglishPassage(43, 3, listOf(16))
        assertTrue((viewModel.content(john4) as StudyPageContent.Passage).biblica)
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(inEnglish))

        // Offline, it says so and is still offered.
        english.failure = NoInternetException()
        viewModel.startDownload(StudyEdition.ENGLISH)
        val failed = viewModel.downloads.value[StudyEdition.ENGLISH] as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(inEnglish))

        english.failure = null
        viewModel.startDownload(StudyEdition.ENGLISH)
        // English even where the app's language has notes of its own, and only Tyndale's.
        val page = viewModel.content(inEnglish) as StudyPageContent.Passage
        assertEquals(listOf(1L, 2L), page.notes.notes.map { it.id })
        assertEquals(StudyEdition.ENGLISH, page.edition)
        assertEquals(setOf(StudyEdition.ENGLISH), page.credits)
        assertFalse(page.biblica)
        // Biblica's still come first on the selection itself.
        assertTrue((viewModel.content(john4) as StudyPageContent.Passage).biblica)
    }

    @Test
    fun `an article with no translation opens in English, and both sources are credited`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), FakeSource(downloaded = true)))
        val both = setOf(StudyEdition.SPANISH, StudyEdition.ENGLISH)
        val page = viewModel.content(john316) as StudyPageContent.Passage
        assertEquals(listOf(5L, 9L), page.articles.map { it.id })
        assertEquals(both, page.credits)
        assertEquals(StudyEdition.ENGLISH, (viewModel.content(StudyPage.Article(9)) as StudyPageContent.Article).edition)
        assertEquals(StudyEdition.SPANISH, (viewModel.content(StudyPage.Article(5)) as StudyPageContent.Article).edition)

        val hub = viewModel.bookStudy(43)!!
        assertEquals("<p>Resumen</p>", hub.intro?.summary)
        assertEquals(StudyEdition.SPANISH, hub.introEdition)
        assertEquals(both, hub.credits)
        // Set in the book itself first.
        assertEquals(listOf(9L, 5L), hub.articles.map { it.id })
    }

    @Test
    fun `an untranslated article offers the English notes when they aren't on the phone`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), FakeSource()))
        assertEquals(StudyPageContent.NotDownloaded(StudyEdition.ENGLISH), viewModel.content(StudyPage.Article(9)))
    }

    @Test
    fun `a note's link stays in its own language`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), FakeSource(downloaded = true)))
        val spanish = StudyEdition.SPANISH.noteIdBase + 1
        assertEquals(StudyEdition.SPANISH, (viewModel.content(StudyPage.Note(spanish)) as StudyPageContent.Note).edition)
        assertEquals(StudyEdition.ENGLISH, (viewModel.content(StudyPage.Note(2)) as StudyPageContent.Note).edition)
    }

    @Test
    fun `offline, the Spanish download says so and the English notes stay`() = runTest {
        val spanish = SpanishSource().apply { failure = NoInternetException() }
        val viewModel = main.track(spanishViewModel(spanish, FakeSource(downloaded = true)))
        viewModel.startDownload(StudyEdition.SPANISH)
        val failed = viewModel.downloads.value[StudyEdition.SPANISH] as StudyDownloadState.NotDownloaded
        assertEquals(R.string.download_error_offline, (failed.error as UiText.Res).id)
        assertEquals(StudyDownloadState.Ready, viewModel.downloads.value[StudyEdition.ENGLISH])
        assertTrue(viewModel.content(john316) is StudyPageContent.Passage)
    }

    @Test
    fun `changing the app's language changes the notes`() = runTest {
        val viewModel = main.track(spanishViewModel(SpanishSource(downloaded = true), FakeSource(downloaded = true)))
        viewModel.content(john316)
        viewModel.useEdition(StudyEdition.ENGLISH)
        assertEquals(null, viewModel.loadedContent(john316))
        val page = viewModel.content(john316) as StudyPageContent.Passage
        assertEquals(StudyEdition.ENGLISH, page.edition)
        assertEquals(setOf(StudyEdition.ENGLISH), page.credits)
    }

    @Test
    fun `Rieger, chosen in German, is put aside in another language and comes back`() = runTest {
        val choice = FakeChoice()
        val viewModel = main.track(viewModelWith(FakeSource(), choice = choice))
        viewModel.useCommentaries(Commentary.forLocale(Locale.GERMAN))
        viewModel.selectCommentary(Commentary.RIEGER)

        viewModel.useCommentaries(Commentary.forLocale(Locale.ENGLISH))
        assertEquals(null, viewModel.commentary.value)
        assertFalse(Commentary.RIEGER in viewModel.offeredCommentaries.value)
        // The sheet's first tab coming to rest isn't a choice.
        viewModel.selectCommentary(null)
        assertEquals(Commentary.RIEGER, choice.saved)

        viewModel.useCommentaries(Commentary.forLocale(Locale.GERMAN))
        assertEquals(Commentary.RIEGER, viewModel.commentary.value)
    }
}
