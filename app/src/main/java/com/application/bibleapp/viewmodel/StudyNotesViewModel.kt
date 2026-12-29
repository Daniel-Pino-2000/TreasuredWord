package com.application.bibleapp.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.application.bibleapp.R
import com.application.bibleapp.data.local.CommentarySource
import com.application.bibleapp.data.local.CommentaryStore
import com.application.bibleapp.data.local.StudyNotesSource
import com.application.bibleapp.data.local.StudyNotesStore
import com.application.bibleapp.data.local.StudyNotesUnreadableException
import com.application.bibleapp.data.local.StudySourceChoice
import com.application.bibleapp.data.local.StudySourceStore
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.PassageNotes
import com.application.bibleapp.data.model.StudyArticle
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBookIntro
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyNoteMatching
import com.application.bibleapp.utils.RecentCache
import com.application.bibleapp.utils.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One page of the study notes sheet (#487); links inside a page push another on top. */
sealed interface StudyPage {
    /** The selected [verses] of [bookId] [chapter], from the selection bar. */
    data class Passage(val bookId: Int, val chapter: Int, val verses: List<Int>) : StudyPage
    data class Note(val id: Long) : StudyPage
    data class Article(val id: Long) : StudyPage
    /** A book's full introduction ("Read more" in About this book, or a link in a note). */
    data class Intro(val bookId: Int) : StudyPage
    /** All of a commentary's notes on [chapter] ("Read the whole chapter's notes", #503). */
    data class CommentaryChapter(val commentary: Commentary, val bookId: Int, val chapter: Int) : StudyPage
}

/** A commentary's chapter for the study sheet (#503). */
sealed interface CommentaryContent {
    data object Loading : CommentaryContent
    data class Loaded(val chapter: CommentaryChapter) : CommentaryContent
    /** The commentary has nothing on this chapter. */
    data object Missing : CommentaryContent
    /** It couldn't be fetched: [error] says why (offline, a timeout), with Retry. */
    data class Failed(val error: UiText) : CommentaryContent
}

/** A commentary's introduction to a book, for About this book (#595). */
sealed interface CommentaryIntro {
    data object Loading : CommentaryIntro
    /** Plain text, a paragraph per line. */
    data class Loaded(val text: String) : CommentaryIntro
    /** The commentary doesn't introduce this book. */
    data object Missing : CommentaryIntro
    /** As [CommentaryContent.Failed]. */
    data class Failed(val error: UiText) : CommentaryIntro
}

sealed interface StudyPageContent {
    data object Loading : StudyPageContent
    data class Passage(val notes: PassageNotes, val articles: List<StudyArticle>) : StudyPageContent
    data class Note(val note: StudyNote) : StudyPageContent
    data class Article(val article: StudyArticle) : StudyPageContent
    data class Intro(val intro: StudyBookIntro) : StudyPageContent
    /** A link to something the file doesn't hold. */
    data object Missing : StudyPageContent
    /** The notes aren't on the phone (any more): the sheet offers the download. */
    data object NotDownloaded : StudyPageContent
}

sealed interface StudyDownloadState {
    /** [error] says why the last try didn't work, or that the file was damaged and removed. */
    data class NotDownloaded(val error: UiText? = null) : StudyDownloadState
    data class Downloading(val progress: Float) : StudyDownloadState
    data object Ready : StudyDownloadState
}

/** About this book's study hub: the introduction's summary, and the book's people and themes. */
data class BookStudy(val intro: StudyBookIntro?, val articles: List<StudyArticleSummary>)

/**
 * The Tyndale study notes (#487): the one-time download and what the study sheet and About this
 * book read. Pages are loaded on request ([content]), so a sheet's back stack is just a list of
 * [StudyPage]s in the composable. The last few are held here too, so a page that comes back (a
 * tab, a step back) can draw its text at once: [loadedContent], [loadedChapter], [loadedIntro] (#602).
 */
class StudyNotesViewModel(
    private val source: StudyNotesSource,
    private val commentaries: CommentarySource,
    private val sourceChoice: StudySourceChoice
) : ViewModel() {

    private val _download = MutableStateFlow<StudyDownloadState>(
        if (source.isDownloaded()) StudyDownloadState.Ready else StudyDownloadState.NotDownloaded()
    )
    val download: StateFlow<StudyDownloadState> = _download.asStateFlow()

    private val _sheet = MutableStateFlow<StudyPage.Passage?>(null)
    /** The selection's study sheet, or null while it's closed. */
    val sheet: StateFlow<StudyPage.Passage?> = _sheet.asStateFlow()

    fun open(passage: StudyPage.Passage) {
        if (passage.verses.isEmpty()) return
        _sheet.value = passage
    }

    fun close() {
        _sheet.value = null
    }

    private val _commentary = MutableStateFlow(sourceChoice.load())
    /**
     * Whose notes to show: a commentary, or null for Tyndale's. One remembered choice for the
     * study sheet's tabs (#503) and About this book's menu (#595).
     */
    val commentary: StateFlow<Commentary?> = _commentary.asStateFlow()

    fun selectCommentary(commentary: Commentary?) {
        _commentary.value = commentary
        sourceChoice.save(commentary)
    }

    // What each page showed last, but never a failure: that's tried again.
    private val pages = RecentCache<StudyPage, StudyPageContent>(RECENT_PAGES)
    private val chapters = RecentCache<StudyPage.CommentaryChapter, CommentaryContent>(RECENT_PAGES)
    private val intros = RecentCache<Pair<Commentary, Int>, CommentaryIntro>(RECENT_PAGES)

    /** What [content] would return, if that's known without reading anything; else null. */
    fun loadedContent(page: StudyPage): StudyPageContent? =
        if (_download.value == StudyDownloadState.Ready) pages[page] else StudyPageContent.NotDownloaded

    /** As [loadedContent], for [commentaryChapter]. */
    fun loadedChapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryContent? =
        chapters[StudyPage.CommentaryChapter(commentary, bookId, chapter)]

    /** As [loadedContent], for [commentaryIntro]. */
    fun loadedIntro(commentary: Commentary, bookId: Int): CommentaryIntro? = intros[commentary to bookId]

    /** [commentary]'s introduction to [bookId]: from the phone, or fetched once (#595). */
    suspend fun commentaryIntro(commentary: Commentary, bookId: Int): CommentaryIntro = try {
        loadedIntro(commentary, bookId)
            ?: (commentaries.bookIntroduction(commentary, bookId)?.let { CommentaryIntro.Loaded(it) } ?: CommentaryIntro.Missing)
                .also { intros[commentary to bookId] = it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        CommentaryIntro.Failed(downloadErrorText(e))
    }

    /** [chapter] of [bookId] in [commentary]: from the phone, or fetched once (#503). */
    suspend fun commentaryChapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryContent = try {
        loadedChapter(commentary, bookId, chapter)
            ?: (commentaries.chapter(commentary, bookId, chapter)?.let { CommentaryContent.Loaded(it) } ?: CommentaryContent.Missing)
                .also { chapters[StudyPage.CommentaryChapter(commentary, bookId, chapter)] = it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        CommentaryContent.Failed(downloadErrorText(e))
    }

    /** Starts the download, unless it's running or done; it carries on if the sheet is closed. */
    fun startDownload() {
        if (_download.value !is StudyDownloadState.NotDownloaded) return
        _download.value = StudyDownloadState.Downloading(0f)
        viewModelScope.launch {
            _download.value = try {
                source.download { progress -> _download.value = StudyDownloadState.Downloading(progress) }
                StudyDownloadState.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                StudyDownloadState.NotDownloaded(downloadErrorText(e))
            }
        }
    }

    suspend fun content(page: StudyPage): StudyPageContent = guarded(StudyPageContent.NotDownloaded) {
        pages[page] ?: read(page).also { pages[page] = it }
    }

    private suspend fun read(page: StudyPage): StudyPageContent {
        return when (page) {
            is StudyPage.Passage -> {
                val notes = source.notesTouching(page.bookId, page.chapter)
                val articles = source.articlesTouching(page.bookId, page.chapter)
                StudyPageContent.Passage(
                    StudyNoteMatching.passage(notes, page.chapter, page.verses),
                    StudyNoteMatching.articlesOn(articles, page.chapter, page.verses)
                )
            }
            is StudyPage.Note -> source.note(page.id)?.let { StudyPageContent.Note(it) } ?: StudyPageContent.Missing
            is StudyPage.Article -> source.article(page.id)?.let { StudyPageContent.Article(it) } ?: StudyPageContent.Missing
            is StudyPage.Intro -> source.intro(page.bookId)?.let { StudyPageContent.Intro(it) } ?: StudyPageContent.Missing
            // Shown by the sheet's own commentary page, never from Tyndale's file.
            is StudyPage.CommentaryChapter -> StudyPageContent.Missing
        }
    }

    /** Null until the notes are downloaded. */
    suspend fun bookStudy(bookId: Int): BookStudy? = guarded(null) {
        BookStudy(source.intro(bookId), source.articlesForBook(bookId))
    }

    /** Runs [block] once the notes are on the phone; a damaged file is removed and offered again. */
    private suspend fun <T> guarded(notDownloaded: T, block: suspend () -> T): T {
        if (_download.value != StudyDownloadState.Ready) return notDownloaded
        return try {
            block()
        } catch (e: StudyNotesUnreadableException) {
            _download.value = StudyDownloadState.NotDownloaded(UiText.Res(R.string.study_notes_damaged))
            notDownloaded
        }
    }

    override fun onCleared() {
        source.close()
    }

    private companion object {
        /** Enough for every tab of a selection and a few links deep; a page is up to ~100 KB of text. */
        const val RECENT_PAGES = 12
    }
}

class StudyNotesViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(StudyNotesViewModel::class.java)) { "Unknown ViewModel class" }
        @Suppress("UNCHECKED_CAST")
        return StudyNotesViewModel(StudyNotesStore(context), CommentaryStore(context), StudySourceStore(context)) as T
    }
}
