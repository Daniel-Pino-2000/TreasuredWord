package com.application.bibleapp.viewmodel

import com.application.bibleapp.BuildConfig
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.NetBible
import com.application.bibleapp.data.repository.ChapterProblem
import com.application.bibleapp.data.remote.YouVersionBusyException
import com.application.bibleapp.data.remote.YouVersionNotLicensedException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.application.bibleapp.data.model.BUNDLED_TRANSLATION
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.ChapterGap
import com.application.bibleapp.data.model.ChapterGaps
import com.application.bibleapp.data.model.ChapterStructure
import com.application.bibleapp.data.model.DEFAULT_VERSION
import com.application.bibleapp.data.model.AiVersePassage
import com.application.bibleapp.data.model.AiQuestionPassage
import com.application.bibleapp.data.model.buildAiQuestionPassage
import com.application.bibleapp.data.model.loadAiVersePassage
import com.application.bibleapp.data.model.DailyVerseRef
import com.application.bibleapp.data.model.DailyVerseUI
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.Footnote
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.MAX_MEMORY_PASSAGE_VERSES
import com.application.bibleapp.data.model.MemorySelection
import com.application.bibleapp.data.model.DailyMemoryPick
import com.application.bibleapp.data.model.isDue
import com.application.bibleapp.data.model.TodaysMemoryVerse
import com.application.bibleapp.data.model.todaysMemoryVerse
import com.application.bibleapp.data.model.dailyFeedOrder
import com.application.bibleapp.data.model.MemoryPassage
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.data.model.practiceDayKey
import com.application.bibleapp.data.model.PracticeOutcome
import com.application.bibleapp.data.model.applyPracticeResult
import com.application.bibleapp.data.model.withProgress
import com.application.bibleapp.data.model.memorySelectionOf
import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.RecentPlace
import com.application.bibleapp.data.model.SelectedBibleVersion
import com.application.bibleapp.data.model.TranslationLicense
import com.application.bibleapp.data.model.VerseOfTheDay
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.chapterCount
import com.application.bibleapp.components.nextStop
import com.application.bibleapp.components.previousStop
import com.application.bibleapp.data.model.resolveDailyVerseUI
import com.application.bibleapp.data.remote.LanguageGroup
import com.application.bibleapp.data.remote.SearchReportResult
import com.application.bibleapp.data.remote.SemanticSearchApi
import com.application.bibleapp.data.remote.ServerWake
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.data.remote.groupVersionsByLanguage
import com.application.bibleapp.data.remote.withBundledTranslation
import com.application.bibleapp.data.repository.AuthRepository
import com.application.bibleapp.data.repository.BibleRepository
import com.application.bibleapp.data.repository.ChapterLoad
import com.application.bibleapp.data.repository.NotificationTime
import com.application.bibleapp.data.repository.ReadingPosition
import com.application.bibleapp.data.repository.ReadingProgressRepository
import com.application.bibleapp.data.repository.dailyVerseDateKey
import com.application.bibleapp.ui.theme.ThemeMode
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.widget.WidgetColors
import com.application.bibleapp.ui.theme.ReadingSettings
import com.application.bibleapp.ui.theme.VerseTextScale
import com.application.bibleapp.utils.buildVerseShareText
import com.application.bibleapp.utils.formatFullVerseRefs
import com.application.bibleapp.verseimage.DailyWallpaperSettings
import com.application.bibleapp.verseimage.VerseImageContent
import com.application.bibleapp.verseimage.VerseImageLine
import com.application.bibleapp.verseimage.ImageStyleSetting
import com.application.bibleapp.verseimage.VerseImageOptions
import com.application.bibleapp.verseimage.verseOfTheDayImageOptions
import com.application.bibleapp.verseimage.withStyle
import com.application.bibleapp.verseimage.VerseImageRequest
import com.application.bibleapp.worker.SyncEvents
import com.application.bibleapp.worker.serverPositionWins
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.application.bibleapp.R
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.utils.CrisisPhrases
import com.application.bibleapp.utils.VerseReference
import com.application.bibleapp.utils.isUnsupportedReference
import com.application.bibleapp.utils.parseVerseReference
import com.application.bibleapp.utils.withoutQuotes
import com.application.bibleapp.data.local.NoContentException
import com.application.bibleapp.data.local.NoInternetException

/**
 * State for the open note editor sheet — either a new note being composed from the current
 * verse selection ([existingNote] null) or an existing one opened via its inline glyph
 * (see BibleText's note-glyph tap handling). [verses] is a working copy the sheet can remove
 * chips from before saving; the contract requires at least one verse (see api_contract.md
 * decision 17), enforced by [BibleViewModel.removeVerseFromNoteEditor] refusing to drop the last one.
 */
data class NoteEditorState(
    val existingNote: Note?,
    val verses: List<VerseLocationDto>,
    val text: String,
    /** The translation a new note is saved in; null means the reader's current one. A highlight's
     *  page in Library sets the highlight's own, so the note matches it (#467). */
    val versionId: String? = null
) {
    /** Whether closing the editor now would lose something — a non-blank new note, or any edit
     *  to an existing note's text or verses. Drives NoteEditorSheet's "Discard note?" guard. */
    val hasUnsavedChanges: Boolean
        get() = if (existingNote == null) text.isNotBlank()
        else text != existingNote.text || verses != existingNote.verses
}

/** Something deleted that a Snackbar's Undo can bring back — see [BibleViewModel.undoDeletion]. */
sealed interface UndoableDeletion {
    data class OfHighlight(val highlight: Highlight) : UndoableDeletion
    data class OfNote(val note: Note) : UndoableDeletion
    data class OfMemoryVerse(val verse: MemoryVerse) : UndoableDeletion
    data class OfBookmark(val bookmark: ReadingPosition) : UndoableDeletion
}

/** A Snackbar action that goes somewhere, rather than undoing something. */
enum class MessageAction {
    /** Opens Library's Memorize tab (#362). */
    OPEN_MEMORIZE,
    /** "Learn it" (#442): all six games for the passage just added, [UserMessage.actionId]. */
    LEARN_MEMORY_VERSE
}

/** A one-shot message for MainActivity's Snackbar — with [undo], it gets an "Undo" action; with
 *  [action], a "View" (or "Learn it") action that goes there, about [actionId] if it needs one. */
data class UserMessage(val text: UiText, val undo: UndoableDeletion? = null, val action: MessageAction? = null, val actionId: Long? = null)

/** Looks up one verse's cached scripture text (see [BibleViewModel.libraryVerseText]) — a location
 *  alone isn't a safe key since the same verse's text can differ across versions. */
data class VerseTextKey(val versionId: String, val location: VerseLocationDto)

/** A stray pilcrow the plain-text fallback (no rich content) can't turn into a real paragraph
 *  break — same marker BibleText strips for the reading view; the Library screen's verse
 *  previews need the same cleanup. */
private const val LEGACY_PARAGRAPH_MARKER = "¶ "

/** How long "Share image" from the notification or widget waits for today's verse (#256). */
private const val DAILY_VERSE_WAIT_MS = 10_000L

/** (bookId, chapter) to take verse 1 from for [BibleViewModel.textSizeSample]: Genesis 1, then John 1. */
private val TEXT_SIZE_SAMPLE_CHAPTERS = listOf(1 to 1, 43 to 1)

/**
 * Short label for a translation: its catalog name, else the name stored with its download
 * (the catalog can be offline with no cached copy — #76), else the raw id, uppercased. The
 * bundled KJV has no catalog entry or download row (it isn't a real helloao id), so it's "KJV".
 * The NET Bible is always "NET", as its license asks, not the catalog's "NETB" (#617).
 */
fun versionLabelFor(
    versionId: String,
    catalog: List<BibleTranslation>,
    downloaded: Map<String, DownloadedVersionInfo>
): String {
    if (versionId == DEFAULT_VERSION.id) return "KJV"
    if (versionId == NetBible.ID) return NetBible.LABEL
    return catalog.firstOrNull { it.id == versionId }?.displayName
        ?: downloaded[versionId]?.name?.takeIf { it.isNotBlank() }
        ?: versionId.uppercase()
}

/** [versionId]'s language as the catalog gives it (ISO 639-3, like "spa"); null while the catalog
 *  isn't loaded, when the reader uses the app's language instead. */
fun versionLanguageFor(versionId: String, catalog: List<BibleTranslation>): String? = when (versionId) {
    DEFAULT_VERSION.id -> "eng"
    else -> LicensedBibles.languageCode(versionId) ?: catalog.firstOrNull { it.id == versionId }?.languageCode
}

/**
 * Who to credit for the text on screen, shown at the end of every chapter (#98). [license] is null
 * for the bundled KJV ([isBundled], public domain) and for a download whose license isn't known yet.
 */
data class TranslationCredit(
    /** Full title plus abbreviation, e.g. "Bíblia Livre (BLJ)". */
    val title: String,
    val license: TranslationLicense?,
    val isBundled: Boolean = false,
    /** A licensed Bible read through YouVersion (#366): credited to its publisher, not to bible.helloao.org. */
    val isLicensed: Boolean = false,
    /** The label at the end of [title], when it must link to a site itself: the NET Bible's (#617). */
    val linkedLabel: String? = null,
    val labelUrl: String? = null
)

/**
 * The credit for [versionId]. The license saved with the download wins over the catalog's, since
 * it describes the text actually on the device; the catalog fills in older downloads and is the
 * only source of a title until those have been backfilled (see BibleRepository.getAllVersions).
 * The NET Bible's notice is the app's own when neither has it (#608).
 */
fun translationCreditFor(
    versionId: String,
    catalog: List<BibleTranslation>,
    downloaded: Map<String, DownloadedVersionInfo>
): TranslationCredit {
    if (versionId == DEFAULT_VERSION.id) {
        return TranslationCredit(
            title = "${BUNDLED_TRANSLATION.nativeName} (${BUNDLED_TRANSLATION.displayName})",
            license = null,
            isBundled = true
        )
    }
    val listed = catalog.firstOrNull { it.id == versionId }
    val saved = downloaded[versionId]
    val label = versionLabelFor(versionId, catalog, downloaded)
    val fullName = listed?.nativeName?.takeIf { it.isNotBlank() } ?: saved?.fullName.orEmpty()
    return TranslationCredit(
        title = if (fullName.isBlank() || fullName == label) label else "$fullName ($label)",
        license = NetBible.withNotice(versionId, saved?.license ?: listed?.license),
        isLicensed = LicensedBibles.isLicensed(versionId),
        // A licensed Bible's publisher link has its own line under the title instead.
        linkedLabel = label.takeIf { versionId == NetBible.ID },
        labelUrl = NetBible.URL.takeIf { versionId == NetBible.ID }
    )
}

/**
 * Version state is split across three flows that the version picker composes
 * together rather than one combined "picker state" object:
 * - [selectedVersion] — which translation is on screen right now.
 * - [downloadedVersions] — every translation that actually has rows in local
 *   storage, keyed by id with a [DownloadedVersionInfo.schemaVersion] so the
 *   picker can tell "downloaded" apart from "downloaded but stale" (see
 *   [refreshDownloadedVersions]). This is queried from SQLite once per
 *   version-list load, not per row, and re-queried after every
 *   download/re-download so it never drifts from what's on disk.
 * - [downloadingVersionId]/[downloadProgress] — in-flight download state,
 *   `null` when nothing is downloading.
 *
 * Kept separate because they change independently: switching versions doesn't
 * touch the downloaded set, and a download in progress doesn't change which
 * version is currently selected until it finishes.
 */
class BibleViewModel(
    private val repository: BibleRepository,
    private val authRepository: AuthRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    semanticSearchApi: SemanticSearchApi = SemanticSearchApi(),
    phoneIsOnline: () -> Boolean = { true },
    serverWake: ServerWake? = null
) : ViewModel() {

    // The chapter on screen: its text, footnotes, highlights and notes, published together once
    // all of it is ready (#466) — see [ChapterContent] and [loadChapter]. Highlights and notes are
    // reloaded into it after any create/recolor/delete (see data/local/BibleDatabaseManager.kt).
    private val _chapterContent = MutableStateFlow(ChapterContent(bookId = 1, chapter = 1))
    val chapterContent: StateFlow<ChapterContent> = _chapterContent.asStateFlow()

    // The footnote currently shown in a bottom sheet, or null when none is open.
    private val _selectedFootnote = MutableStateFlow<Footnote?>(null)
    val selectedFootnote: StateFlow<Footnote?> = _selectedFootnote.asStateFlow()

    // Verses the user has long-pressed/tapped into selection, before choosing a highlight color.
    // Non-empty means "selection mode" is active — see onVerseTap/onVerseLongPress.
    private val _selectedVerses = MutableStateFlow<Set<VerseLocationDto>>(emptySet())
    val selectedVerses: StateFlow<Set<VerseLocationDto>> = _selectedVerses.asStateFlow()

    // The highlight created (or already covering) the current, still-open selection — set the
    // first time a color is picked for it, so picking a *different* color afterward (without
    // cancelling first) recolors that same highlight instead of stacking a duplicate on top of
    // it. Reset whenever the selected verse set itself changes, since a highlight's verse list
    // is immutable and an id tracked against the old set is meaningless once it's changed.
    private var activeSelectionHighlightId: Long? = null

    // The highlight whose "change color / remove" sheet is open, or null when none is —
    // shown when tapping (not long-pressing) an already-highlighted verse outside selection mode.
    private val _highlightPopup = MutableStateFlow<Highlight?>(null)
    val highlightPopup: StateFlow<Highlight?> = _highlightPopup.asStateFlow()

    // The open note editor sheet's state, or null when it's closed — see [NoteEditorState].
    private val _noteEditor = MutableStateFlow<NoteEditorState?>(null)
    val noteEditor: StateFlow<NoteEditorState?> = _noteEditor.asStateFlow()

    // One-shot Snackbar messages (deletion undo, copy confirmation) — a SharedFlow, not state,
    // so a message is shown once rather than re-shown on every recomposition/config change.
    private val _userMessages = MutableSharedFlow<UserMessage>(extraBufferCapacity = 4)
    val userMessages: SharedFlow<UserMessage> = _userMessages.asSharedFlow()

    // The open verse image editor (#254): what it shows, or null when it's closed. Here rather
    // than in a screen, so the reader, Home and the daily verse notification can all open it.
    private val _verseImageRequest = MutableStateFlow<VerseImageRequest?>(null)
    val verseImageRequest: StateFlow<VerseImageRequest?> = _verseImageRequest.asStateFlow()

    // The open editor's choices, set by whatever opens it.
    private val _verseImageOptions = MutableStateFlow(VerseImageOptions())
    val verseImageOptions: StateFlow<VerseImageOptions> = _verseImageOptions.asStateFlow()

    // The verse whose notes list sheet is open (a verse with 2+ notes was tapped), or null.
    private val _noteListVerse = MutableStateFlow<VerseLocationDto?>(null)
    val noteListVerse: StateFlow<VerseLocationDto?> = _noteListVerse.asStateFlow()

    // Every active highlight/note across all chapters — the Library screen's data, loaded on
    // demand (not kept live like the chapter's highlights and notes, since it's only ever
    // shown on its own screen) via [loadLibrary].
    private val _libraryHighlights = MutableStateFlow<List<Highlight>>(emptyList())
    val libraryHighlights: StateFlow<List<Highlight>> = _libraryHighlights.asStateFlow()

    private val _libraryNotes = MutableStateFlow<List<Note>>(emptyList())
    val libraryNotes: StateFlow<List<Note>> = _libraryNotes.asStateFlow()

    // The Memorize list (#362), newest first; Library's tab sorts it as the person picks.
    private val _libraryMemoryVerses = MutableStateFlow<List<MemoryVerse>>(emptyList())
    val libraryMemoryVerses: StateFlow<List<MemoryVerse>> = _libraryMemoryVerses.asStateFlow()

    // Declared up here, before init loads the Library (#502).
    private val _dailyMemoryPick = MutableStateFlow<DailyMemoryPick?>(null)

    /** Today's verse to memorize (#502), picked from the Memorize list once a day; null for an empty list. */
    val dailyMemoryPick: StateFlow<DailyMemoryPick?> = _dailyMemoryPick.asStateFlow()

    /** Home's Verse to memorize tile (#365): today's verse to memorize (#502), the same one the
     *  Memorize card and widget show (#525), and whether it's done. Null with an empty list. */
    val homeMemoryVerse: StateFlow<TodaysMemoryVerse?> =
        combine(_libraryMemoryVerses, _dailyMemoryPick) { verses, pick -> todaysMemoryVerse(verses, pick, dailyVerseDateKey()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Scripture text for every verse a library highlight/note covers, keyed by the version it was
    // made in (a highlight/note is immutable to its own version, and the same verse's text can
    // differ across versions) — the Library screen wants to show the actual verse, not just its
    // reference, but Highlight/Note only ever store locations, not text.
    private val _libraryVerseText = MutableStateFlow<Map<VerseTextKey, String>>(emptyMap())
    val libraryVerseText: StateFlow<Map<VerseTextKey, String>> = _libraryVerseText.asStateFlow()

    // Book names for every version a library highlight/note was made in, by version id — each is
    // labelled in its own translation, like its verse text, not the selected one (#54). See
    // [com.application.bibleapp.utils.bookNameInVersion].
    private val _libraryBookNames = MutableStateFlow<Map<String, Map<Int, String>>>(emptyMap())
    val libraryBookNames: StateFlow<Map<String, Map<Int, String>>> = _libraryBookNames.asStateFlow()

    // Translations library items were made in that aren't on this device, so their verse text
    // comes from KJV for now (#78) — see [libraryMissingVersionLabels].
    private val _libraryMissingVersions = MutableStateFlow<Set<String>>(emptySet())

    // Prompts sign-in the first time someone highlights or notes a verse while signed out —
    // not a wall (the feature already worked, local-first), just a one-time nudge that it'd
    // sync if they did. Shown at most once per app session: [signInNudgeOffered] tracks
    // "already offered" independent of [_showSignInNudge]'s own true/false, so dismissing it
    // doesn't cause the next highlight to immediately offer it again.
    private var signInNudgeOffered = false
    private val _showSignInNudge = MutableStateFlow(false)
    val showSignInNudge: StateFlow<Boolean> = _showSignInNudge.asStateFlow()

    private fun maybeOfferSignIn() {
        if (!authRepository.isLoggedIn && !signInNudgeOffered) {
            signInNudgeOffered = true
            _showSignInNudge.value = true
        }
    }

    fun dismissSignInNudge() {
        _showSignInNudge.value = false
    }

    private val _currentBook = MutableStateFlow(1)
    val currentBook: StateFlow<Int> = _currentBook

    // Book names in the selected version's own language, keyed by book_id — empty
    // for the bundled KJV and for a version downloaded before this was captured, in
    // which case lookups fall back to BibleBooks' hardcoded English names.
    private val _bookNames = MutableStateFlow<Map<Int, String>>(emptyMap())
    val bookNames: StateFlow<Map<Int, String>> = _bookNames.asStateFlow()

    // The selected version's own chapter/verse structure — empty (falls back to
    // BibleBooks' KJV-based structure) for the same reasons as _bookNames above.
    // Loaded alongside it everywhere the selected version changes.
    private val _chapterStructure = MutableStateFlow<ChapterStructure>(emptyMap())
    val chapterStructure: StateFlow<ChapterStructure> = _chapterStructure.asStateFlow()

    /** The currently-open book's name, in the selected version's own language. */
    val currentBookName: StateFlow<String> =
        combine(_currentBook, _bookNames) { bookId, names ->
            names[bookId] ?: BibleBooks.getBookById(bookId)?.name ?: "Unknown"
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    private val _currentChapter = MutableStateFlow(1)
    val currentChapter: StateFlow<Int> = _currentChapter

    private val _currentVerse = MutableStateFlow(1)
    val currentVerse: StateFlow<Int> = _currentVerse

    // Bumped to make the reader scroll to [currentVerse] again even when that value hasn't
    // changed — e.g. jumping to a bookmark in the chapter already on screen after scrolling away.
    private val _scrollRequest = MutableStateFlow(0)
    val scrollRequest: StateFlow<Int> = _scrollRequest.asStateFlow()

    // The verse at the top of the reader right now — what a new bookmark points at. Not state:
    // nothing renders it, and it changes on every scroll.
    private var topVisibleVerse = 1

    private val _bookmark = MutableStateFlow(repository.loadBookmark())
    val bookmark: StateFlow<ReadingPosition?> = _bookmark.asStateFlow()

    /** Books read lately with their last chapter, newest first, for the book picker (#440). */
    private val _recentPlaces = MutableStateFlow(repository.loadRecentPlaces())
    val recentPlaces: StateFlow<List<RecentPlace>> = _recentPlaces.asStateFlow()

    /** The bookmark as a display reference ("John 3:16") in the current translation's book names. */
    val bookmarkLabel: StateFlow<String?> =
        combine(_bookmark, _bookNames) { bookmark, names -> bookmark?.let { bookmarkLabelFor(it, names) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun bookmarkLabelFor(position: ReadingPosition, names: Map<Int, String> = _bookNames.value): String =
        "${names[position.bookId] ?: BibleBooks.getBookById(position.bookId)?.name ?: "Unknown"} ${position.chapter}:${position.verse}"

    private val _availableVersions = MutableStateFlow<List<BibleTranslation>>(emptyList())
    val availableVersions: StateFlow<List<BibleTranslation>> = _availableVersions.asStateFlow()

    private val _isLoadingVersions = MutableStateFlow(false)
    val isLoadingVersions: StateFlow<Boolean> = _isLoadingVersions.asStateFlow()

    private val _versionsError = MutableStateFlow<String?>(null)
    val versionsError: StateFlow<String?> = _versionsError.asStateFlow()

    private val _versionSearchQuery = MutableStateFlow("")
    val versionSearchQuery: StateFlow<String> = _versionSearchQuery.asStateFlow()

    // Search-as-you-type for the Search screen; it reads the version at search time.
    private val verseSearch = VerseSearch(
        scope = viewModelScope,
        search = repository::searchVerses,
        currentVersionId = { _selectedVersion.value.id },
        debounceMillis = {
            if (repository.isSearchedOnline(_selectedVersion.value.id)) VerseSearch.REMOTE_DEBOUNCE_MILLIS
            else VerseSearch.DEBOUNCE_MILLIS
        }
    )
    val searchQuery: StateFlow<String> = verseSearch.query
    val searchState: StateFlow<SearchUiState> = verseSearch.state

    // Search by meaning (#287): only on submit, from our server, in its own mode (#435), with a
    // matching topic guide's key passages first (#320), and the help card first of all for a crisis
    // (#324), from the phone's own phrases when the server can't answer (#330).
    private val meaningSearch = MeaningSearch(
        scope = viewModelScope,
        search = semanticSearchApi::search,
        resolve = { refs ->
            resolveMeaningVerses(refs, _selectedVersion.value.id) { versionId, bookId, chapter ->
                repository.getChapter(bookId, chapter, versionId)
            }
        },
        isEligible = ::offersMeaningSearch,
        phoneIsOnline = phoneIsOnline,
        serverWake = serverWake,
        resolvePassages = { refs ->
            resolveKeyPassages(refs, _selectedVersion.value.id) { versionId, bookId, chapter ->
                repository.getChapter(bookId, chapter, versionId)
            }
        },
        isCrisis = CrisisPhrases::matches,
        onCrisis = { recentSearchList.onCrisis(it) }
    )

    // Reporting a search whose results didn't help (#402): only from its sheet, on Send.
    private val reportSearch = semanticSearchApi::report

    /** Search by meaning's results (#287), shown in "By meaning" (#435). */
    val meaningSearchState: StateFlow<MeaningSearchState> = meaningSearch.state

    // "Exact words | By meaning" under the field (#435): the person's tap, kept until the field is
    // cleared, or else the app's guess from the words (searchModeFor). Only the shown one runs.
    private var searchModeChoice: SearchMode? = null
    private val _searchMode = MutableStateFlow(SearchMode.WORDS)
    val searchMode: StateFlow<SearchMode> = _searchMode.asStateFlow()

    // By meaning is shown because typing moved the switch there, until a search or a tap on it (#668).
    private val _movedToMeaning = MutableStateFlow(false)
    val movedToMeaning: StateFlow<Boolean> = _movedToMeaning.asStateFlow()

    // Derived from availableVersions + the search query — recomputed locally, no re-fetch.
    // Includes the bundled KJV, which the catalog doesn't list (#56).
    val groupedVersions: StateFlow<List<LanguageGroup>> =
        combine(_availableVersions, _versionSearchQuery) { versions, query ->
            groupVersionsByLanguage(withBundledTranslation(versions), query)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedVersion = MutableStateFlow(DEFAULT_VERSION)
    val selectedVersion: StateFlow<SelectedBibleVersion> = _selectedVersion.asStateFlow()

    // Locally downloaded versions, keyed by id, so the picker can badge "downloaded" /
    // "update available" without a DB query per row. Refreshed after every download.
    // Declared before [currentVersionLabel], which reads it as it's built (#76).
    private val _downloadedVersions = MutableStateFlow<Map<String, DownloadedVersionInfo>>(emptyMap())
    val downloadedVersions: StateFlow<Map<String, DownloadedVersionInfo>> = _downloadedVersions.asStateFlow()

    /**
     * Short label for the version button and share text (e.g. "KJV", "ESV") — see
     * [versionLabelFor]. Started eagerly: share text reads `.value` from screens that never
     * collect it (Home's verse card), where it would otherwise still be "KJV".
     */
    val currentVersionLabel: StateFlow<String> =
        combine(_selectedVersion, _availableVersions, _downloadedVersions) { selected, versions, downloaded ->
            versionLabelFor(selected.id, versions, downloaded)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, "KJV")

    /** The selected version's language, so its text hyphenates as that language and not the app's
     *  (#439) — see [versionLanguageFor]. */
    val currentVersionLanguage: StateFlow<String?> =
        combine(_selectedVersion, _availableVersions) { selected, versions ->
            versionLanguageFor(selected.id, versions)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), versionLanguageFor(DEFAULT_VERSION.id, emptyList()))

    /** Each missing library translation (#78) by id, with its name for the "Download" offer — the
     *  full name, which reads better in a sentence than an abbreviation, else the short label.
     *  Declared after the flows it reads, like [currentVersionLabel]. */
    val libraryMissingVersionLabels: StateFlow<Map<String, String>> =
        combine(_libraryMissingVersions, _availableVersions, _downloadedVersions) { missing, versions, downloaded ->
            missing.associateWith { id ->
                versions.firstOrNull { it.id == id }?.nativeName?.takeIf { it.isNotBlank() }
                    ?: versionLabelFor(id, versions, downloaded)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The credit at the end of each chapter (#98) — see [translationCreditFor]. */
    val currentTranslationCredit: StateFlow<TranslationCredit> =
        combine(_selectedVersion, _availableVersions, _downloadedVersions) { selected, versions, downloaded ->
            translationCreditFor(selected.id, versions, downloaded)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            translationCreditFor(DEFAULT_VERSION.id, emptyList(), emptyMap())
        )

    // A licensed version is searched through YouVersion (#382), where these common words always
    // find something, while the phone has only the chapters read so far: no check needed, or wanted.
    private val searchSuggestionFilter = SearchSuggestionFilter { word, versionId ->
        repository.isSearchedOnline(versionId) || repository.hasSearchMatch(word, versionId)
    }

    /** Examples for the empty Search screen (#596), in the selected version's language, and only
     *  the ones that find something in it — see [searchSuggestionsFor] (#88). */
    val searchExamples: StateFlow<SearchExamples> =
        combine(_selectedVersion, _availableVersions) { selected, versions ->
            Triple(selected.id, searchSuggestionsFor(selected.id, versions), searchPhrasesFor(selected.id, versions))
        }.distinctUntilChanged().transform { (versionId, words, phrases) ->
            val candidates = words + phrases
            val cached = searchSuggestionFilter.cached(versionId, candidates)
            if (cached != null) {
                emit(searchExamples(cached, phrases))
            } else {
                // Never the previous version's words while this one's are being checked.
                emit(SearchExamples(checking = true))
                emit(searchExamples(searchSuggestionFilter.matching(versionId, candidates), phrases))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchExamples(checking = true))

    private val recentSearchList =
        RecentSearchList(repository.loadRecentSearches(), repository::saveRecentSearches, CrisisPhrases::matches)
    /** Search's "Recent" list (#440), newest first, on this phone only, without crisis searches (#652). */
    val recentSearches: StateFlow<List<String>> = recentSearchList.searches

    private val _themeMode = MutableStateFlow(repository.loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _themePalette = MutableStateFlow(repository.loadThemePalette())
    val themePalette: StateFlow<ThemePalette> = _themePalette.asStateFlow()

    private val _widgetColors = MutableStateFlow(repository.loadWidgetColors())
    val widgetColors: StateFlow<WidgetColors> = _widgetColors.asStateFlow()

    private val _readingSettings = MutableStateFlow(repository.loadReadingSettings())
    /** The reader's "Aa" settings (#439): text size, alignment, line spacing and layout. */
    val readingSettings: StateFlow<ReadingSettings> = _readingSettings.asStateFlow()
    val verseTextScale: StateFlow<VerseTextScale> =
        _readingSettings.map { it.textScale }.stateIn(viewModelScope, SharingStarted.Eagerly, _readingSettings.value.textScale)

    /**
     * The Settings text-size preview's verse, in the selected version, so it shows the language
     * and script you actually read in. Genesis 1:1, or John 1:1 for NT-only translations; null
     * until loaded or if neither exists. Eager so Settings doesn't open on a blank preview.
     */
    val textSizeSample: StateFlow<String?> =
        _selectedVersion.map { version ->
            TEXT_SIZE_SAMPLE_CHAPTERS.firstNotNullOfOrNull { (bookId, chapter) ->
                repository.getChapter(bookId, chapter, version.id)
                    .firstOrNull { it.verse == 1 }
                    ?.text?.removePrefix(LEGACY_PARAGRAPH_MARKER)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Shown on Home — fetched independently of currentBook/currentChapter so it
    // doesn't disturb the user's actual reading position.
    private val _verseOfTheDay = MutableStateFlow<DailyVerseUI?>(null)
    val verseOfTheDay: StateFlow<DailyVerseUI?> = _verseOfTheDay.asStateFlow()

    // The reference of the verse on Home — OurManna's or the curated fallback, whichever is
    // shown — so tapping the card opens the very verse it displays (#181). Set with it.
    private var verseOfTheDayRef: DailyVerseRef? = null

    // The day the verse on Home was loaded for and the reference the repository gave for it —
    // what refreshVerseOfTheDayIfStale compares with today's (#183). Null until the first load.
    private var verseOfTheDayLoadedFor: Pair<String, DailyVerseRef>? = null

    // Each turns true once its first load has finished, whatever it found. MainActivity keeps the
    // startup screen up until all three have, so Home opens on the real chapter, highlights and
    // verse instead of Genesis 1 and an empty list that then jump (#161).
    private val _startupChapterLoaded = MutableStateFlow(false)
    private val _startupLibraryLoaded = MutableStateFlow(false)

    /** The reader's first chapter is in, so [chapterContent] is the real place, not Genesis 1 (#541). */
    val startupChapterLoaded: StateFlow<Boolean> = _startupChapterLoaded.asStateFlow()

    /** The Library's lists have loaded at least once, so an empty one really is empty (#363). */
    val libraryLoaded: StateFlow<Boolean> = _startupLibraryLoaded.asStateFlow()
    private val _startupVerseOfTheDayLoaded = MutableStateFlow(false)
    val isStartupContentReady: StateFlow<Boolean> =
        combine(_startupChapterLoaded, _startupLibraryLoaded, _startupVerseOfTheDayLoaded) { chapter, library, verse ->
            chapter && library && verse
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _notificationEnabled = MutableStateFlow(repository.isNotificationEnabled())
    val notificationEnabled: StateFlow<Boolean> = _notificationEnabled.asStateFlow()

    private val _notificationTime = MutableStateFlow(repository.loadNotificationTime())
    val notificationTime: StateFlow<NotificationTime> = _notificationTime.asStateFlow()

    // The Memorize reminder (#464) and its one-time offer after the first passage is added.
    private val _memorizeReminderEnabled = MutableStateFlow(repository.isMemorizeReminderEnabled())
    val memorizeReminderEnabled: StateFlow<Boolean> = _memorizeReminderEnabled.asStateFlow()

    private val _memorizeReminderTime = MutableStateFlow(repository.loadMemorizeReminderTime())
    val memorizeReminderTime: StateFlow<NotificationTime> = _memorizeReminderTime.asStateFlow()

    private val _showMemorizeReminderOffer = MutableStateFlow(false)
    val showMemorizeReminderOffer: StateFlow<Boolean> = _showMemorizeReminderOffer.asStateFlow()

    // The daily verse wallpaper (#257), in Settings › Daily wallpaper.
    private val _dailyWallpaper = MutableStateFlow(repository.loadDailyWallpaper())
    val dailyWallpaper: StateFlow<DailyWallpaperSettings> = _dailyWallpaper.asStateFlow()

    // Settings › Image style (#597): Home's verse card, the wallpaper and the editor's first style.
    private val _imageStyle = MutableStateFlow(repository.loadImageStyle())
    val imageStyle: StateFlow<ImageStyleSetting> = _imageStyle.asStateFlow()

    // ---- Sync preferences & status (Phase G) — actual WorkManager (re)scheduling happens in the
    // composable that has a Context (SettingsView), same split already used for
    // SyncScheduler.triggerImmediateSync in Navigation.kt; this ViewModel just owns the
    // persisted values and the StateFlows Settings observes. ----

    private val _autoSyncEnabled = MutableStateFlow(repository.isAutoSyncEnabled())
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

    private val _wifiOnlySync = MutableStateFlow(repository.isWifiOnlySyncEnabled())
    val wifiOnlySync: StateFlow<Boolean> = _wifiOnlySync.asStateFlow()

    private val _lastSyncCompletedAt = MutableStateFlow(repository.loadLastSyncCompletedAt())
    val lastSyncCompletedAt: StateFlow<String?> = _lastSyncCompletedAt.asStateFlow()

    // Phase H — mutually exclusive with a fresh success (SyncWorker clears this the moment a pass
    // fully succeeds), so it's always the current truth without comparing timestamps against
    // lastSyncCompletedAt to see which is "newer".
    private val _lastSyncFailed = MutableStateFlow(repository.isLastSyncFailed())
    val lastSyncFailed: StateFlow<Boolean> = _lastSyncFailed.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    /** The first sync after signing in is running — e.g. a reinstall bringing highlights back,
     *  which can take most of a minute while the server wakes up (#79). Empty screens say so
     *  instead of looking like there's nothing to restore. */
    val isRestoringContent: StateFlow<Boolean> =
        combine(SyncEvents.isRunning, _lastSyncCompletedAt) { running, lastCompleted -> running && lastCompleted == null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setAutoSyncEnabled(enabled: Boolean) {
        _autoSyncEnabled.value = enabled
        repository.setAutoSyncEnabled(enabled)
    }

    fun setWifiOnlySync(enabled: Boolean) {
        _wifiOnlySync.value = enabled
        repository.setWifiOnlySyncEnabled(enabled)
    }

    /** Re-reads the persisted "last synced"/"last failed" stamps — call when Settings opens,
     *  since a background periodic sync could have updated either since the ViewModel's initial
     *  value was read. */
    fun refreshSyncStatus() {
        _lastSyncCompletedAt.value = repository.loadLastSyncCompletedAt()
        _lastSyncFailed.value = repository.isLastSyncFailed()
    }

    /** Drives a short-lived spinner for the manual "Sync now" button — polls for
     *  [BibleRepository.loadLastSyncCompletedAt] to change rather than wiring a full WorkManager
     *  WorkInfo observer just for this one button. The actual trigger
     *  ([com.application.bibleapp.worker.SyncScheduler.triggerImmediateSync]) is called by the
     *  composable, which has the Context it needs; this just watches for it to finish.
     *
     *  Doesn't poll [BibleRepository.isLastSyncFailed] to end the wait early — SyncWorker only
     *  sets it once retries are exhausted (see MAX_RETRY_ATTEMPTS), and WorkManager's backoff
     *  between retries already runs well past this 10s window, so a manual tap can't observe a
     *  "final" failure this way; it can only ever time out waiting on one. The status line still
     *  picks up the flag on the next [refreshSyncStatus] once a background retry does resolve. */
    fun awaitManualSync() {
        if (_isSyncing.value) return
        _isSyncing.value = true
        val before = repository.loadLastSyncCompletedAt()
        viewModelScope.launch {
            repeat(20) {
                delay(500)
                val current = repository.loadLastSyncCompletedAt()
                if (current != before) {
                    _lastSyncCompletedAt.value = current
                    _lastSyncFailed.value = false
                    _isSyncing.value = false
                    return@launch
                }
            }
            _isSyncing.value = false
        }
    }

    // Download state
    private val _downloadingVersionId = MutableStateFlow<String?>(null)
    val downloadingVersionId: StateFlow<String?> = _downloadingVersionId.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _downloadError = MutableStateFlow<UiText?>(null)
    val downloadError: StateFlow<UiText?> = _downloadError.asStateFlow()

    // Informational (not an error): set when a download succeeded but some content
    // wasn't available for this version (e.g. an NT-only translation).
    private val _downloadInfo = MutableStateFlow<UiText?>(null)
    val downloadInfo: StateFlow<UiText?> = _downloadInfo.asStateFlow()

    init {
        // The last version the user picked is persisted across process restarts. Only
        // trust it if it's still actually downloaded — local data may have been cleared.
        viewModelScope.launch {
            // First, so a withdrawn licensed version that was selected falls back to the KJV (#381).
            repository.removeWithdrawnVersions()
            val persistedId = repository.loadSelectedVersion()
            val isAvailable = persistedId == DEFAULT_VERSION.id || repository.isVersionDownloaded(persistedId)
            _selectedVersion.value = if (isAvailable) SelectedBibleVersion(id = persistedId) else DEFAULT_VERSION
            _bookNames.value = repository.getBookNames(_selectedVersion.value.id)
            _chapterStructure.value = repository.getChapterStructure(_selectedVersion.value.id)
            prepareSearch(_selectedVersion.value.id)
            val lastPosition = repository.loadReadingPosition()
            loadChapter(lastPosition.bookId, lastPosition.chapter, lastPosition.verse)
            loadVerseOfTheDay()
        }
        loadAvailableVersions()
        observeEsvAvailability()
        refreshDownloadedVersions()
        observeSync()
    }

    /**
     * The ESV's status check answers in the background, often after the version list was built
     * (#561): when it changes, the ESV joins the list or leaves it, without restarting the app. An
     * empty list is left alone: it's still loading (and reads the answer when it's done) or failed.
     * A reader already on the ESV when it leaves keeps it: saved chapters still open, and others
     * say the version isn't available ([BibleRepository.loadChapter]).
     */
    private fun observeEsvAvailability() {
        viewModelScope.launch {
            repository.esvAvailable.collect { available ->
                _availableVersions.update { versions ->
                    if (versions.isEmpty()) versions else BibleRepository.withEsv(versions, available)
                }
            }
        }
    }

    /** The sync worker writes straight to the database; these keep the open screens in step
     *  with it (#79). Each flow's current value is skipped — it's what's already on screen. */
    private fun observeSync() {
        viewModelScope.launch { SyncEvents.contentVersion.drop(1).collect { refreshUserContent() } }
        viewModelScope.launch { SyncEvents.passesFinished.drop(1).collect { refreshSyncStatus() } }
        viewModelScope.launch {
            // Only sent for a device that hadn't been read on yet (#82), so this never moves
            // someone away from where they were reading.
            SyncEvents.restoredReadingPosition.collect { loadChapter(it.bookId, it.chapter, it.verse) }
        }
    }

    // Today's verse from the repository (OurManna's, cached once per day, or the curated one
    // when it can't be fetched); falls back to the local curated list too if it returns a
    // reference this app can't resolve (unrecognized book name, verse not present in the
    // currently selected translation, etc.) — this must never throw, so the Home screen
    // always has something to show instead of crashing on launch.
    private fun loadVerseOfTheDay() {
        viewModelScope.launch {
            val todayKey = dailyVerseDateKey()
            val ref = runCatching { repository.getDailyVerse() }.getOrElse { VerseOfTheDay.forToday() }
            val remoteVerse = runCatching { resolveVerse(ref) }.getOrNull()
            val curated = VerseOfTheDay.forToday()
            verseOfTheDayRef = if (remoteVerse != null) ref else curated
            _verseOfTheDay.value = remoteVerse ?: resolveVerse(curated)
            verseOfTheDayLoadedFor = todayKey to ref
            _startupVerseOfTheDayLoaded.value = true
        }
    }

    /**
     * Called each time the app comes to the foreground (#183): reloads the Verse of the Day when
     * the one on Home is from an earlier day — the app was left open overnight — or isn't the one
     * cached for today, e.g. it's the offline fallback and today's can now be fetched. A plain
     * one-row read otherwise, so a fresh verse costs nothing.
     */
    fun refreshVerseOfTheDayIfStale() {
        // Null while the first load (from init) is still running — that one already gets today's.
        val loaded = verseOfTheDayLoadedFor ?: return
        viewModelScope.launch {
            val todaysCached = runCatching { repository.getTodaysCachedDailyVerse() }.getOrNull()
            if (loaded.first == dailyVerseDateKey() && loaded.second == todaysCached) return@launch
            loadVerseOfTheDay()
        }
    }

    private suspend fun resolveVerse(ref: DailyVerseRef): DailyVerseUI? {
        val bookName = _bookNames.value[ref.bookId] ?: BibleBooks.getBookById(ref.bookId)?.name ?: return null
        val chapterVerses = repository.getChapter(ref.bookId, ref.chapter, _selectedVersion.value.id)
        return resolveDailyVerseUI(bookName, ref, chapterVerses)
    }

    /** A Bible Helper answer's cited passage, from the selected translation or the bundled KJV
     *  when it lacks the verses (#129) — see [loadAiVersePassage]. */
    suspend fun aiVersePassage(reference: VerseReference): AiVersePassage? =
        loadAiVersePassage(reference, _selectedVersion.value.id) { versionId ->
            repository.getChapter(reference.bookId, reference.chapter, versionId)
        }

    /** [versionId]'s short label ("KJV", "RV1909"), as on the version button — see [versionLabelFor]. */
    fun versionLabel(versionId: String): String =
        versionLabelFor(versionId, _availableVersions.value, _downloadedVersions.value)

    /** The reader's "Try again" after [ChapterContent.problem]. */
    fun retryChapter() = loadChapter(_currentBook.value, _currentChapter.value, _currentVerse.value)

    // Every chapter opens through this, one at a time (#466): see [ChapterLoader].
    private val chapterLoader = ChapterLoader(viewModelScope, ::readChapter, ::showChapter)

    /** Everything the reader shows for [ref], in the selected version. */
    private suspend fun readChapter(ref: ChapterRef): ChapterContent {
        val versionId = _selectedVersion.value.id
        val load = repository.loadChapter(bookId = ref.bookId, chapter = ref.chapter, versionId = versionId)
        return ChapterContent(
            bookId = ref.bookId,
            chapter = ref.chapter,
            verses = load.verses,
            footnotes = repository.getFootnotes(bookId = ref.bookId, chapter = ref.chapter, versionId = versionId),
            highlights = repository.getHighlightsForChapter(ref.bookId, ref.chapter),
            notes = repository.getNotesForChapter(ref.bookId, ref.chapter),
            // Only a YouVersion chapter not read yet can fail to load (#366); the reader says why.
            problem = load.problem.takeIf { load.verses.isEmpty() },
            gap = if (chapterNotInVersion(versionId, load)) ChapterGap.CHAPTER_MISSING else chapterGap(ref, versionId, load.verses)
        )
    }

    /**
     * What [versionId] lacks in [ref] next to the usual numbering (#538), for a downloaded
     * bible.helloao.org version: the bundled KJV is the yardstick, and the licensed Bibles come
     * with their publishers' own numbering. See [ChapterGaps].
     */
    private suspend fun chapterGap(ref: ChapterRef, versionId: String, verses: List<VerseUI>): ChapterGap? {
        if (versionId == "kjv" || LicensedBibles.isLicensed(versionId) || verses.isEmpty()) return null
        val structure = repository.getChapterStructure(versionId)[ref.bookId].orEmpty()
        if (structure.isEmpty()) return null
        val kjv = repository.getChapter(ref.bookId, ref.chapter, "kjv")
        return ChapterGaps.find(
            bookId = ref.bookId,
            chapter = ref.chapter,
            verseLengths = verses.lengthsByNumber(),
            kjvLengths = kjv.lengthsByNumber(),
            structure = structure
        )
    }

    /** Whether [load] is empty because [versionId] doesn't have the chapter (#552). */
    private suspend fun chapterNotInVersion(versionId: String, load: ChapterLoad): Boolean =
        // Asks the database only for an empty chapter, which is rare.
        load.verses.isEmpty() && ChapterGaps.wholeChapterMissing(
            versesEmpty = true,
            hasProblem = load.problem != null,
            versionOnDevice = repository.isVersionDownloaded(versionId)
        )

    private fun List<VerseUI>.lengthsByNumber(): Map<Int, Int> =
        mapNotNull { verse -> verse.verse?.let { it to verse.text.removePrefix("¶ ").length } }.toMap()

    /** Puts [content] on screen; the book and chapter everything else reads change with it. */
    private fun showChapter(content: ChapterContent) {
        _chapterContent.value = content
        _currentBook.value = content.bookId
        _currentChapter.value = content.chapter
    }

    fun loadChapter(bookId: Int, chapterId: Int, verseId: Int = 1) {
        // A new chapter means any in-progress selection or open popup belongs to verses that
        // are about to leave the screen.
        _selectedVerses.value = emptySet()
        activeSelectionHighlightId = null
        _highlightPopup.value = null
        _noteEditor.value = null
        val versionId = _selectedVersion.value.id
        chapterLoader.open(ChapterRef(bookId, chapterId)) { content ->
            val verses = content.verses
            val verse = verseId.coerceIn(1, verses.size.coerceAtLeast(1))
            // Scrolled to only now that the new chapter is in, never on the one it replaces (#466).
            _currentVerse.value = verse
            _scrollRequest.update { it + 1 }
            _startupChapterLoaded.value = true
            // A licensed version's next chapters are saved in the background, for offline (#384).
            if (verses.isNotEmpty()) repository.readAheadFrom(versionId, bookId, chapterId)
            if (verses.isNotEmpty()) _recentPlaces.value = repository.addRecentPlace(bookId, chapterId)
            // Reopening the stored position on launch isn't a move, so it's not pushed as new (#82).
            repository.saveReadingPosition(bookId, chapterId, verse, versionId)?.let { changedAt ->
                syncReadingProgressToServer(versionId, bookId, chapterId, verse, changedAt)
            }
        }
    }

    /** The chapter asked for last, even if it's still loading: Next and Previous move from here (#466). */
    private fun requestedChapter(): ChapterRef =
        chapterLoader.requested ?: ChapterRef(_currentBook.value, _currentChapter.value)

    /** Reloads everything showing highlights or notes — after a sync changed them (#79) or
     *  sign-out removed them (#81). */
    private fun refreshUserContent() {
        reloadHighlightsInChapter()
        reloadNotesInChapter()
        loadLibrary()
        // Another device's streak days came in, or the account's left with it (#462).
        _practiceDays.value = repository.loadPracticeDays()
    }

    /** Sign-out (#81) or deleting the account (#141) removed its highlights and notes from the
     *  device: close anything still showing one, and reload the screens. */
    fun onAccountContentRemoved() {
        _highlightPopup.value = null
        if (_noteEditor.value?.existingNote != null) _noteEditor.value = null
        _noteListVerse.value = null
        refreshUserContent()
        refreshSyncStatus()
    }

    private fun reloadHighlightsInChapter() {
        val ref = _chapterContent.value.ref
        viewModelScope.launch {
            val highlights = repository.getHighlightsForChapter(ref.bookId, ref.chapter)
            // Not if another chapter replaced it meanwhile: that one read its own.
            _chapterContent.update { if (it.ref == ref && !it.isLoading) it.copy(highlights = highlights) else it }
        }
    }

    private fun reloadNotesInChapter() {
        val ref = _chapterContent.value.ref
        viewModelScope.launch {
            val notes = repository.getNotesForChapter(ref.bookId, ref.chapter)
            _chapterContent.update { if (it.ref == ref && !it.isLoading) it.copy(notes = notes) else it }
        }
    }

    /** Long-press always starts/extends a selection, regardless of whether the verse is already highlighted. */
    fun onVerseLongPress(location: VerseLocationDto) {
        toggleVerseSelection(location)
    }

    /** In selection mode, a tap toggles that verse. Outside selection mode, tapping an
     *  already-highlighted verse opens its change-color/remove sheet (which links its notes);
     *  tapping a verse with only notes opens them the same way its badge does, so the small
     *  badge isn't the only way in; tapping a plain verse is a no-op. */
    fun onVerseTap(location: VerseLocationDto) {
        if (_selectedVerses.value.isNotEmpty()) {
            toggleVerseSelection(location)
            return
        }
        // Most recent wins if an overlap from before decision 19 (or another client) survives —
        // the same one BibleView paints, so the sheet matches the color on screen.
        val highlight = _chapterContent.value.highlights.filter { location in it.verses }.maxByOrNull { it.createdAt }
        if (highlight != null) {
            _highlightPopup.value = highlight
        } else {
            onNoteBadgeTap(location)
        }
    }

    private fun toggleVerseSelection(location: VerseLocationDto) {
        // The set is about to change, so any highlight tracked against the *old* set no longer
        // means anything — see activeSelectionHighlightId's own doc comment.
        activeSelectionHighlightId = null
        _selectedVerses.update { current ->
            if (location in current) current - location else current + location
        }
    }

    /** Copy/Share text for the current selection (see [buildVerseShareText]), or null when
     *  nothing is selected. Ends selection mode — both actions hand the verses off and are done. */
    fun takeSelectionShareText(): String? {
        val selection = _selectedVerses.value.toList()
        if (selection.isEmpty()) return null
        val textByLocation = _chapterContent.value.verses.mapNotNull { verse ->
            val bookId = verse.bookId ?: return@mapNotNull null
            val chapter = verse.chapter ?: return@mapNotNull null
            val number = verse.verse ?: return@mapNotNull null
            VerseLocationDto(bookId, chapter, number) to verse.text.removePrefix(LEGACY_PARAGRAPH_MARKER)
        }.toMap()
        val names = _bookNames.value
        val text = buildVerseShareText(
            verses = selection,
            textOf = textByLocation::get,
            bookName = { id -> names[id] ?: BibleBooks.getBookById(id)?.name ?: "" },
            versionLabel = currentVersionLabel.value,
            publisherLink = currentPublisherLink()
        )
        clearSelection()
        return text
    }

    /** The selection as a passage for "Ask about this verse" (#132), or null when nothing with
     *  text is selected. Ends selection mode, like Copy and Share. A verse stored as several rows
     *  is joined back together. */
    fun takeSelectionAiPassage(): AiQuestionPassage? {
        val selection = _selectedVerses.value
        if (selection.isEmpty()) return null
        // A licensed Bible's text is shown with the question but never sent to Bible Helper
        // (#383, docs/bible-licensing.md): the passage says which version, and the server quotes the BSB.
        val versionId = _selectedVersion.value.id
        val licensedVersionId = versionId.takeIf { LicensedBibles.isLicensed(it) }
        val textByLocation = _chapterContent.value.verses
            .filter { it.bookId != null && it.chapter != null && it.verse != null }
            .groupBy { VerseLocationDto(it.bookId!!, it.chapter!!, it.verse!!) }
            .mapValues { (_, rows) -> rows.joinToString(" ") { it.text.removePrefix(LEGACY_PARAGRAPH_MARKER).trim() } }
        val names = _bookNames.value
        val passage = buildAiQuestionPassage(
            selection = selection,
            textOf = textByLocation::get,
            bookName = { id -> names[id] ?: BibleBooks.getBookById(id)?.name ?: "" },
            versionLabel = currentVersionLabel.value,
            licensedVersionId = licensedVersionId
        )
        clearSelection()
        // A version whose terms bar any AI use (the ESV, #377) isn't even shown with the question:
        // the conversation keeps only its reference, and the server quotes the BSB as for the others.
        return if (LicensedBibles.allowsAi(versionId)) passage else passage?.copy(text = "")
    }

    /**
     * Opens the verse image editor (#254) for the current selection, with the same passage as
     * text for its "too long" fallback. Ends selection mode, like Copy and Share. A verse stored
     * as several rows is joined back together, and the translation's license notice (#98) goes
     * on the image with it.
     */
    fun shareSelectionAsImage() {
        val selection = _selectedVerses.value
        if (selection.isEmpty()) return
        val sorted = selection.distinct().sortedWith(compareBy({ it.bookId }, { it.chapter }, { it.verse }))
        val textByLocation = _chapterContent.value.verses
            .filter { it.bookId != null && it.chapter != null && it.verse != null }
            .groupBy { VerseLocationDto(it.bookId!!, it.chapter!!, it.verse!!) }
            .mapValues { (_, rows) -> rows.joinToString(" ") { it.text.removePrefix(LEGACY_PARAGRAPH_MARKER).trim() } }
        val names = _bookNames.value
        val bookName = { id: Int -> names[id] ?: BibleBooks.getBookById(id)?.name ?: "" }
        val lines = sorted.mapNotNull { location ->
            textByLocation[location]?.takeIf { it.isNotBlank() }?.let { VerseImageLine(location.verse, it) }
        }
        if (lines.isEmpty()) return
        val versionLabel = currentVersionLabel.value
        val content = VerseImageContent(
            lines = lines,
            reference = formatFullVerseRefs(sorted, bookName),
            versionLabel = versionLabel,
            notice = currentLicenseNotice()
        )
        val shareText = buildVerseShareText(sorted, textByLocation::get, bookName, versionLabel, currentPublisherLink())
        clearSelection()
        // The last share's layout, in the style from Settings (#597).
        _verseImageOptions.value = repository.loadVerseImageOptions().withStyle(_imageStyle.value, _themePalette.value)
        _verseImageRequest.value = VerseImageRequest(content, shareText)
    }

    /** Opens the verse image editor for today's verse (#256), with a "Verse of the Day" label on
     *  the image. It starts as the very image Home shows (#597). Null-safe: does nothing until
     *  the daily verse has loaded. */
    fun shareVerseOfTheDayAsImage(label: String) {
        val content = verseOfTheDayImageContent(label) ?: return
        val shareText = verseOfTheDayShareText() ?: return
        _verseImageOptions.value = verseOfTheDayImageOptions(_imageStyle.value, _themePalette.value)
        _verseImageRequest.value = VerseImageRequest(content = content, shareText = shareText)
    }

    /** Today's verse as a verse image (#256), labelled [label]: what Share image starts from, and
     *  what Home draws as its Verse of the Day card (#365). Null until the daily verse has loaded. */
    fun verseOfTheDayImageContent(label: String): VerseImageContent? {
        val verse = _verseOfTheDay.value ?: return null
        return VerseImageContent(
            lines = verse.verses.map { VerseImageLine(it.number, it.text) },
            reference = verse.reference,
            versionLabel = currentVersionLabel.value,
            notice = currentLicenseNotice(),
            label = label
        )
    }

    /** From the daily verse notification's or widget's "Share image" (#256): the app has just
     *  started, so this waits for today's verse to load (it always does, offline included,
     *  from the curated list), then opens the editor. */
    fun shareVerseOfTheDayAsImageWhenReady(label: String) {
        viewModelScope.launch {
            withTimeoutOrNull(DAILY_VERSE_WAIT_MS) { _verseOfTheDay.filterNotNull().first() } ?: return@launch
            shareVerseOfTheDayAsImage(label)
        }
    }

    /** A licensed Bible's (#366) or the NET Bible's (#617) site for shared text; null for every other translation. */
    private fun currentPublisherLink(): String? =
        LicensedBibles.publisherUrl(_selectedVersion.value.id)

    /** The selected translation's license notice (#98), for a verse image. Computed here rather
     *  than read from [currentTranslationCredit], which only updates while the reader shows it. */
    private fun currentLicenseNotice(): String? =
        translationCreditFor(_selectedVersion.value.id, _availableVersions.value, _downloadedVersions.value)
            .license?.notice

    fun closeVerseImage() {
        _verseImageRequest.value = null
    }

    fun updateVerseImageOptions(options: VerseImageOptions) {
        // The theme's look belongs to the screen drawing it, not to the saved choices (#434).
        _verseImageOptions.value = options.copy(themeLook = null)
        // The daily verse always starts as Home's card, so its changes are for that share only;
        // from the reader, the layout is remembered (never the style, #597).
        if (_verseImageRequest.value?.content?.label == null) repository.saveVerseImageOptions(options)
    }

    /** The Home verse card's Copy/Share text, in the same `"…" — Ref (VER)` shape as a reader
     *  selection (see [buildVerseShareText]). Null until the daily verse has loaded. */
    fun verseOfTheDayShareText(): String? = _verseOfTheDay.value?.let { verse ->
        val quote = "\"${verse.text.trim()}\"\n— ${verse.reference} (${currentVersionLabel.value})"
        currentPublisherLink()?.let { "$quote\n$it" } ?: quote
    }

    /** For confirmations the system doesn't already show (e.g. copy on Android 12 and older). */
    fun showMessage(text: UiText) {
        _userMessages.tryEmit(UserMessage(text))
    }

    fun clearSelection() {
        _selectedVerses.value = emptySet()
        activeSelectionHighlightId = null
    }

    private val _compare = MutableStateFlow<CompareState?>(null)
    /** The Compare sheet (#436), or null while it's closed. */
    val compare: StateFlow<CompareState?> = _compare.asStateFlow()
    /** Parent of the open Compare's loads, so closing it stops them; changing its versions doesn't. */
    private var compareJobs: Job? = null
    /** How many more unsaved licensed chapters this Compare may fetch by itself ([MAX_COMPARE_UNSAVED_LICENSED]). */
    private var compareFetchBudget = 0

    /**
     * Opens Compare (#436) for the selected verses, in every version chosen for it, the reader's
     * first. Ends selection mode, like Copy and Share; more than [MAX_COMPARE_VERSES] verses keep
     * the selection, with a message saying why, as Memorize does.
     */
    fun compareSelection() {
        val bookId = _currentBook.value
        val chapter = _currentChapter.value
        val verses = _selectedVerses.value.filter { it.bookId == bookId && it.chapter == chapter }.map { it.verse }.distinct().sorted()
        if (verses.isEmpty()) return
        if (verses.size > MAX_COMPARE_VERSES) {
            showMessage(UiText.Plural(R.plurals.message_compare_too_many, MAX_COMPARE_VERSES, MAX_COMPARE_VERSES))
            return
        }
        val names = _bookNames.value
        val reference = formatFullVerseRefs(verses.map { VerseLocationDto(bookId, chapter, it) }) { id ->
            names[id] ?: BibleBooks.getBookById(id)?.name ?: ""
        }
        clearSelection()
        closeCompare()
        val request = CompareRequest(bookId, chapter, verses, reference)
        compareFetchBudget = MAX_COMPARE_UNSAVED_LICENSED
        _compare.value = CompareState(request, emptyList())
        launchCompare { showCompareVersions(request, compareVersionIdsNow()) }
    }

    /**
     * The selected verses as the study notes sheet's passage (#487), ending selection mode like
     * Compare; null with nothing selected in the chapter on screen.
     */
    fun takeSelectionStudyPassage(): StudyPage.Passage? {
        val bookId = _currentBook.value
        val chapter = _currentChapter.value
        val verses = _selectedVerses.value.filter { it.bookId == bookId && it.chapter == chapter }.map { it.verse }.distinct().sorted()
        if (verses.isEmpty()) return null
        clearSelection()
        return StudyPage.Passage(bookId, chapter, verses)
    }

    private fun launchCompare(block: suspend CoroutineScope.() -> Unit) {
        val parent = compareJobs ?: SupervisorJob(viewModelScope.coroutineContext[Job]).also { compareJobs = it }
        viewModelScope.launch(parent, block = block)
    }

    /** Every version on the phone, for Compare's chooser: the bundled KJV, then the rest by label. */
    fun compareVersionsOnDevice(): List<CompareCard> = compareOnDeviceIds().map { compareCard(it, CompareText.Loading) }

    private fun compareOnDeviceIds(): List<String> =
        listOf(DEFAULT_VERSION.id) + _downloadedVersions.value.keys
            .filter { it != DEFAULT_VERSION.id }
            .sortedBy { versionLabel(it).lowercase() }

    private fun compareVersionIdsNow(): List<String> =
        compareVersionIds(_selectedVersion.value.id, compareOnDeviceIds(), repository.loadCompareVersions())

    /** Compare's "+ Add version" chooser changed which versions it shows; remembered for next time. */
    fun setCompareVersions(versionIds: Set<String>) {
        val state = _compare.value ?: return
        repository.saveCompareVersions(versionIds + _selectedVersion.value.id)
        launchCompare { showCompareVersions(state.request, compareVersionIdsNow()) }
    }

    /** A card's "Tap to load" or "Try again": one fetch the reader asked for, so outside the budget. */
    fun loadCompareVersion(versionId: String) {
        val request = _compare.value?.request ?: return
        launchCompare { loadCompareCard(request, versionId) }
    }

    /** Tapping a card: the reader switches to that version, at the compared verses. */
    fun readInCompareVersion(versionId: String) {
        val request = _compare.value?.request ?: return
        closeCompare()
        selectVersion(versionId, verse = request.verses.first())
    }

    fun closeCompare() {
        compareJobs?.cancel()
        compareJobs = null
        _compare.value = null
    }

    /** Shows [versionIds]' cards for [request], keeping those already there, and loads the new ones. */
    private suspend fun showCompareVersions(request: CompareRequest, versionIds: List<String>) {
        val shown = _compare.value?.takeIf { it.request == request }?.cards.orEmpty().associateBy { it.versionId }
        val new = versionIds.filter { it !in shown }
        val unsaved = withContext(Dispatchers.IO) {
            new.filter { id -> isUnsavedLicensed(id) { repository.hasSavedChapter(it, request.bookId, request.chapter) } }.toSet()
        }
        val deferred = compareDeferredIds(new, { it in unsaved }, compareFetchBudget)
        compareFetchBudget -= (unsaved - deferred).size
        updateCompare(request) {
            versionIds.map { id -> shown[id] ?: compareCard(id, if (id in deferred) CompareText.TapToLoad else CompareText.Loading) }
        }
        // A few at a time, as a licensed version's word search fetches its chapters (#382).
        val permits = Semaphore(LICENSED_PARALLEL_CHAPTERS)
        coroutineScope {
            new.filter { it !in deferred }.forEach { id -> launch { permits.withPermit { loadCompareCard(request, id) } } }
        }
    }

    private suspend fun loadCompareCard(request: CompareRequest, versionId: String) {
        setCompareText(request, versionId, CompareText.Loading)
        val load = repository.loadChapter(request.bookId, request.chapter, versionId)
        setCompareText(request, versionId, compareTextOf(load, request))
    }

    private fun setCompareText(request: CompareRequest, versionId: String, text: CompareText) =
        updateCompare(request) { cards -> cards.map { if (it.versionId == versionId) it.copy(text = text) else it } }

    /** Changes the open Compare's cards, unless it closed or moved on to other verses meanwhile. */
    private fun updateCompare(request: CompareRequest, change: (List<CompareCard>) -> List<CompareCard>) {
        _compare.update { state -> if (state?.request == request) state.copy(cards = change(state.cards)) else state }
    }

    private fun compareCard(versionId: String, text: CompareText): CompareCard {
        val credit = translationCreditFor(versionId, _availableVersions.value, _downloadedVersions.value)
        val publisherUrl = LicensedBibles.publisherUrl(versionId)
        return CompareCard(
            versionId = versionId,
            label = versionLabel(versionId),
            title = credit.title,
            text = text,
            publisherUrl = publisherUrl,
            // A licensed version's (or the NET's) notice goes with its text, as on Home (#434); another
            // translation's only when its license asks for one (#98).
            notice = LicensedBibles.notice(versionId)?.takeIf { publisherUrl != null } ?: credit.license?.notice
        )
    }

    /** Applies a color to every currently selected verse — the *first* color choice for this
     *  selection creates a new highlight; picking a different color afterward, without
     *  cancelling first, recolors that same highlight instead of stacking a duplicate on top of
     *  it. Deliberately leaves the selection (and this toolbar) open afterward, so a note can
     *  still be added to the same verses without having to reselect them.
     *
     *  A verse belongs to at most one highlight (api_contract.md decision 19): selecting exactly
     *  one existing highlight's verses just recolors it; otherwise every highlight the selection
     *  overlaps gives those verses up — deleted and re-created over its remaining verses, since a
     *  highlight's verse list is immutable (decision 14) — before the new one is created. */
    fun highlightSelection(colorArgb: Int) {
        val selection = _selectedVerses.value
        if (selection.isEmpty()) return
        val versionId = _selectedVersion.value.id
        val existingId = activeSelectionHighlightId
        viewModelScope.launch {
            if (existingId != null) {
                repository.recolorHighlight(existingId, colorArgb)
            } else {
                val overlapped = _chapterContent.value.highlights.filter { h -> h.verses.any { it in selection } }
                val exactMatch = overlapped.singleOrNull()?.takeIf { it.verses.toSet() == selection }
                if (exactMatch != null) {
                    repository.recolorHighlight(exactMatch.localId, colorArgb)
                    activeSelectionHighlightId = exactMatch.localId
                } else {
                    overlapped.forEach { old ->
                        repository.deleteHighlight(old.localId)
                        val remaining = old.verses.filterNot { it in selection }
                        if (remaining.isNotEmpty()) repository.createHighlight(old.versionId, remaining, old.color)
                    }
                    activeSelectionHighlightId = repository.createHighlight(versionId, selection.toList(), colorArgb).localId
                    maybeOfferSignIn()
                }
            }
            reloadHighlightsInChapter()
            // Library and an item's page on the back stack show these too (#509).
            loadLibrary()
        }
    }

    fun recolorHighlight(highlight: Highlight, colorArgb: Int) {
        _highlightPopup.value = null
        viewModelScope.launch {
            repository.recolorHighlight(highlight.localId, colorArgb)
            reloadHighlightsInChapter()
            loadLibrary()
        }
    }

    fun removeHighlight(highlight: Highlight) {
        _highlightPopup.value = null
        // Out of Library's list at once, so its page, if open behind the reader, shows the
        // "no longer available" state on Back instead of the deleted highlight (#509, #492).
        _libraryHighlights.update { it.filterNot { h -> h.localId == highlight.localId } }
        viewModelScope.launch {
            repository.deleteHighlight(highlight.localId)
            reloadHighlightsInChapter()
        }
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_highlight_removed), UndoableDeletion.OfHighlight(highlight)))
    }

    /** The Snackbar's Undo after any highlight/note deletion — restores the soft-deleted row
     *  (or re-creates it, if a sync already purged it) and refreshes both the reader and Library. */
    fun undoDeletion(deletion: UndoableDeletion) {
        viewModelScope.launch {
            when (deletion) {
                is UndoableDeletion.OfHighlight -> repository.restoreHighlight(deletion.highlight)
                is UndoableDeletion.OfNote -> repository.restoreNote(deletion.note)
                is UndoableDeletion.OfMemoryVerse -> repository.restoreMemoryVerse(deletion.verse)
                is UndoableDeletion.OfBookmark -> {
                    setBookmark(deletion.bookmark)
                    return@launch
                }
            }
            reloadHighlightsInChapter()
            reloadNotesInChapter()
            loadLibrary()
        }
    }

    fun dismissHighlightPopup() {
        _highlightPopup.value = null
    }

    /**
     * The selection toolbar's Memorize (#362): adds one verse, or a run of consecutive verses up to
     * [MAX_MEMORY_PASSAGE_VERSES], to the Memorize list in the version being read. A longer or
     * broken-up selection stays selected, with a message saying why. A passage already on the
     * list isn't added twice; its message opens the list either way.
     */
    fun memorizeSelection() {
        val passage = when (val result = memorySelectionOf(_selectedVerses.value)) {
            is MemorySelection.Passage -> result.passage
            MemorySelection.TooLong -> {
                showMessage(UiText.Plural(R.plurals.message_memorize_too_long, MAX_MEMORY_PASSAGE_VERSES, MAX_MEMORY_PASSAGE_VERSES))
                return
            }
            MemorySelection.NotOnePassage -> {
                showMessage(UiText.Res(R.string.message_memorize_not_one_passage))
                return
            }
            MemorySelection.Empty -> return
        }
        val versionId = _selectedVersion.value.id
        clearSelection()
        viewModelScope.launch {
            val added = if (repository.findActiveMemoryVerse(passage) == null) repository.addMemoryVerse(versionId, passage) else null
            if (added != null) {
                maybeOfferSignIn()
                maybeOfferMemorizeReminder()
                // Loaded before the message, since its "Learn it" opens a practice that looks the
                // passage and its text up in the Library's lists.
                loadLibrary()
                libraryJob?.join()
            }
            // A passage just added offers to learn it now (#442); one already there opens the list.
            _userMessages.tryEmit(
                if (added != null) {
                    UserMessage(UiText.Res(R.string.message_memorize_added), action = MessageAction.LEARN_MEMORY_VERSE, actionId = added.localId)
                } else {
                    UserMessage(UiText.Res(R.string.message_memorize_already_added), action = MessageAction.OPEN_MEMORIZE)
                }
            )
        }
    }

    /** Opens the editor to attach a new note to the current selection — sorted into Bible order
     *  since [selectedVerses] is a Set with no guaranteed iteration order (contract decision 12). */
    fun openNoteEditorForSelection() {
        val verses = _selectedVerses.value.toList().sortedWith(
            compareBy({ it.bookId }, { it.chapter }, { it.verse })
        )
        if (verses.isEmpty()) return
        _selectedVerses.value = emptySet()
        activeSelectionHighlightId = null
        _noteEditor.value = NoteEditorState(existingNote = null, verses = verses, text = "")
    }

    /** Opens the editor on an existing note — reached from its inline glyph in the reading view. */
    fun openNoteEditorForNote(note: Note) {
        _noteEditor.value = NoteEditorState(existingNote = note, verses = note.verses, text = note.text)
    }

    /** A verse's note badge was tapped: one note opens straight into the editor; several open
     *  the list sheet so every one of them is reachable, not just whichever came first. */
    fun onNoteBadgeTap(location: VerseLocationDto) {
        val notes = _chapterContent.value.notes.filter { location in it.verses }
        when {
            notes.size == 1 -> openNoteEditorForNote(notes.first())
            notes.size > 1 -> _noteListVerse.value = location
        }
    }

    fun dismissNoteList() {
        _noteListVerse.value = null
    }

    fun openNoteFromList(note: Note) {
        _noteListVerse.value = null
        openNoteEditorForNote(note)
    }

    /** "Add another note" from a verse's notes list — a new note over just that verse. */
    fun addNoteToVerse(location: VerseLocationDto) {
        _noteListVerse.value = null
        _noteEditor.value = NoteEditorState(existingNote = null, verses = listOf(location), text = "")
    }

    /** Reached from a Library highlight card: jumps to its chapter and arms selection mode over
     *  its exact verses, with color-picking already wired to recolor it (see
     *  [activeSelectionHighlightId]) rather than stack a duplicate on top of it — one tap away
     *  from either recoloring or attaching a note, instead of having to re-find and re-select
     *  the verse(s) by hand. */
    fun openHighlightFromLibrary(highlight: Highlight) {
        val first = highlight.verses.minWithOrNull(compareBy({ it.bookId }, { it.chapter }, { it.verse })) ?: return
        setBook(first.bookId, first.chapter, first.verse)
        _selectedVerses.value = highlight.verses.toSet()
        activeSelectionHighlightId = highlight.localId
    }

    /** Reached from Home's Verse of the Day card (#181): opens the reader at that verse in the
     *  selected translation, with it — or every verse of a range like John 3:20-21 — selected so
     *  it stands out, ready to highlight or note. */
    fun openVerseOfTheDay() {
        val ref = verseOfTheDayRef ?: return
        val shown = _verseOfTheDay.value ?: return
        setBook(ref.bookId, ref.chapter, ref.startVerse)
        _selectedVerses.value = shown.verses.mapTo(mutableSetOf()) { VerseLocationDto(ref.bookId, ref.chapter, it.number) }
    }

    /** Reached from a Library note card: jumps to its chapter and opens the note straight into
     *  its editor, pre-filled — generic verse selection wouldn't help edit a note's *text*, and
     *  routing it through [openNoteEditorForSelection] would risk saving a second, blank note
     *  over the same verses instead of updating this one. */
    fun openNoteFromLibrary(note: Note) {
        val first = note.verses.minWithOrNull(compareBy({ it.bookId }, { it.chapter }, { it.verse })) ?: return
        setBook(first.bookId, first.chapter, first.verse)
        openNoteEditorForNote(note)
    }

    /** "Add a note" on a highlight's page in Library (#467): a new note over the highlight's
     *  verses, in its translation. */
    fun openNoteEditorForVerses(versionId: String, verses: List<VerseLocationDto>) {
        if (verses.isEmpty()) return
        val ordered = verses.sortedWith(compareBy({ it.bookId }, { it.chapter }, { it.verse }))
        _noteEditor.value = NoteEditorState(existingNote = null, verses = ordered, text = "", versionId = versionId)
    }

    fun updateNoteEditorText(text: String) {
        _noteEditor.update { it?.copy(text = text) }
    }

    /** No-ops if this would empty the verse list — a note must cover at least one verse
     *  (contract decision 17). */
    fun removeVerseFromNoteEditor(location: VerseLocationDto) {
        _noteEditor.update { state ->
            if (state == null || state.verses.size <= 1) state
            else state.copy(verses = state.verses.filterNot { it == location })
        }
    }

    fun dismissNoteEditor() {
        _noteEditor.value = null
    }

    /** Creates a new note, or updates the one being edited — both the verse list and text are
     *  editable in place for notes (contract decision 14, unlike highlights). */
    fun saveNoteEditor() {
        val state = _noteEditor.value ?: return
        if (state.verses.isEmpty() || state.text.isBlank()) return
        _noteEditor.value = null
        viewModelScope.launch {
            val existing = state.existingNote
            if (existing == null) {
                repository.createNote(state.versionId ?: _selectedVersion.value.id, state.verses, state.text)
                maybeOfferSignIn()
            } else {
                repository.updateNote(existing.localId, state.verses, state.text)
            }
            reloadNotesInChapter()
            // Library and an item's page on the back stack show the note too (#509).
            loadLibrary()
        }
    }

    fun deleteNoteEditor() {
        val existing = _noteEditor.value?.existingNote ?: return
        _noteEditor.value = null
        // Out of Library's list at once, as in [removeHighlight] (#509).
        _libraryNotes.update { it.filterNot { n -> n.localId == existing.localId } }
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_note_deleted), UndoableDeletion.OfNote(existing)))
        viewModelScope.launch {
            repository.deleteNote(existing.localId)
            reloadNotesInChapter()
        }
    }

    private var libraryJob: Job? = null

    /** Loads every active highlight/note for the Library screen, plus the actual scripture text
     *  each one covers — call when it opens; sync and downloads call it again when they change
     *  what it shows (#79, #78). Everything is read first and published together, so a reload
     *  never shows an item without its text or with a fallback book name first. */
    fun loadLibrary() {
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            val highlights = repository.getAllActiveHighlights()
            val notes = repository.getAllActiveNotes()
            val memoryVerses = repository.getAllActiveMemoryVerses()
            val versionIds = (highlights.map { it.versionId } + notes.map { it.versionId } + memoryVerses.map { it.versionId }).toSet()
            // A translation that isn't on this device, e.g. after a reinstall restored highlights
            // made in it (#78): show KJV's text for those verses instead of a blank, and offer
            // the download.
            val missingVersions = versionIds.filterTo(mutableSetOf()) {
                it != DEFAULT_VERSION.id && !repository.isVersionDownloaded(it)
            }
            val bookNames = versionIds.associateWith { repository.getBookNames(it) }

            // One chapter fetch per distinct (version, book, chapter) triple covered by any
            // highlight/note, however many individual verses in it are actually referenced —
            // cheap local-SQLite reads, and far fewer round trips than one per verse.
            val neededChapters = (highlights.asSequence().flatMap { h -> h.verses.asSequence().map { Triple(h.versionId, it.bookId, it.chapter) } } +
                notes.asSequence().flatMap { n -> n.verses.asSequence().map { Triple(n.versionId, it.bookId, it.chapter) } } +
                memoryVerses.asSequence().map { Triple(it.versionId, it.bookId, it.chapter) })
                .toSet()

            val textByKey = mutableMapOf<VerseTextKey, String>()
            neededChapters.forEach { (versionId, bookId, chapter) ->
                val textVersion = if (versionId in missingVersions) DEFAULT_VERSION.id else versionId
                repository.getChapter(bookId, chapter, textVersion).forEach { verse ->
                    val v = verse.verse ?: return@forEach
                    val location = VerseLocationDto(bookId, chapter, v)
                    textByKey[VerseTextKey(versionId, location)] = verse.text.removePrefix(LEGACY_PARAGRAPH_MARKER)
                }
            }

            _libraryBookNames.value = bookNames
            _libraryVerseText.value = textByKey
            _libraryMissingVersions.value = missingVersions
            _libraryHighlights.value = highlights
            _libraryNotes.value = notes
            // Today's verse is recorded on its passage (#583) before the list is shown, so it's due at once.
            _libraryMemoryVerses.value = refreshDailyMemoryPick(memoryVerses)
            _startupLibraryLoaded.value = true
        }
    }

    /** The "Download" button next to a translation the Library is showing in KJV (#78). The
     *  Library reloads with the real text once it's in (see [downloadAndSwitch]). */
    fun downloadMissingVersion(versionId: String) {
        if (_downloadingVersionId.value != null) return
        _downloadInfo.value = null
        viewModelScope.launch {
            if (!downloadAndSwitch(versionId, switchAfter = false)) {
                showMessage(_downloadError.value ?: UiText.Res(R.string.download_failed))
            }
        }
    }

    /** Swipe-to-delete from the Library list. Also refreshes the in-chapter highlight state
     *  in case the deleted highlight belonged to whatever chapter is currently loaded in
     *  BibleView — cheap no-op reload otherwise, since the ViewModel (and its StateFlows) is
     *  shared across screens rather than recreated per navigation. */
    fun deleteLibraryHighlight(highlight: Highlight) {
        _libraryHighlights.update { it.filterNot { h -> h.localId == highlight.localId } }
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_highlight_removed), UndoableDeletion.OfHighlight(highlight)))
        viewModelScope.launch {
            repository.deleteHighlight(highlight.localId)
            reloadHighlightsInChapter()
        }
    }

    /** Picks today's verse, or keeps the one picked earlier today, and records it on its passage
     *  ([BibleRepository.refreshDailyMemoryPick], #583). Runs again after every sync, from
     *  [refreshUserContent]'s [loadLibrary], so a pick or pass from another device comes in.
     *  Returns [verses] with today's recorded. */
    private suspend fun refreshDailyMemoryPick(verses: List<MemoryVerse>): List<MemoryVerse> {
        val (pick, updated) = repository.refreshDailyMemoryPick(verses, System.currentTimeMillis())
        _dailyMemoryPick.value = pick
        return updated
    }

    /**
     * The empty Memorize tab's one-tap start (#502): adds Home's verse of the day, in the version
     * being read, as the first passage on the list.
     */
    fun addVerseOfTheDayToMemorize() {
        val ref = verseOfTheDayRef ?: return
        val passage = MemoryPassage(ref.bookId, ref.chapter, ref.startVerse, ref.endVerse ?: ref.startVerse)
        if (passage.verseEnd - passage.verseStart + 1 > MAX_MEMORY_PASSAGE_VERSES) {
            showMessage(UiText.Plural(R.plurals.message_memorize_too_long, MAX_MEMORY_PASSAGE_VERSES, MAX_MEMORY_PASSAGE_VERSES))
            return
        }
        val versionId = _selectedVersion.value.id
        viewModelScope.launch {
            if (repository.findActiveMemoryVerse(passage) == null) {
                repository.addMemoryVerse(versionId, passage)
                maybeOfferSignIn()
                maybeOfferMemorizeReminder()
            }
            loadLibrary()
        }
    }

    /** Swipe-to-remove on Library's Memorize tab (#362), with Undo. */
    fun deleteLibraryMemoryVerse(verse: MemoryVerse) {
        _libraryMemoryVerses.update { it.filterNot { v -> v.localId == verse.localId } }
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_memorize_removed), UndoableDeletion.OfMemoryVerse(verse)))
        viewModelScope.launch {
            repository.deleteMemoryVerse(verse.localId)
            // Today's verse removed: another is picked (not yesterday's), as it would be after a restart.
            if (_dailyMemoryPick.value?.localId == verse.localId) {
                val updated = refreshDailyMemoryPick(_libraryMemoryVerses.value)
                _libraryMemoryVerses.update { list -> list.map { v -> updated.firstOrNull { it.localId == v.localId } ?: v } }
            }
        }
    }

    /** Opens the reader at a Memorize passage with it selected, as Home's verse card does: from
     *  a practice page's "Read in the Bible" (#363). */
    fun openMemoryVerseFromLibrary(verse: MemoryVerse) = openMemoryPassage(verse.bookId, verse.chapter, verse.verseStart, verse.verseEnd)

    private val _practiceDays = MutableStateFlow(repository.loadPracticeDays())

    /** The daily practice streak (#363): days in a row, up to today, with today's verse passed
     *  (#502), on any of the account's devices (#462). */
    val practiceStreakDays: StateFlow<Int> = _practiceDays
        .map { it.streak(practiceDayKey()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _practiceDays.value.streak(practiceDayKey()))

    private val _gamePlays = MutableStateFlow(repository.loadGamePlays())

    /** How many times each game was finished on this device (#476): a game's hint shows for its first few. */
    val gamePlays: StateFlow<Map<PracticeGame, Int>> = _gamePlays

    /**
     * A practice of [verses] is starting: which of them are on their first day (#442). Those that
     * begin it now are remembered for the rest of the day, so leaving Memorize and coming back
     * doesn't stop their climb (#481).
     */
    fun startFirstDayPractice(verses: List<MemoryVerse>): Set<Long> {
        val (ids, firstDay) = repository.loadFirstDayVerses().starting(verses, dailyVerseDateKey(), System.currentTimeMillis())
        repository.saveFirstDayVerses(firstDay)
        return ids
    }

    /**
     * A practice game finished (#363): moves the passage along the schedule
     * ([applyPracticeResult]) and saves the change for sync. Only a due passage (#583) can move:
     * the rest is extra practice. A pass on a due passage means it's no longer due; a pass on
     * today's verse (#502) also marks it done and counts today for the streak, whatever its
     * review date. A missed day's verse passed later doesn't count for today's streak. The
     * Library list is updated in place, so the next game and the cards see it at once. Null if the
     * passage was removed meanwhile. [firstDay]: the practice began on the passage's first day (#442).
     * [lampPlayable]: false when the passage plays Unscramble in place of Lamp (#478).
     */
    fun recordMemoryPractice(
        localId: Long,
        game: PracticeGame,
        passed: Boolean,
        firstDay: Boolean = false,
        lampPlayable: Boolean = true
    ): PracticeOutcome? {
        val verse = _libraryMemoryVerses.value.firstOrNull { it.localId == localId } ?: return null
        val outcome = applyPracticeResult(
            verse, game, passed, System.currentTimeMillis(), firstDay = firstDay, lampPlayable = lampPlayable, dailyDue = verse.isDue()
        )
        val today = dailyVerseDateKey()
        val daily = _dailyMemoryPick.value
        if (passed && game != PracticeGame.WHICH_REFERENCE && daily != null && daily.day == today && daily.localId == localId && !daily.done) {
            val done = daily.copy(done = true)
            _dailyMemoryPick.value = done
            repository.saveDailyMemoryPick(done)
            _practiceDays.value = repository.recordPracticeDay(practiceDayKey())
        }
        val plays = (_gamePlays.value[game] ?: 0) + 1
        _gamePlays.update { it + (game to plays) }
        repository.saveGamePlays(game, plays)
        val passedDue = passed && game != PracticeGame.WHICH_REFERENCE && verse.isDue()
        val progress = outcome.progress
        if (progress == null && !passedDue) return outcome
        _libraryMemoryVerses.update { list ->
            list.map {
                if (it.localId != localId) return@map it
                val moved = progress?.let(it::withProgress) ?: it
                if (passedDue) moved.copy(dailyPassed = true) else moved
            }
        }
        viewModelScope.launch {
            if (progress != null) repository.updateMemoryProgress(localId, progress)
            if (passedDue) repository.markMemoryDailyPassed(verse)
        }
        return outcome
    }

    /** The memorize widget's Practice (#463), on a fresh start: the daily feed (#502), today's
     *  verse first, as the Memorize tab's Play opens it, once the Library has loaded. Null with
     *  an empty list. */
    suspend fun dailyPracticeIdsWhenStarted(): List<Long>? {
        _startupLibraryLoaded.first { it }
        return dailyPracticeIds()
    }

    /** The daily feed's passages (#502), today's verse first: what the Memorize tab's Play, the
     *  widget's Practice and Home's tile (#525) open. Null with an empty list. */
    fun dailyPracticeIds(): List<Long>? {
        val pick = _dailyMemoryPick.value ?: return null
        return dailyFeedOrder(_libraryMemoryVerses.value, pick.localId, System.currentTimeMillis())
            .map { it.localId }
            .ifEmpty { null }
    }

    /** A tap on the "Verse to memorize" widget (#364), on a fresh start: the reader on the
     *  passage, selected, once the stored reading position has loaded, so that load can't
     *  replace it. Returns when it's open, for MainActivity to show the reader. */
    suspend fun openMemoryPassageWhenStarted(passage: MemoryPassage) {
        _startupChapterLoaded.first { it }
        openMemoryPassage(passage.bookId, passage.chapter, passage.verseStart, passage.verseEnd)
    }

    private fun openMemoryPassage(bookId: Int, chapter: Int, verseStart: Int, verseEnd: Int) {
        setBook(bookId, chapter, verseStart)
        _selectedVerses.value = (verseStart..verseEnd).map { VerseLocationDto(bookId, chapter, it) }.toSet()
        activeSelectionHighlightId = null
    }

    fun deleteLibraryNote(note: Note) {
        _libraryNotes.update { it.filterNot { n -> n.localId == note.localId } }
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_note_deleted), UndoableDeletion.OfNote(note)))
        viewModelScope.launch {
            repository.deleteNote(note.localId)
            reloadNotesInChapter()
        }
    }

    /** Fire-and-forget: a failed background sync shouldn't interrupt someone just reading —
     *  the position is already safely saved locally via [BibleRepository.saveReadingPosition]
     *  regardless of whether this succeeds, and the sync worker sends it later if this doesn't
     *  (#82). Stamped [changedAt], the moment it was read. No-ops when signed out. */
    private fun syncReadingProgressToServer(versionId: String, bookId: Int, chapter: Int, verse: Int, changedAt: String) {
        if (!authRepository.isLoggedIn) return
        viewModelScope.launch {
            readingProgressRepository.updateProgress(versionId, bookId, chapter, verse, readAt = changedAt)
                .onSuccess { repository.markReadingPositionPushed(changedAt) }
        }
    }

    /** Pulls the position saved from any other device and jumps there — called right after a
     *  successful login/register (see Navigation.kt), so signing in on a new device picks up
     *  where the user left off elsewhere instead of staying on this device's local position.
     *  Unless this device has read further since then: then it stays, and sync pushes it (#82). */
    fun syncReadingProgressFromServer() {
        if (!authRepository.isLoggedIn) return
        viewModelScope.launch {
            readingProgressRepository.getProgress().onSuccess { remote ->
                if (remote == null) return@onSuccess
                val local = repository.loadReadingProgress()
                if (serverPositionWins(remote.updatedAt, local.changedAt) &&
                    repository.saveReadingPositionFromServer(remote, expectedChangedAt = local.changedAt)
                ) {
                    loadChapter(remote.bookId, remote.chapter, remote.verse)
                }
            }
        }
    }

    fun onTopVisibleVerseChange(verse: Int) {
        topVisibleVerse = verse
    }

    /** Bookmarks the verse at the top of the reader, replacing any earlier bookmark. */
    fun bookmarkCurrentPosition() {
        val position = ReadingPosition(_currentBook.value, _currentChapter.value, topVisibleVerse)
        setBookmark(position)
        showMessage(UiText.Res(R.string.message_bookmarked, bookmarkLabelFor(position)))
    }

    fun removeBookmark() {
        val removed = _bookmark.value ?: return
        setBookmark(null)
        _userMessages.tryEmit(UserMessage(UiText.Res(R.string.message_bookmark_removed), UndoableDeletion.OfBookmark(removed)))
    }

    private fun setBookmark(position: ReadingPosition?) {
        _bookmark.value = position
        repository.saveBookmark(position)
    }

    /** Scrolls the chapter on screen to [verse], even when it's the verse already scrolled to. */
    private fun scrollToVerse(verse: Int) {
        _currentVerse.value = verse
        _scrollRequest.update { it + 1 }
    }

    /** Opens the reader at the bookmark — scrolling to it even within the chapter already on screen. */
    fun goToBookmark() {
        val bookmark = _bookmark.value ?: return
        if (bookmark.bookId == _currentBook.value && bookmark.chapter == _currentChapter.value && _chapterContent.value.verses.isNotEmpty()) {
            scrollToVerse(bookmark.verse)
            repository.saveReadingPosition(bookmark.bookId, bookmark.chapter, bookmark.verse, _selectedVersion.value.id)
        } else {
            loadChapter(bookmark.bookId, bookmark.chapter, bookmark.verse)
        }
    }

    /** Opens the footnote bottom sheet for [noteId] in the chapter currently on screen, if found. */
    fun selectFootnote(noteId: Int) {
        _selectedFootnote.value = _chapterContent.value.footnotes.firstOrNull { it.noteId == noteId }
    }

    fun dismissFootnote() {
        _selectedFootnote.value = null
    }

    fun previousChapter() {
        val from = requestedChapter()
        previousStop(from.bookId, from.chapter, _chapterStructure.value::chapterCount)
            ?.let { loadChapter(it.book, it.chapter) }
    }

    fun nextChapter() {
        val from = requestedChapter()
        nextStop(from.bookId, from.chapter, _chapterStructure.value::chapterCount, BibleBooks.allBooks.size)
            ?.let { loadChapter(it.book, it.chapter) }
    }

    // The title and book change with the chapter's text when it's shown, not before (#466).
    fun setBook(bookId: Int, chapter: Int = 1, verse: Int = 1) = loadChapter(bookId, chapter, verse)

    fun setChapter(chapterId: Int) = loadChapter(requestedChapter().bookId, chapterId)

    fun onSearchQueryChange(newQuery: String) {
        // Clearing the field (the X, or deleting it all) starts over with the app's guess (#435).
        if (newQuery.isBlank() && verseSearch.query.value.isNotBlank()) searchModeChoice = null
        val mode = searchModeFor(newQuery)
        _movedToMeaning.value = movedToMeaning(from = _searchMode.value, to = mode, already = _movedToMeaning.value)
        _searchMode.value = mode
        verseSearch.onQueryChange(newQuery, search = mode == SearchMode.WORDS)
        meaningSearch.onQueryChange(newQuery)
    }

    /** A tap on "Exact words" or "By meaning" (#435): the search runs again in that mode, right away.
     *  A tap on the mode already shown keeps it while typing goes on, whatever the words suggest. */
    fun onSearchModeChange(mode: SearchMode) {
        searchModeChoice = mode
        _movedToMeaning.value = false
        val query = verseSearch.query.value
        val shown = searchModeFor(query)
        if (shown == _searchMode.value) return
        _searchMode.value = shown
        when (shown) {
            SearchMode.WORDS -> {
                meaningSearch.onQueryChange("")
                verseSearch.submit()
            }
            SearchMode.MEANING -> {
                rememberSearch(query)
                verseSearch.onQueryChange(query, search = false)
                meaningSearch.submit(query)
            }
        }
    }

    private fun searchModeFor(query: String): SearchMode = searchModeFor(query, searchModeChoice, ::isWordsOnlySearch)

    /** A verse reference or a quoted phrase (#435): Search runs it in Exact words only. */
    fun isWordsOnlySearch(query: String): Boolean =
        isWordsOnly(query) { parseVerseReference(it, _bookNames.value) != null }

    /** A verse reference ("John 3:16"): its result is the passage itself, so no words are marked
     *  in it and the testament chips have nothing to filter (#440). */
    fun isVerseReference(query: String): Boolean = parseVerseReference(query, _bookNames.value) != null

    /** What the "No results" page offers for [state] (#649); null when nothing would help. */
    fun noResultsStep(state: SearchUiState): NoResultsStep? =
        noResultsStep(state) { isVerseReference(it) || isUnsupportedReference(it) }

    /** Several chapters or a list of verses ("Matthew 5-7"), which Search can't look up yet (#649). */
    fun isUnsupportedReference(query: String): Boolean = isUnsupportedReference(query, _bookNames.value)

    /** Searches the same words without their quotation marks (#649), still as Exact words. */
    fun searchWithoutQuotes() {
        searchModeChoice = SearchMode.WORDS
        onSearchQueryChange(withoutQuotes(verseSearch.query.value))
        onSearchSubmit()
    }

    /** Retry after more results couldn't be loaded (a licensed version, #382). */
    fun onSearchLoadMore() = verseSearch.loadMore()

    /** Finds all of a licensed version's results while the Search screen is shown (#636). */
    suspend fun loadAllSearchResults() = verseSearch.loadAll()

    /** Search now in the shown mode (#435), without waiting for typing to pause (keyboard Search
     *  key, a suggestion, Retry). By meaning runs only then (#287). */
    fun onSearchSubmit() {
        _movedToMeaning.value = false
        rememberSearch(verseSearch.query.value)
        when (_searchMode.value) {
            SearchMode.WORDS -> verseSearch.submit()
            SearchMode.MEANING -> meaningSearch.submit(verseSearch.query.value)
        }
    }

    /**
     * Adds [query] to Recent (#440). Called when a search is asked for (the Search key, a chip or
     * tile, a mode tap that runs By meaning) and when one of its results is opened, so a search
     * typed and read as it appears counts too, but not every half-typed word that ran on the way.
     */
    fun rememberSearch(query: String) = recentSearchList.add(query)

    /** "Remove from Recent" on one search (#652). */
    fun removeRecentSearch(query: String) = recentSearchList.remove(query)

    /** Recent's Clear (#440). */
    fun clearRecentSearches() = recentSearchList.clear()

    /** What reporting the current search would send (#402), or null until search by meaning has answered. */
    fun searchReportDraft(): SearchReportDraft? =
        meaningSearch.state.value.reportDraft(_selectedVersion.value.id)

    /** Sends [draft], with the app's [language] (an AppLanguage tag) and version, without the account. */
    suspend fun sendSearchReport(draft: SearchReportDraft, language: String): SearchReportResult =
        reportSearch(draft.toRequest(language, BuildConfig.VERSION_NAME))

    /** Whether search by meaning takes [query]: not a verse reference or a quoted phrase (#287). */
    private fun offersMeaningSearch(query: String): Boolean =
        isMeaningSearchEligible(query) { parseVerseReference(it, _bookNames.value) != null }

    fun onVersionSearchQueryChange(query: String) {
        _versionSearchQuery.value = query
    }

    fun setThemePalette(palette: ThemePalette) {
        _themePalette.value = palette
        repository.saveThemePalette(palette)
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        repository.saveThemeMode(mode)
    }

    fun setWidgetColors(colors: WidgetColors) {
        _widgetColors.value = colors
        repository.saveWidgetColors(colors)
    }

    fun setVerseTextScale(scale: VerseTextScale) = setReadingSettings(_readingSettings.value.copy(textScale = scale))

    /** Applied at once, so the reader behind the "Aa" sheet shows each choice as it's made (#439). */
    fun setReadingSettings(settings: ReadingSettings) {
        _readingSettings.value = settings
        repository.saveReadingSettings(settings)
    }

    fun updateDailyWallpaper(settings: DailyWallpaperSettings) {
        _dailyWallpaper.value = settings
        repository.saveDailyWallpaper(settings)
    }

    fun setImageStyle(setting: ImageStyleSetting) {
        _imageStyle.value = setting
        repository.saveImageStyle(setting)
    }

    /** Persisting the flag also (de)schedules the reminder worker — see
     *  [BibleRepository.setNotificationEnabled]. */
    fun setNotificationEnabled(enabled: Boolean) {
        _notificationEnabled.value = enabled
        repository.setNotificationEnabled(enabled)
    }

    fun setNotificationTime(hour: Int, minute: Int) {
        _notificationTime.value = NotificationTime(hour, minute)
        repository.setNotificationTime(hour, minute)
    }

    fun setMemorizeReminderEnabled(enabled: Boolean) {
        _memorizeReminderEnabled.value = enabled
        repository.setMemorizeReminderEnabled(enabled)
    }

    fun setMemorizeReminderTime(hour: Int, minute: Int) {
        _memorizeReminderTime.value = NotificationTime(hour, minute)
        repository.setMemorizeReminderTime(hour, minute)
    }

    /** After a passage is added (#464): asks once ever, unless the reminder is already on. Marked
     *  as offered when shown, so "Not now" (or leaving the dialog) never brings it back. */
    private fun maybeOfferMemorizeReminder() {
        if (repository.wasMemorizeReminderOffered()) return
        repository.markMemorizeReminderOffered()
        if (!_memorizeReminderEnabled.value) _showMemorizeReminderOffer.value = true
    }

    fun dismissMemorizeReminderOffer() {
        _showMemorizeReminderOffer.value = false
    }

    fun loadAvailableVersions() {
        viewModelScope.launch {
            _isLoadingVersions.value = true
            _versionsError.value = null
            try {
                // Re-read the ESV's answer here: a status check may have answered while the list loaded (#561).
                _availableVersions.value = repository.withCurrentEsv(repository.getAllVersions())
            } catch (e: Exception) {
                android.util.Log.e("BibleViewModel", "Failed to load available Bible versions", e)
                _versionsError.value = e.message
            } finally {
                _isLoadingVersions.value = false
            }
        }
    }

    /**
     * If already the active version, this is a no-op (no re-fetch, no re-switch) —
     * the caller still gets [onFinished](true), since from the UI's point of view
     * nothing needs to happen but the picker can still be dismissed.
     * If already downloaded, switches immediately.
     * If not, downloads first then switches.
     * [onFinished] fires with true if the version is now selected (either it
     * was already active/downloaded, or the download just succeeded), false on
     * failure — callers can use this to decide whether it's safe to navigate away.
     *
     * Guards against re-entrancy: the UI already disables the row while a
     * download is in flight, but this check is synchronous (set before the
     * coroutine is even launched) so a double-tap that beats recomposition
     * can't start a second overlapping download of the same DB connection.
     */
    fun selectVersion(versionId: String, verse: Int? = null, onFinished: (success: Boolean) -> Unit = {}) {
        if (versionId == _selectedVersion.value.id) {
            if (verse != null) scrollToVerse(verse)
            onFinished(true)
            return
        }
        if (_downloadingVersionId.value != null) return
        _downloadingVersionId.value = versionId
        _downloadInfo.value = null

        viewModelScope.launch {
            if (repository.isVersionDownloaded(versionId)) {
                _downloadingVersionId.value = null
                switchToVersion(versionId, verse ?: 1)
                onFinished(true)
                return@launch
            }
            val success = downloadAndSwitch(versionId)
            onFinished(success)
        }
    }

    /**
     * Re-downloads an already-downloaded version from scratch — the only way to pick
     * up a newer [DownloadedVersionInfo.schemaVersion] (e.g. a version downloaded
     * before footnotes existed). No-ops while any other download is in flight.
     */
    fun redownloadVersion(versionId: String) {
        if (_downloadingVersionId.value != null) return
        _downloadingVersionId.value = versionId
        _downloadProgress.value = 0f
        _downloadError.value = null
        _downloadInfo.value = null

        viewModelScope.launch {
            val result = repository.redownloadVersion(
                translationId = versionId,
                onProgress = { _downloadProgress.value = it }
            )
            _downloadingVersionId.value = null

            result.fold(
                onSuccess = {
                    refreshDownloadedVersions()
                    // Reload so an already-open chapter picks up the newly-fetched footnotes/rich
                    // content/book names/chapter structure.
                    if (_selectedVersion.value.id == versionId) {
                        _bookNames.value = repository.getBookNames(versionId)
                        _chapterStructure.value = repository.getChapterStructure(versionId)
                        requestedChapter().let { loadChapter(it.bookId, it.chapter) }
                    }
                },
                onFailure = { _downloadError.value = downloadErrorText(it) }
            )
        }
    }

    /**
     * Downloads [versionId] without switching to it — the picker's per-row download
     * action, for grabbing a translation ahead of time without leaving whatever is
     * currently being read. No-ops while any other download is in flight, same
     * reentrancy guard as [selectVersion]/[redownloadVersion].
     */
    fun downloadVersion(versionId: String) {
        if (_downloadingVersionId.value != null) return
        _downloadInfo.value = null
        viewModelScope.launch { downloadAndSwitch(versionId, switchAfter = false) }
    }

    /**
     * Permanently removes [versionId]'s downloaded content from local storage (not just
     * the in-memory picker state). Refuses to delete the version currently being read —
     * the picker UI shouldn't even offer the action for the active version, but this is
     * a second guard in case a row goes stale after a switch. No-ops while a download is
     * in flight, same reentrancy guard as [selectVersion]/[redownloadVersion].
     */
    fun deleteVersion(versionId: String) {
        if (versionId == _selectedVersion.value.id) return
        if (_downloadingVersionId.value != null) return
        viewModelScope.launch {
            repository.deleteVersion(versionId)
            refreshDownloadedVersions()
        }
    }

    /** Readies [versionId] for word search in the background, so Search doesn't have to wait
     *  for it the first time (#90). A failure here only means the first search does it instead. */
    private fun prepareSearch(versionId: String) {
        viewModelScope.launch { runCatching { repository.prepareSearch(versionId) } }
    }

    private suspend fun switchToVersion(versionId: String, verse: Int = 1) {
        _selectedVersion.value = SelectedBibleVersion(id = versionId)
        // Before anything that takes time: the old version's results must not outlast it (#646).
        verseSearch.onVersionChange()
        repository.saveSelectedVersion(versionId)
        _bookNames.value = repository.getBookNames(versionId)
        _chapterStructure.value = repository.getChapterStructure(versionId)
        requestedChapter().let { loadChapter(it.bookId, it.chapter, verse) }
        meaningSearch.onVersionChange()
        prepareSearch(versionId)
        // Re-resolve (not re-fetch) so the card matches the newly selected translation
        // right away — the reference is usually already cached for today, so this is just a
        // local chapter lookup, no network call.
        loadVerseOfTheDay()
    }

    private fun refreshDownloadedVersions() {
        viewModelScope.launch {
            _downloadedVersions.value = repository.getDownloadedVersions().associateBy { it.id }
        }
    }

    private suspend fun downloadAndSwitch(versionId: String, switchAfter: Boolean = true): Boolean {
        _downloadingVersionId.value = versionId
        _downloadProgress.value = 0f
        _downloadError.value = null

        val result = repository.downloadVersion(
            translationId = versionId,
            onProgress = { _downloadProgress.value = it }
        )

        _downloadingVersionId.value = null

        return result.fold(
            onSuccess = { summary ->
                if (summary.skippedBookCount > 0) {
                    _downloadInfo.value = UiText.Res(
                        R.string.download_partial_summary,
                        UiText.Plural(R.plurals.download_verse_count, summary.downloadedVerseCount),
                        UiText.Plural(R.plurals.download_chapter_count, summary.downloadedChapterCount)
                    )
                }
                if (switchAfter) switchToVersion(versionId)
                refreshDownloadedVersions()
                // Library items in this translation were showing KJV text until now (#78).
                if (versionId in _libraryMissingVersions.value) loadLibrary()
                true
            },
            onFailure = {
                _downloadError.value = downloadErrorText(it)
                false
            }
        )
    }

    /** Called as the version picker opens: the download banners live here, in the shared
     *  ViewModel, so without this an earlier visit's failure was still shown on the next (#62). */
    fun clearDownloadMessages() {
        _downloadError.value = null
        _downloadInfo.value = null
    }

    /** The mapping lives in DownloadErrors.kt; the raw exception goes to the log, not the screen (#489). */
    private fun downloadErrorText(error: Throwable): UiText {
        android.util.Log.w("BibleViewModel", "Download failed", error)
        return com.application.bibleapp.viewmodel.downloadErrorText(error)
    }
}