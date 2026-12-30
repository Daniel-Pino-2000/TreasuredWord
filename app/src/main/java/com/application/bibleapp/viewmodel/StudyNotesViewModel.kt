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
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyNoteMatching
import com.application.bibleapp.utils.RecentCache
import com.application.bibleapp.utils.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** One page of the study notes sheet (#487); links inside a page push another on top. */
sealed interface StudyPage {
    /** The selected [verses] of [bookId] [chapter], from the selection bar. */
    data class Passage(val bookId: Int, val chapter: Int, val verses: List<Int>) : StudyPage
    /** Tyndale's English notes on a passage whose notes in the app's language are Biblica's short ones (#637). */
    data class EnglishPassage(val bookId: Int, val chapter: Int, val verses: List<Int>) : StudyPage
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
    /** The notes come from [edition]; [articles] can add English ones it has no translation of. */
    data class Passage(
        val notes: PassageNotes,
        val articles: List<StudyArticle>,
        val edition: StudyEdition,
        /** Whose notes and articles these are; Biblica's notes are credited by [biblica] instead. */
        val credits: Set<StudyEdition> = setOf(edition)
    ) : StudyPageContent {
        /** The notes are Biblica's, where Aquifer has none on the chapter yet (#614). */
        val biblica: Boolean get() = (notes.notes.firstOrNull() ?: notes.nearest)?.let { StudyEdition.isBiblica(it.id) } == true
    }
    data class Note(val note: StudyNote, val edition: StudyEdition) : StudyPageContent
    data class Article(val article: StudyArticle, val edition: StudyEdition) : StudyPageContent
    data class Intro(val intro: StudyBookIntro, val edition: StudyEdition) : StudyPageContent
    /** A link to something the file doesn't hold. */
    data object Missing : StudyPageContent
    /**
     * What the page needs isn't on the phone (any more): the sheet offers [edition]'s download.
     * English when the app's language is downloaded but has nothing here (#613).
     */
    data class NotDownloaded(val edition: StudyEdition) : StudyPageContent
}

sealed interface StudyDownloadState {
    /** [error] says why the last try didn't work, or that the file was damaged and removed. */
    data class NotDownloaded(val error: UiText? = null) : StudyDownloadState
    data class Downloading(val progress: Float) : StudyDownloadState
    data object Ready : StudyDownloadState
}

/**
 * About this book's study hub: the introduction's summary, and the book's people and themes.
 * [credits] are the editions the articles come from: some may only exist in English (#613).
 */
data class BookStudy(
    val intro: StudyBookIntro?,
    val introEdition: StudyEdition,
    val articles: List<StudyArticleSummary>,
    val credits: Set<StudyEdition>
)

/**
 * The study notes (#487) in the app's language where there are some (#613), else Tyndale's in
 * English: the one-time downloads and what the study sheet and About this book read. What the
 * app's language doesn't have comes from the English notes, if they're on the phone too. Pages are loaded on request ([content]), so a sheet's back stack is just a list of
 * [StudyPage]s in the composable. The last few are held here too, so a page that comes back (a
 * tab, a step back) can draw its text at once: [loadedContent], [loadedChapter], [loadedIntro] (#602).
 */
class StudyNotesViewModel(
    private val openSource: (StudyEdition) -> StudyNotesSource,
    private val commentaries: CommentarySource,
    private val sourceChoice: StudySourceChoice
) : ViewModel() {

    private val sources = mutableMapOf<StudyEdition, StudyNotesSource>()
    private fun source(edition: StudyEdition) = sources.getOrPut(edition) { openSource(edition) }

    private val _edition = MutableStateFlow(StudyEdition.ENGLISH)
    /** The notes for the app's language, or English where it has none ([useEdition]). */
    val edition: StateFlow<StudyEdition> = _edition.asStateFlow()

    private val _downloads = MutableStateFlow(mapOf(StudyEdition.ENGLISH to stateOnPhone(StudyEdition.ENGLISH)))
    /** English, and any other edition the app's language has asked for. */
    val downloads: StateFlow<Map<StudyEdition, StudyDownloadState>> = _downloads.asStateFlow()

    private fun stateOnPhone(edition: StudyEdition): StudyDownloadState =
        if (source(edition).isDownloaded()) StudyDownloadState.Ready else StudyDownloadState.NotDownloaded()

    private fun downloadOf(edition: StudyEdition) = _downloads.value[edition] ?: StudyDownloadState.NotDownloaded()

    private fun setDownload(edition: StudyEdition, state: StudyDownloadState) {
        // Pages change with what's on the phone: English ones may now be in the app's language.
        if ((state == StudyDownloadState.Ready) != (downloadOf(edition) == StudyDownloadState.Ready)) pages.clear()
        _downloads.update { it + (edition to state) }
    }

    /** Follows the app's language, which can change while the app is open. */
    fun useEdition(edition: StudyEdition) {
        if (edition == _edition.value) return
        pages.clear()
        if (edition !in _downloads.value) _downloads.update { it + (edition to stateOnPhone(edition)) }
        _edition.value = edition
    }

    /** The editions on the phone that this app language reads, its own first. */
    private fun ready(): List<StudyEdition> =
        listOf(_edition.value, StudyEdition.ENGLISH).distinct().filter { downloadOf(it) == StudyDownloadState.Ready }

    /** What to download for something no edition on the phone has: the app language's notes, then the English. */
    private fun wanted(): StudyEdition =
        if (downloadOf(_edition.value) == StudyDownloadState.Ready) StudyEdition.ENGLISH else _edition.value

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

    /** The remembered choice, kept while the app is in a language that doesn't offer it (#615). */
    private var chosen: Commentary? = sourceChoice.load()

    private val _commentaries = MutableStateFlow(Commentary.forLocale(Locale.ENGLISH))
    /** The commentaries the app's language offers, in tab order ([useCommentaries]). */
    val offeredCommentaries: StateFlow<List<Commentary>> = _commentaries.asStateFlow()

    private val _commentary = MutableStateFlow(chosen?.takeIf { it in _commentaries.value })
    /**
     * Whose notes to show: a commentary, or null for the study notes. One remembered choice for the
     * study sheet's tabs (#503) and About this book's menu (#595).
     */
    val commentary: StateFlow<Commentary?> = _commentary.asStateFlow()

    /** As [useEdition], for the commentaries: Rieger's is only offered in German (#615). */
    fun useCommentaries(offered: List<Commentary>) {
        if (offered == _commentaries.value) return
        _commentaries.value = offered
        _commentary.value = chosen?.takeIf { it in offered }
    }

    fun selectCommentary(commentary: Commentary?) {
        // Already shown: a page coming to rest isn't a new choice, and must not replace the remembered one.
        if (commentary == _commentary.value) return
        chosen = commentary
        _commentary.value = commentary
        sourceChoice.save(commentary)
    }

    // What each page showed last, but never a failure: that's tried again.
    private val pages = RecentCache<StudyPage, StudyPageContent>(RECENT_PAGES)
    private val chapters = RecentCache<StudyPage.CommentaryChapter, CommentaryContent>(RECENT_PAGES)
    private val intros = RecentCache<Pair<Commentary, Int>, CommentaryIntro>(RECENT_PAGES)

    /** What [content] would return, if that's known without reading anything; else null. */
    fun loadedContent(page: StudyPage): StudyPageContent? =
        if (ready().isNotEmpty()) pages[page] else StudyPageContent.NotDownloaded(_edition.value)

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

    /** Starts [edition]'s download, unless it's running or done; it carries on if the sheet is closed. */
    fun startDownload(edition: StudyEdition) {
        if (downloadOf(edition) !is StudyDownloadState.NotDownloaded) return
        setDownload(edition, StudyDownloadState.Downloading(0f))
        viewModelScope.launch {
            val result = try {
                source(edition).download { progress -> setDownload(edition, StudyDownloadState.Downloading(progress)) }
                StudyDownloadState.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                StudyDownloadState.NotDownloaded(downloadErrorText(e))
            }
            setDownload(edition, result)
        }
    }

    suspend fun content(page: StudyPage): StudyPageContent {
        pages[page]?.let { return it }
        if (ready().isEmpty()) return StudyPageContent.NotDownloaded(_edition.value)
        val language = _edition.value
        val read = guarded { read(page) } ?: return content(page) // a damaged file, now gone
        // A download or a language change meanwhile has made this page out of date.
        if (read !is StudyPageContent.NotDownloaded && language == _edition.value) pages[page] = read
        return read
    }

    private suspend fun read(page: StudyPage): StudyPageContent = when (page) {
        is StudyPage.Passage -> passage(page)
        is StudyPage.EnglishPassage -> englishPassage(page)
        // A note's id says its edition, so it stays in the language it was opened from.
        is StudyPage.Note -> StudyEdition.ofNote(page.id)?.takeIf { it in ready() }
            ?.let { edition -> source(edition).note(page.id)?.let { StudyPageContent.Note(it, edition) } }
            ?: StudyPageContent.Missing
        is StudyPage.Article -> firstWith { article(page.id) }?.let { (edition, it) -> StudyPageContent.Article(it, edition) } ?: missing()
        is StudyPage.Intro -> firstWith { intro(page.bookId) }?.let { (edition, it) -> StudyPageContent.Intro(it, edition) } ?: missing()
        // Shown by the sheet's own commentary page, never from the study notes.
        is StudyPage.CommentaryChapter -> StudyPageContent.Missing
    }

    /** The first edition on the phone that has something on the chapter, so a chapter never mixes languages. */
    private suspend fun passage(page: StudyPage.Passage): StudyPageContent {
        val (edition, notes) = firstWith { StudyNoteMatching.oneSource(notesTouching(page.bookId, page.chapter)).ifEmpty { null } }
            ?: when (val missing = missing()) {
                is StudyPageContent.NotDownloaded -> return missing
                else -> _edition.value to emptyList<StudyNote>()
            }
        val articles = articles({ articlesTouching(page.bookId, page.chapter) }, StudyArticle::id)
            .map { (from, all) -> from to StudyNoteMatching.articlesOn(all, page.chapter, page.verses) }
            .filter { it.second.isNotEmpty() }
        val own = if (notes.any { StudyEdition.isBiblica(it.id) }) emptySet() else setOf(edition)
        return StudyPageContent.Passage(
            StudyNoteMatching.passage(notes, page.chapter, page.verses),
            articles.flatMap { it.second },
            edition,
            own + articles.map { it.first }
        )
    }

    /**
     * Only the English notes (#637), or their download. The people and themes stay on the page this
     * one opens from, where they're in the app's language if they can be.
     */
    private suspend fun englishPassage(page: StudyPage.EnglishPassage): StudyPageContent {
        val english = StudyEdition.ENGLISH
        if (downloadOf(english) != StudyDownloadState.Ready) return StudyPageContent.NotDownloaded(english)
        val notes = source(english).notesTouching(page.bookId, page.chapter)
        return StudyPageContent.Passage(StudyNoteMatching.passage(notes, page.chapter, page.verses), emptyList(), english)
    }

    /** Offers the edition that isn't on the phone yet, or says there's nothing when they all are. */
    private fun missing(): StudyPageContent = wanted().let {
        if (downloadOf(it) == StudyDownloadState.Ready) StudyPageContent.Missing else StudyPageContent.NotDownloaded(it)
    }

    private suspend fun <T : Any> firstWith(find: suspend StudyNotesSource.() -> T?): Pair<StudyEdition, T>? {
        for (edition in ready()) source(edition).find()?.let { return edition to it }
        return null
    }

    /** Every edition's articles, leaving out those already there in the app's language: one has the same id in all. */
    private suspend fun <T> articles(find: suspend StudyNotesSource.() -> List<T>, id: (T) -> Long): List<Pair<StudyEdition, List<T>>> {
        val seen = mutableSetOf<Long>()
        return ready().map { edition -> edition to source(edition).find().filter { seen.add(id(it)) } }
    }

    /** Null until some notes are downloaded. */
    suspend fun bookStudy(bookId: Int): BookStudy? {
        if (ready().isEmpty()) return null
        return guarded {
            val intro = firstWith { intro(bookId) }
            val articles = articles({ articlesForBook(bookId) }, StudyArticleSummary::id).filter { it.second.isNotEmpty() }
            BookStudy(
                intro?.second,
                intro?.first ?: _edition.value,
                articles.flatMap { it.second }.sortedByDescending { it.anchored }, // stable: each edition's own order otherwise
                articles.map { it.first }.toSet()
            )
        } ?: bookStudy(bookId)
    }

    /** [block]'s result, or null when it met a damaged file: that one is removed and offered again. */
    private suspend fun <T : Any> guarded(block: suspend () -> T): T? = try {
        block()
    } catch (e: StudyNotesUnreadableException) {
        val damaged = ready().filterNot { source(it).isDownloaded() }.ifEmpty { ready() }
        damaged.forEach { setDownload(it, StudyDownloadState.NotDownloaded(UiText.Res(R.string.study_notes_damaged))) }
        null
    }

    override fun onCleared() {
        sources.values.forEach { it.close() }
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
        return StudyNotesViewModel({ StudyNotesStore(context, it) }, CommentaryStore(context), StudySourceStore(context)) as T
    }
}
