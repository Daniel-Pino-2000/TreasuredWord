package com.application.bibleapp.data.repository

import com.application.bibleapp.data.model.RecentPlace
import com.application.bibleapp.data.model.RecentPlaces
import com.application.bibleapp.data.model.chapterCount
import com.application.bibleapp.viewmodel.RecentSearches
import android.content.Context
import android.database.SQLException
import android.util.Log
import com.application.bibleapp.data.local.BibleDatabaseManager
import com.application.bibleapp.data.local.VersionDownloadSummary
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.CachedDailyVerse
import com.application.bibleapp.data.model.DEFAULT_VERSION
import com.application.bibleapp.data.model.DailyVerseRef
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.Footnote
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.MemoryPassage
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.DailyMemoryPick
import com.application.bibleapp.data.model.FirstDayVerses
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.data.model.PracticeDays
import com.application.bibleapp.data.model.dailyDayOf
import com.application.bibleapp.data.model.dailyMarkFor
import com.application.bibleapp.data.model.doneOnAnyDevice
import com.application.bibleapp.data.model.pickDailyMemoryVerse
import com.application.bibleapp.data.model.practiceDayKey
import com.application.bibleapp.data.remote.MemoryProgressDto
import com.application.bibleapp.data.remote.MemoryVerseResponseDto
import com.application.bibleapp.data.model.NetBible
import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.VerseOfTheDay
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.toUI
import com.application.bibleapp.data.remote.BibleRemoteDataSource
import com.application.bibleapp.data.remote.DailyVerseDataSource
import com.application.bibleapp.data.remote.HighlightResponseDto
import com.application.bibleapp.data.remote.HttpClientProvider
import com.application.bibleapp.data.remote.NoteResponseDto
import com.application.bibleapp.data.remote.ReadingProgressResponseDto
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.data.model.YouVersionBibles
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.EsvStorage
import com.application.bibleapp.data.remote.EsvAvailability
import com.application.bibleapp.data.remote.EsvBibleSource
import com.application.bibleapp.data.remote.EsvBusyException
import com.application.bibleapp.data.remote.EsvHtmlParser
import com.application.bibleapp.data.remote.MappedBookName
import com.application.bibleapp.data.remote.MappedChapterInfo
import com.application.bibleapp.data.local.NoContentException
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.data.remote.meansOffline
import com.application.bibleapp.data.remote.offlineOr
import com.application.bibleapp.data.remote.YouVersionBibleSource
import com.application.bibleapp.data.remote.YouVersionBusyException
import com.application.bibleapp.ui.theme.ThemeMode
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.verseimage.DailyWallpaper
import com.application.bibleapp.verseimage.DailyWallpaperSettings
import com.application.bibleapp.verseimage.ImageStyleSetting
import com.application.bibleapp.verseimage.VerseImageFormat
import com.application.bibleapp.verseimage.VerseImageOptions
import com.application.bibleapp.ui.theme.ReadingSettings
import com.application.bibleapp.ui.theme.VerseTextScale
import com.application.bibleapp.utils.NetworkUtils
import com.application.bibleapp.utils.isoTimestampNow
import com.application.bibleapp.utils.missingPassage
import com.application.bibleapp.utils.parseVerseReference
import com.application.bibleapp.utils.passage
import com.application.bibleapp.worker.DailyVerseScheduler
import com.application.bibleapp.worker.LicensedReadAheadScheduler
import com.application.bibleapp.worker.LocalReadingProgress
import com.application.bibleapp.worker.SyncLocalStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException
import java.util.Calendar
import com.application.bibleapp.widget.DailyVerseWidgetUpdates
import com.application.bibleapp.widget.MemorizeWidgetUpdates
import com.application.bibleapp.widget.WidgetColors

/**
 * Year + day-of-year, in local time — stamped on the cached daily-verse row and compared with
 * today's when it's read, so a row from a previous day is never shown as today's verse (#183).
 * The background job can't be relied on to replace it: battery restrictions can delay or skip it.
 */
internal fun dailyVerseDateKey(now: Calendar = Calendar.getInstance()): String =
    "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}"

/** Yesterday's [dailyVerseDateKey], to compare a newly fetched verse with yesterday's (#298). */
internal fun previousDailyVerseDateKey(now: Calendar = Calendar.getInstance()): String =
    dailyVerseDateKey((now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) })

/** [cached]'s reference if it was fetched for [todayKey], else null. */
internal fun CachedDailyVerse?.refFor(todayKey: String): DailyVerseRef? =
    this?.takeIf { it.dateKey == todayKey }?.ref

/**
 * The verse to keep as today's once OurManna returned [fetched] (#298). OurManna changes its verse
 * on its own clock, not the phone's, so a fetch made before its switchover returns the verse it
 * was already serving yesterday. When yesterday's fetch came after the switchover (the job was
 * delayed, or the app was opened late in the day) and today's comes before it, that is the same
 * verse two days running. Then today gets the [curated] verse (never yesterday's), for the whole
 * day: waiting for OurManna's switchover instead would change the verse in the middle of the day,
 * and every following day too for phones ahead of OurManna's clock.
 */
internal fun verseToKeepForToday(
    fetched: DailyVerseRef,
    yesterdays: DailyVerseRef?,
    curated: (avoid: DailyVerseRef?) -> DailyVerseRef
): DailyVerseRef = if (fetched == yesterdays) curated(yesterdays) else fetched

/**
 * Today's daily verse: [cached] if it's from [todayKey], else a fresh [refresh]; if that fails
 * (offline, OurManna down), the [curated] verse — which changes daily too — rather than an old
 * cached one (#183). Pure apart from the two lambdas, so the date check is unit tested.
 */
internal suspend fun pickDailyVerse(
    cached: CachedDailyVerse?,
    todayKey: String,
    refresh: suspend () -> DailyVerseRef,
    curated: () -> DailyVerseRef
): DailyVerseRef {
    cached.refFor(todayKey)?.let { return it }
    return try {
        refresh()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        curated()
    }
}

/** The last book/chapter/verse the user had open, restored on app launch. */
/** Why a YouVersion chapter (#366) isn't on screen: no connection, too many requests, or anything else. */
enum class ChapterProblem { OFFLINE, BUSY, UNAVAILABLE }

data class ChapterLoad(val verses: List<VerseUI>, val problem: ChapterProblem? = null)

data class ReadingPosition(val bookId: Int, val chapter: Int, val verse: Int)

/** The user's chosen local wall-clock time for the daily verse reminder. */
data class NotificationTime(val hour: Int, val minute: Int)

/**
 * On-disk cache of [BibleRepository.getAllVersions]'s result — a wrapper so the JSON file has a
 * stable top-level shape. [format] marks what the entries carry: files written before it existed
 * read as 1 and lack licenses (#98), so they're re-fetched instead of trusted for a day.
 */
@Serializable
private data class CachedTranslations(val translations: List<BibleTranslation>, val format: Int = 1)

/**
 * Sits between [BibleViewModel][com.application.bibleapp.viewmodel.BibleViewModel] and
 * the two data sources it coordinates: [remote] (the [BibleRemoteDataSource]
 * interface, currently backed by the helloao API client) for the translation
 * catalog and downloads, and [BibleDatabaseManager] for everything already on
 * disk. The ViewModel never talks to either directly — this is the one place
 * that decides *where* a piece of data comes from, so swapping the remote
 * source (or adding a cache layer) later only touches this class.
 */
class BibleRepository(
    private val context: Context,
    private val remote: BibleRemoteDataSource,
    private val daily: DailyVerseDataSource,
    private val youVersion: YouVersionBibleSource = YouVersionBibleSource(),
    private val esv: EsvBibleSource = EsvBibleSource(EsvAvailability.from(context))
) : SyncLocalStore {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /** [versionId]'s [bookId] [chapter], fetched first if it's a YouVersion chapter not read yet
     *  (#366); empty when that isn't possible right now, as for a version that isn't on the device. */
    suspend fun getChapter(bookId: Int, chapter: Int, versionId: String): List<VerseUI> =
        loadChapter(bookId, chapter, versionId).verses

    /** Like [getChapter], plus why a YouVersion chapter couldn't be fetched, for the reader to say. */
    suspend fun loadChapter(bookId: Int, chapter: Int, versionId: String): ChapterLoad =
        withContext(Dispatchers.IO) {
            if (EsvBible.isEsv(versionId)) return@withContext loadEsvChapter(bookId, chapter)
            val problem = if (YouVersionBibles.isYouVersion(versionId)) fetchYouVersionChapterIfMissing(bookId, chapter, versionId) else null
            ChapterLoad(
                verses = BibleDatabaseManager.getVersesByChapter(context, bookId, chapter, versionId).map { it.toUI() },
                problem = problem
            )
        }

    /** Fetches and saves one chapter of a YouVersion version unless it's already saved (#366). */
    private suspend fun fetchYouVersionChapterIfMissing(bookId: Int, chapter: Int, versionId: String): ChapterProblem? {
        if (!BibleDatabaseManager.isVersionDownloaded(context, versionId)) return null // not added on this device
        if (BibleDatabaseManager.hasChapter(context, versionId, bookId, chapter)) return null
        val bible = YouVersionBibles.find(versionId) ?: return ChapterProblem.UNAVAILABLE
        if (!NetworkUtils.isOnline(context)) return ChapterProblem.OFFLINE
        return try {
            val parsed = youVersion.fetchChapter(bible.yvId, bookId, chapter)
            BibleDatabaseManager.saveChapter(context, versionId, bookId, chapter, parsed.verses, parsed.footnotes)
            if (parsed.verses.isEmpty()) ChapterProblem.UNAVAILABLE else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: YouVersionBusyException) {
            LicensedReadAheadScheduler.noteBusy(context, e.retryAfterSeconds) // the read-ahead waits too (#384)
            ChapterProblem.BUSY
        } catch (e: Exception) {
            Log.w("BibleRepository", "YouVersion chapter $versionId $bookId:$chapter failed: ${e.message}")
            chapterProblemFor(e)
        }
    }

    /** Why a chapter's request failed: offline only when the connection did (#586). */
    private fun chapterProblemFor(e: Exception): ChapterProblem =
        if (meansOffline(e, NetworkUtils.connection(context))) ChapterProblem.OFFLINE else ChapterProblem.UNAVAILABLE

    /**
     * ESV chapters (#377) too big to keep on the phone (more than half of their book, [EsvStorage]),
     * held in memory only, the last few read, while the app runs.
     */
    private val unsavedEsvChapters = object : LinkedHashMap<Pair<Int, Int>, EsvHtmlParser.Chapter>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Int, Int>, EsvHtmlParser.Chapter>?) =
            size > UNSAVED_ESV_CHAPTERS
    }

    /** Serializes ESV saves, so two chapters fetched at once (search) can't both pass the limit. */
    private val esvSaveLock = Any()

    /**
     * One ESV chapter (#377): saved, held in memory, or fetched from Crossway through our server. A fetched chapter is
     * saved when it may be ([EsvStorage.canStore]), dropping the oldest saved ones beyond the limit;
     * otherwise it's only held in memory. There's no read-ahead: the key's 5,000 queries a day are
     * shared by every reader, and the phone may keep only 500 verses.
     */
    private suspend fun loadEsvChapter(bookId: Int, chapter: Int): ChapterLoad {
        val versionId = EsvBible.ID
        if (!BibleDatabaseManager.isVersionDownloaded(context, versionId)) return ChapterLoad(emptyList())
        if (BibleDatabaseManager.hasChapter(context, versionId, bookId, chapter)) return savedChapterLoad(bookId, chapter, versionId)
        synchronized(unsavedEsvChapters) { unsavedEsvChapters[bookId to chapter] }?.let { return ChapterLoad(it.toVerseUI(bookId, chapter)) }
        if (!esv.isAvailable) return ChapterLoad(emptyList(), ChapterProblem.UNAVAILABLE)
        if (!NetworkUtils.isOnline(context)) return ChapterLoad(emptyList(), ChapterProblem.OFFLINE)
        val parsed = try {
            esv.fetchChapter(bookId, chapter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: EsvBusyException) {
            return ChapterLoad(emptyList(), ChapterProblem.BUSY)
        } catch (e: Exception) {
            Log.w("BibleRepository", "ESV chapter $bookId:$chapter failed: ${e.message}")
            return ChapterLoad(emptyList(), chapterProblemFor(e))
        }
        if (parsed.verses.isEmpty()) return ChapterLoad(emptyList(), ChapterProblem.UNAVAILABLE)

        // The structure came from the KJV's; the chapter itself says how many verses it has.
        val verseCount = parsed.verses.maxOf { it.number }
        val structure = BibleDatabaseManager.getChapterStructure(context, versionId)
        if (structure[bookId]?.get(chapter) != verseCount) {
            BibleDatabaseManager.updateChapterVerseCount(context, versionId, bookId, chapter, verseCount)
        }
        val bookVerses = { id: Int ->
            val chapters = structure[id].orEmpty()
            if (id == bookId) chapters.values.sum() - (chapters[chapter] ?: 0) + verseCount else chapters.values.sum()
        }
        if (!EsvStorage.canStore(parsed.verses.size, bookVerses(bookId))) {
            synchronized(unsavedEsvChapters) { unsavedEsvChapters[bookId to chapter] = parsed }
            return ChapterLoad(parsed.toVerseUI(bookId, chapter))
        }
        synchronized(esvSaveLock) {
            BibleDatabaseManager.saveChapterWithinLimit(context, versionId, bookId, chapter, parsed.verses, parsed.footnotes, bookVerses)
        }
        return savedChapterLoad(bookId, chapter, versionId)
    }

    private fun savedChapterLoad(bookId: Int, chapter: Int, versionId: String) =
        ChapterLoad(BibleDatabaseManager.getVersesByChapter(context, bookId, chapter, versionId).map { it.toUI() })

    private fun EsvHtmlParser.Chapter.toVerseUI(bookId: Int, chapter: Int): List<VerseUI> = verses.map {
        VerseUI(id = null, text = it.plainText, bookId = bookId, chapter = chapter, verse = it.number, richContent = it.richContent)
    }

    /** The reader opened [bookId] [chapter] of [versionId]: if it's a licensed version added here
     *  and the phone is online, read the next chapters ahead in the background (#384). */
    fun readAheadFrom(versionId: String, bookId: Int, chapter: Int) {
        if (!YouVersionBibles.isYouVersion(versionId) || !youVersion.isConfigured) return
        if (!NetworkUtils.isOnline(context)) return
        LicensedReadAheadScheduler.start(context, versionId, bookId, chapter)
    }

    /** Whether [versionId] is a licensed version still added on this device, to read ahead (#384). */
    fun canReadAhead(versionId: String): Boolean =
        youVersion.isConfigured && YouVersionBibles.find(versionId) != null &&
            !YouVersionBibles.isWithdrawn(versionId) && BibleDatabaseManager.isVersionDownloaded(context, versionId)

    fun hasSavedChapter(versionId: String, bookId: Int, chapter: Int): Boolean =
        BibleDatabaseManager.hasChapter(context, versionId, bookId, chapter)

    /** Fetches and saves one licensed chapter for the read-ahead (#384); throws what the API threw. */
    suspend fun fetchAndSaveLicensedChapter(versionId: String, bookId: Int, chapter: Int) {
        val bible = YouVersionBibles.find(versionId) ?: return
        val parsed = youVersion.fetchChapter(bible.yvId, bookId, chapter)
        withContext(Dispatchers.IO) {
            BibleDatabaseManager.saveChapter(context, versionId, bookId, chapter, parsed.verses, parsed.footnotes)
        }
    }

    suspend fun getFootnotes(bookId: Int, chapter: Int, versionId: String): List<Footnote> =
        withContext(Dispatchers.IO) {
            if (EsvBible.isEsv(versionId)) {
                synchronized(unsavedEsvChapters) { unsavedEsvChapters[bookId to chapter] }?.let { return@withContext it.footnotes }
            }
            BibleDatabaseManager.getFootnotesForChapter(context, bookId, chapter, versionId)
        }

    /** Fills in anything [versionId] still needs for word search (#90); see BibleDatabaseManager.prepareSearch. */
    suspend fun prepareSearch(versionId: String) = BibleDatabaseManager.prepareSearch(context, versionId)

    /** Whether a word search for [query] finds anything in [versionId] (#88). */
    suspend fun hasSearchMatch(query: String, versionId: String): Boolean =
        BibleDatabaseManager.hasSearchMatch(context, query, versionId)

    /** A reference ("John 3:16", "Jn 3", the version's own book name) finds that passage, or says why
     *  this version doesn't have it (#649); anything else is a word search (#59). A licensed
     *  version's chapter is fetched for a reference if it isn't saved, and its word search goes
     *  through YouVersion ([LicensedWordSearch], #382), or the ESV's through Crossway ([EsvWordSearch], #377). */
    suspend fun searchVerses(query: String, versionId: String): WordSearchPage =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext WordSearchPage(emptyList())
            val reference = parseVerseReference(query, BibleDatabaseManager.getBookNames(context, versionId))
            val structure = if (reference != null) getChapterStructure(versionId) else emptyMap()
            // A chapter the version is known not to have is never asked for: a licensed one's would be a request.
            val chapter = reference
                ?.takeUnless { ref -> structure[ref.bookId]?.let { ref.chapter !in it } == true }
                ?.let { ref -> loadChapter(ref.bookId, ref.chapter, versionId).verses }
                .orEmpty()
            val passage = reference?.let { chapter.passage(it) }
            if (reference != null && passage.isNullOrEmpty()) {
                missingPassage(reference, chapter, structure.chapterCount(reference.bookId))
                    ?.let { return@withContext WordSearchPage(emptyList(), missingPassage = it) }
            }
            when {
                !passage.isNullOrEmpty() -> WordSearchPage(passage)
                EsvBible.isEsv(versionId) && esv.isAvailable -> esvWordSearch().search(query)
                YouVersionBibles.find(versionId) != null && youVersion.isConfigured -> licensedWordSearch(versionId).search(query)
                else -> WordSearchPage(BibleDatabaseManager.searchVerses(query, versionId))
            }.let { if (passage.isNullOrEmpty()) it.markPhrases(query) else it }
        }

    /** A licensed version whose word search goes online: through YouVersion (#382) or Crossway (#377). */
    fun isSearchedOnline(versionId: String): Boolean =
        (YouVersionBibles.find(versionId) != null && youVersion.isConfigured) || (EsvBible.isEsv(versionId) && esv.isAvailable)

    private fun esvWordSearch() = EsvWordSearch(
        searchPage = esv::search,
        searchSaved = { query -> BibleDatabaseManager.searchVerses(query, EsvBible.ID, limit = LicensedWordSearch.MAX_RESULTS) },
        isOnline = { NetworkUtils.isOnline(context) }
    )

    private fun licensedWordSearch(versionId: String): LicensedWordSearch {
        val bible = requireNotNull(YouVersionBibles.find(versionId))
        return LicensedWordSearch(
            searchPage = { query, pageToken -> youVersion.searchVerses(bible.yvId, query, pageToken) },
            loadChapter = { bookId, chapter -> loadChapter(bookId, chapter, versionId) },
            searchSaved = { query -> BibleDatabaseManager.searchVerses(query, versionId, limit = LicensedWordSearch.MAX_RESULTS) },
            isFullySaved = {
                LicensedWordSearch.isFullySaved(
                    getChapterStructure(versionId),
                    withContext(Dispatchers.IO) { BibleDatabaseManager.savedChapters(context, versionId) }
                        .mapTo(mutableSetOf()) { it.bookId to it.chapter }
                )
            },
            isOnline = { NetworkUtils.isOnline(context) }
        )
    }

    // ---- Highlights & Notes (local-first; see data/local/BibleDatabaseManager.kt) ----

    suspend fun getHighlightsForChapter(bookId: Int, chapter: Int): List<Highlight> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getHighlightsForChapter(context, bookId, chapter) }

    suspend fun getAllActiveHighlights(): List<Highlight> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getAllActiveHighlights(context) }

    suspend fun createHighlight(versionId: String, verses: List<VerseLocationDto>, color: Int): Highlight =
        withContext(Dispatchers.IO) { BibleDatabaseManager.insertHighlight(context, versionId, verses, color) }

    suspend fun recolorHighlight(localId: Long, color: Int) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.recolorHighlight(context, localId, color) }

    suspend fun deleteHighlight(localId: Long) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.softDeleteHighlight(context, localId) }

    suspend fun restoreHighlight(highlight: Highlight) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.restoreHighlight(context, highlight) }

    suspend fun getNotesForChapter(bookId: Int, chapter: Int): List<Note> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getNotesForChapter(context, bookId, chapter) }

    suspend fun getAllActiveNotes(): List<Note> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getAllActiveNotes(context) }

    suspend fun getNoteById(localId: Long): Note? =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getNoteById(context, localId) }

    suspend fun createNote(versionId: String, verses: List<VerseLocationDto>, text: String): Note =
        withContext(Dispatchers.IO) { BibleDatabaseManager.insertNote(context, versionId, verses, text) }

    suspend fun updateNote(localId: Long, verses: List<VerseLocationDto>, text: String) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.updateNote(context, localId, verses, text) }

    suspend fun deleteNote(localId: Long) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.softDeleteNote(context, localId) }

    suspend fun restoreNote(note: Note) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.restoreNote(context, note) }

    // ---- Sync support (Phase E) — see worker/SyncEngine.kt ----

    override suspend fun getPendingHighlights(): List<Highlight> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getPendingHighlights(context) }

    override suspend fun markHighlightPushed(pushed: Highlight, remoteId: String, createdAt: String, updatedAt: String): Boolean =
        withContext(Dispatchers.IO) {
            BibleDatabaseManager.markHighlightPushed(context, pushed.localId, pushed.updatedAt, remoteId, createdAt, updatedAt)
        }

    override suspend fun purgeHighlight(pushed: Highlight) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.purgeHighlight(context, pushed.localId, pushed.updatedAt) }

    override suspend fun detachHighlight(pushed: Highlight) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.detachHighlight(context, pushed.localId) }

    override suspend fun deleteHighlightByRemoteId(remoteId: String): Boolean =
        withContext(Dispatchers.IO) { BibleDatabaseManager.deleteHighlightByRemoteId(context, remoteId) }

    override suspend fun upsertHighlightFromServer(dto: HighlightResponseDto): Boolean = withContext(Dispatchers.IO) {
        BibleDatabaseManager.upsertHighlightFromServer(context, dto.id, dto.versionId, dto.verses, dto.color, dto.createdAt, dto.updatedAt)
    }

    override suspend fun getPendingNotes(): List<Note> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getPendingNotes(context) }

    override suspend fun markNotePushed(pushed: Note, remoteId: String, createdAt: String, updatedAt: String): Boolean =
        withContext(Dispatchers.IO) {
            BibleDatabaseManager.markNotePushed(context, pushed.localId, pushed.updatedAt, remoteId, createdAt, updatedAt)
        }

    override suspend fun purgeNote(pushed: Note) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.purgeNote(context, pushed.localId, pushed.updatedAt) }

    override suspend fun detachNote(pushed: Note) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.detachNote(context, pushed.localId) }

    override suspend fun deleteNoteByRemoteId(remoteId: String): Boolean =
        withContext(Dispatchers.IO) { BibleDatabaseManager.deleteNoteByRemoteId(context, remoteId) }

    override suspend fun upsertNoteFromServer(dto: NoteResponseDto): Boolean = withContext(Dispatchers.IO) {
        BibleDatabaseManager.upsertNoteFromServer(context, dto.id, dto.versionId, dto.verses, dto.text, dto.createdAt, dto.updatedAt)
    }

    // ---- The Memorize list (#362) ----

    suspend fun getAllActiveMemoryVerses(): List<MemoryVerse> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getAllActiveMemoryVerses(context) }

    suspend fun findActiveMemoryVerse(passage: MemoryPassage): MemoryVerse? =
        withContext(Dispatchers.IO) { BibleDatabaseManager.findActiveMemoryVerse(context, passage) }

    // Each change to the list redraws the memorize widget (#364), so a removed passage is
    // replaced at once and the first one added fills an empty widget.
    suspend fun addMemoryVerse(versionId: String, passage: MemoryPassage): MemoryVerse =
        withContext(Dispatchers.IO) { BibleDatabaseManager.insertMemoryVerse(context, versionId, passage) }
            .also { MemorizeWidgetUpdates.refreshNow(context) }

    // The widget's status chip follows the schedule (#463): "Due today" turns to the next review.
    suspend fun updateMemoryProgress(localId: Long, progress: MemoryProgressDto) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.updateMemoryProgress(context, localId, progress) }
            .also { MemorizeWidgetUpdates.refreshNow(context) }

    suspend fun deleteMemoryVerse(localId: Long) {
        withContext(Dispatchers.IO) { BibleDatabaseManager.softDeleteMemoryVerse(context, localId) }
        MemorizeWidgetUpdates.refreshNow(context)
    }

    suspend fun restoreMemoryVerse(verse: MemoryVerse) {
        withContext(Dispatchers.IO) { BibleDatabaseManager.restoreMemoryVerse(context, verse) }
        MemorizeWidgetUpdates.refreshNow(context)
    }

    override suspend fun getPendingMemoryVerses(): List<MemoryVerse> =
        withContext(Dispatchers.IO) { BibleDatabaseManager.getPendingMemoryVerses(context) }

    override suspend fun markMemoryVersePushed(pushed: MemoryVerse, dto: MemoryVerseResponseDto): Boolean =
        withContext(Dispatchers.IO) { BibleDatabaseManager.markMemoryVersePushed(context, pushed.localId, pushed.updatedAt, dto) }

    override suspend fun purgeMemoryVerse(pushed: MemoryVerse) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.purgeMemoryVerse(context, pushed.localId, pushed.updatedAt) }

    override suspend fun detachMemoryVerse(pushed: MemoryVerse) =
        withContext(Dispatchers.IO) { BibleDatabaseManager.detachMemoryVerse(context, pushed.localId) }

    override suspend fun deleteMemoryVerseByRemoteId(remoteId: String): Boolean =
        withContext(Dispatchers.IO) { BibleDatabaseManager.deleteMemoryVerseByRemoteId(context, remoteId) }
            .also { if (it) MemorizeWidgetUpdates.refreshNow(context) }

    override suspend fun upsertMemoryVerseFromServer(dto: MemoryVerseResponseDto): Boolean =
        withContext(Dispatchers.IO) { BibleDatabaseManager.upsertMemoryVerseFromServer(context, dto) }
            .also { if (it) MemorizeWidgetUpdates.refreshNow(context) }

    /** Highlights, notes and Memorize passages that haven't reached the server yet (#81). */
    suspend fun countPendingChanges(): Int =
        withContext(Dispatchers.IO) { BibleDatabaseManager.countPendingChanges(context) }

    /** Where the next pull starts — passed as the server's `updatedSince` query param so a sync
     *  pass only asks for what changed since then (and gets tombstones for anything deleted
     *  elsewhere in the meantime). From the server's clock (#84). Null before the first sync. */
    override fun loadHighlightsSyncWatermark(): String? = prefs.getString(KEY_HIGHLIGHTS_SYNC_WATERMARK, null)
    override fun saveHighlightsSyncWatermark(iso: String) {
        prefs.edit().putString(KEY_HIGHLIGHTS_SYNC_WATERMARK, iso).apply()
    }

    override fun loadNotesSyncWatermark(): String? = prefs.getString(KEY_NOTES_SYNC_WATERMARK, null)
    override fun saveNotesSyncWatermark(iso: String) {
        prefs.edit().putString(KEY_NOTES_SYNC_WATERMARK, iso).apply()
    }

    override fun loadMemoryVersesSyncWatermark(): String? = prefs.getString(KEY_MEMORY_VERSES_SYNC_WATERMARK, null)
    override fun saveMemoryVersesSyncWatermark(iso: String) {
        prefs.edit().putString(KEY_MEMORY_VERSES_SYNC_WATERMARK, iso).apply()
    }

    /**
     * Today's daily verse. Usually a plain read of the reference
     * [DailyVerseFetchWorker][com.application.bibleapp.worker.DailyVerseFetchWorker] cached; when
     * that's missing or from a previous day (the job didn't run — battery restrictions, #183), it
     * fetches today's with [refreshDailyVerse], and offline falls back to [VerseOfTheDay.forToday].
     * Never throws, except on cancellation.
     */
    suspend fun getDailyVerse(): DailyVerseRef = withContext(Dispatchers.IO) {
        pickDailyVerse(
            cached = BibleDatabaseManager.getCachedDailyVerse(context),
            todayKey = dailyVerseDateKey(),
            refresh = { refreshDailyVerse() },
            curated = { curatedDailyVerse() }
        )
    }

    /** Today's curated verse, never the one cached for yesterday (#298) — the offline fallback. */
    fun curatedDailyVerse(): DailyVerseRef = VerseOfTheDay.forToday(
        avoid = BibleDatabaseManager.getCachedDailyVerse(context).refFor(previousDailyVerseDateKey())
    )

    /** The cached daily-verse reference if it's today's, else null — a plain read, no network. */
    suspend fun getTodaysCachedDailyVerse(): DailyVerseRef? = withContext(Dispatchers.IO) {
        BibleDatabaseManager.getCachedDailyVerse(context).refFor(dailyVerseDateKey())
    }

    /**
     * Fetches today's verse from [daily] and caches it — what the daily background worker calls to
     * replace the previous day's verse. Once today has a cached verse it's kept, with no network
     * call (#298): a second fetch later in the day could land after OurManna's switchover and
     * change the verse mid-day. A fetched verse that is yesterday's again is replaced by the
     * curated one ([verseToKeepForToday]). Skips the network call entirely when there's no
     * connectivity rather than waiting on a request that's bound to time out.
     */
    suspend fun refreshDailyVerse(): DailyVerseRef = withContext(Dispatchers.IO) {
        val todayKey = dailyVerseDateKey()
        val cached = BibleDatabaseManager.getCachedDailyVerse(context)
        cached.refFor(todayKey)?.let { return@withContext it }
        if (!NetworkUtils.isOnline(context)) {
            throw IOException("No internet connection — skipping daily verse fetch")
        }
        val kept = verseToKeepForToday(
            fetched = daily.getDailyVerse(),
            yesterdays = cached.refFor(previousDailyVerseDateKey())
        ) { avoid -> VerseOfTheDay.forToday(avoid) }
        BibleDatabaseManager.saveCachedDailyVerse(context, todayKey, kept)
        DailyVerseWidgetUpdates.refreshNow(context) // the widget shows the cached verse (#245)
        kept
    }

    fun isNotificationEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFICATION_ENABLED, false)

    fun loadNotificationTime(): NotificationTime = NotificationTime(
        hour = prefs.getInt(KEY_NOTIFICATION_HOUR, DEFAULT_NOTIFICATION_HOUR),
        minute = prefs.getInt(KEY_NOTIFICATION_MINUTE, DEFAULT_NOTIFICATION_MINUTE)
    )

    /** Persists the toggle and (de)schedules the reminder worker in the same place — the
     *  ViewModel/UI never has to remember to do both. */
    fun setNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATION_ENABLED, enabled).apply()
        if (enabled) {
            val time = loadNotificationTime()
            DailyVerseScheduler.scheduleNotification(context, time.hour, time.minute)
        } else {
            DailyVerseScheduler.cancelNotification(context)
        }
    }

    /** No-ops on the schedule if the reminder is currently off — it'll pick up the new time
     *  whenever it's next turned on. */
    fun setNotificationTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_NOTIFICATION_HOUR, hour)
            .putInt(KEY_NOTIFICATION_MINUTE, minute)
            .apply()
        if (isNotificationEnabled()) {
            DailyVerseScheduler.scheduleNotification(context, hour, minute)
        }
    }

    /** The Memorize reminder (#464): off by default, 7 pm, away from the morning's daily verse. */
    fun isMemorizeReminderEnabled(): Boolean = prefs.getBoolean(KEY_MEMORIZE_REMINDER_ENABLED, false)

    fun loadMemorizeReminderTime(): NotificationTime = NotificationTime(
        hour = prefs.getInt(KEY_MEMORIZE_REMINDER_HOUR, DEFAULT_MEMORIZE_REMINDER_HOUR),
        minute = prefs.getInt(KEY_MEMORIZE_REMINDER_MINUTE, 0)
    )

    /** Persists the toggle and (de)schedules the job, as [setNotificationEnabled] does. */
    fun setMemorizeReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MEMORIZE_REMINDER_ENABLED, enabled).apply()
        if (enabled) {
            val time = loadMemorizeReminderTime()
            DailyVerseScheduler.scheduleMemorizeReminder(context, time.hour, time.minute)
        } else {
            DailyVerseScheduler.cancelMemorizeReminder(context)
        }
    }

    fun setMemorizeReminderTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_MEMORIZE_REMINDER_HOUR, hour)
            .putInt(KEY_MEMORIZE_REMINDER_MINUTE, minute)
            .apply()
        if (isMemorizeReminderEnabled()) DailyVerseScheduler.scheduleMemorizeReminder(context, hour, minute)
    }

    /** Whether the one-time "Get a reminder when a verse is due?" was shown (#464), answered or not. */
    fun wasMemorizeReminderOffered(): Boolean = prefs.getBoolean(KEY_MEMORIZE_REMINDER_OFFERED, false)

    fun markMemorizeReminderOffered() {
        prefs.edit().putBoolean(KEY_MEMORIZE_REMINDER_OFFERED, true).apply()
    }

    /**
     * The translation catalog, restricted to standard 66-book Bibles. The helloao API's
     * catalog also lists NT-only, OT-only, and single-book portions (roughly 1,000 of the
     * ~1,250 entries) — this app's reading/navigation model assumes the full 1-66 canon,
     * so anything short of it is filtered out here rather than surfaced as a pickable,
     * partially-broken version. So are the few that list 66 books but lack most chapters (#548);
     * a copy already downloaded still opens, since downloads don't come from this list.
     *
     * The catalog response is ~850KB and barely changes day to day, so a fresh copy is
     * only fetched once per [TRANSLATIONS_CACHE_TTL_MS] — every other call (e.g. a cold
     * app start shortly after the last one) reads the filtered list straight back off
     * disk instead of re-downloading the whole thing. A corrupt/unreadable cache file is
     * treated the same as a missing one (re-fetched, then overwritten) rather than
     * failing the whole call.
     */
    suspend fun getAllVersions(): List<BibleTranslation> = withContext(Dispatchers.IO) {
        val versions = readCachedVersions() ?: remote.getAvailableTranslations()
            .filter { it.isCompleteCanon }
            .also { writeCachedVersions(it) }
        saveMissingCredits(versions)
        // Here rather than when the catalog is read, so a list cached before #617 says "NET" too.
        versions.map { it.copy(displayName = NetBible.labelFor(it.id, it.displayName)) } + licensedTranslations()
    }

    /**
     * The licensed Bibles: the ESV (#377), offered only once our server says it can serve it, and
     * YouVersion's (#366), only when the build has its key. Asks the server again now and then,
     * in the background, so the ESV appears without an app update once its key is set there.
     */
    /** Whether the ESV is offered, as it changes (#561): a status check that answers after the
     *  version list was built adds the ESV to it, or takes it away ([withCurrentEsv]). */
    val esvAvailable: StateFlow<Boolean> get() = esv.availableFlow

    /** [versions] with the ESV as [esvAvailable] says now, for a list built before it changed (#561). */
    fun withCurrentEsv(versions: List<BibleTranslation>): List<BibleTranslation> =
        withEsv(versions, esv.isAvailable)

    private fun licensedTranslations(): List<BibleTranslation> {
        esv.refreshAvailabilityIfStale()
        return (if (esv.isAvailable) listOf(EsvBible.toTranslation()) else emptyList()) +
            (if (youVersion.isConfigured) YouVersionBibles.all.map { it.toTranslation() } else emptyList())
    }

    /** Copies catalog titles and licenses onto downloads that lack them, so their credit works offline (#98). */
    private fun saveMissingCredits(versions: List<BibleTranslation>) {
        val incomplete = BibleDatabaseManager.getDownloadedVersions(context)
            .filter { it.fullName.isBlank() || it.license == null }
            .mapTo(HashSet()) { it.id }
        if (incomplete.isEmpty()) return
        BibleDatabaseManager.saveMissingCredits(context, versions.filter { it.id in incomplete })
    }

    private fun readCachedVersions(): List<BibleTranslation>? {
        val file = translationsCacheFile
        if (!file.exists()) return null
        val age = System.currentTimeMillis() - file.lastModified()
        if (age !in 0..TRANSLATIONS_CACHE_TTL_MS) return null // also covers a clock rollback (negative age)

        return try {
            HttpClientProvider.json.decodeFromString(CachedTranslations.serializer(), file.readText())
                .takeIf { it.format >= TRANSLATIONS_CACHE_FORMAT }
                ?.translations
        } catch (e: SerializationException) {
            Log.w("BibleRepository", "Translations cache unreadable, will re-fetch: ${e.message}")
            null
        } catch (e: IOException) {
            Log.w("BibleRepository", "Translations cache unreadable, will re-fetch: ${e.message}")
            null
        }
    }

    private fun writeCachedVersions(versions: List<BibleTranslation>) {
        try {
            val json = HttpClientProvider.json.encodeToString(CachedTranslations.serializer(), CachedTranslations(versions, TRANSLATIONS_CACHE_FORMAT))
            translationsCacheFile.writeText(json)
        } catch (e: IOException) {
            Log.w("BibleRepository", "Failed to write translations cache: ${e.message}")
        }
    }

    private val translationsCacheFile: File
        get() = File(context.applicationContext.filesDir, "translations_cache.json")

    // BibleDatabaseManager.isVersionDownloaded runs a blocking SQLite query; keep it off
    // whatever dispatcher the caller happens to be on (viewModelScope defaults to Main).
    suspend fun isVersionDownloaded(versionId: String): Boolean = withContext(Dispatchers.IO) {
        BibleDatabaseManager.isVersionDownloaded(context, versionId)
    }

    /** Deletes saved YouVersion versions the app no longer offers (#381): see [YouVersionBibles.isWithdrawn]. */
    suspend fun removeWithdrawnVersions() = withContext(Dispatchers.IO) {
        BibleDatabaseManager.getDownloadedVersions(context)
            .filter { YouVersionBibles.isWithdrawn(it.id) }
            .forEach {
                LicensedReadAheadScheduler.cancelFor(context, it.id)
                BibleDatabaseManager.deleteDownloadedVersion(context, it.id)
            }
        // Even one removed by hand before it was withdrawn may still be quoted in a conversation (#383).
        BibleDatabaseManager.forgetWithdrawnPassageText(context, YouVersionBibles::isWithdrawn)
    }

    /** All locally downloaded versions, keyed for the picker to badge without a query per row. */
    suspend fun getDownloadedVersions(): List<DownloadedVersionInfo> = withContext(Dispatchers.IO) {
        BibleDatabaseManager.getDownloadedVersions(context)
    }

    /**
     * Book names in [versionId]'s own language, keyed by book_id. Empty for "kjv" and for
     * any version downloaded before book names were captured — callers should fall back to
     * [com.application.bibleapp.data.model.BibleBooks]' English names in that case.
     */
    suspend fun getBookNames(versionId: String): Map<Int, String> = withContext(Dispatchers.IO) {
        BibleDatabaseManager.getBookNames(context, versionId)
    }

    /**
     * Chapter/verse structure for [versionId] — bookId -> (chapter -> verseCount).
     * Empty for "kjv" and for any version downloaded before this was captured, in
     * which case callers should fall back to
     * [com.application.bibleapp.data.model.BibleBooks]' hardcoded (KJV-based) structure.
     */
    suspend fun getChapterStructure(versionId: String): Map<Int, Map<Int, Int>> = withContext(Dispatchers.IO) {
        BibleDatabaseManager.getChapterStructure(context, versionId)
    }

    /** Downloads [translationId] (a single bulk request under the hood) and persists it to the local DB. */
    suspend fun downloadVersion(
        translationId: String,
        onProgress: (Float) -> Unit = {}
    ): Result<VersionDownloadSummary> = fetchVersion(translationId, replaceSaved = false, onProgress)

    private suspend fun fetchVersion(
        translationId: String,
        replaceSaved: Boolean,
        onProgress: (Float) -> Unit
    ): Result<VersionDownloadSummary> =
        if (YouVersionBibles.isYouVersion(translationId)) {
            addYouVersion(translationId, replaceSaved, onProgress)
        } else if (EsvBible.isEsv(translationId)) {
            addEsv(replaceSaved, onProgress)
        } else {
            BibleDatabaseManager.downloadAndSaveVersion(
                context = context,
                translationId = translationId,
                remote = remote,
                replaceSaved = replaceSaved,
                onProgress = onProgress
            )
        }

    /**
     * "Downloading" a YouVersion version (#366) only saves its book names, verse counts and credit:
     * its chapters are fetched as they're read (see [loadChapter]), never all at once.
     */
    private suspend fun addYouVersion(versionId: String, replaceSaved: Boolean, onProgress: (Float) -> Unit): Result<VersionDownloadSummary> =
        withContext(Dispatchers.IO) {
            val bible = YouVersionBibles.find(versionId)
                ?: return@withContext Result.failure(NoContentException())
            if (!NetworkUtils.isOnline(context)) return@withContext Result.failure(NoInternetException())
            try {
                onProgress(0.1f)
                val structure = youVersion.fetchStructure(bible.yvId)
                if (structure.chapterInfo.isEmpty()) return@withContext Result.failure(NoContentException())
                onProgress(0.8f)
                val translation = bible.toTranslation()
                val notice = bible.notice ?: youVersion.fetchCopyright(bible.yvId)
                BibleDatabaseManager.registerOnlineVersion(
                    db = BibleDatabaseManager.getDatabase(context),
                    versionId = versionId,
                    name = bible.abbreviation,
                    fullName = bible.title,
                    license = translation.license?.copy(notice = notice),
                    bookNames = structure.bookNames,
                    chapterInfo = structure.chapterInfo,
                    replaceSaved = replaceSaved
                )
                onProgress(1f)
                Result.success(VersionDownloadSummary(0, 0, 0))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BibleRepository", "Adding $versionId failed: ${e.message}")
                Result.failure(offlineOr(e, NetworkUtils.connection(context)))
            }
        }

    /**
     * Adding the ESV (#377) saves only its credit, English book names and chapters, from the
     * bundled KJV's structure (the API has no index); a chapter's verse count is corrected the first
     * time it's fetched. Its chapters come as they're read ([loadEsvChapter]).
     */
    private suspend fun addEsv(replaceSaved: Boolean, onProgress: (Float) -> Unit): Result<VersionDownloadSummary> =
        withContext(Dispatchers.IO) {
            if (!esv.isAvailable) return@withContext Result.failure(NoContentException())
            // Updating drops the saved chapters, which only the network can bring back (#697).
            if (replaceSaved && !NetworkUtils.isOnline(context)) return@withContext Result.failure(NoInternetException())
            try {
                BibleDatabaseManager.registerOnlineVersion(
                    db = BibleDatabaseManager.getDatabase(context),
                    versionId = EsvBible.ID,
                    name = EsvBible.ABBREVIATION,
                    fullName = EsvBible.TITLE,
                    license = EsvBible.toTranslation().license,
                    bookNames = BibleBooks.allBooks.map { MappedBookName(it.id, it.name) },
                    chapterInfo = BibleBooks.allBooks.flatMap { book -> book.chapters.map { MappedChapterInfo(book.id, it.number, it.verses) } },
                    replaceSaved = replaceSaved
                )
            } catch (e: SQLException) {
                return@withContext Result.failure(e) // a full phone, for one (#695)
            }
            synchronized(unsavedEsvChapters) { unsavedEsvChapters.clear() }
            onProgress(1f)
            Result.success(VersionDownloadSummary(0, 0, 0))
        }

    /**
     * Downloads [translationId] again, the only way to pick up a newer schema_version. The old copy
     * is replaced once the new one has arrived; any failure leaves it as it was (#697).
     */
    suspend fun redownloadVersion(
        translationId: String,
        onProgress: (Float) -> Unit = {}
    ): Result<VersionDownloadSummary> = fetchVersion(translationId, replaceSaved = true, onProgress)

    /** Permanently removes [versionId]'s downloaded content. No-ops for the bundled "kjv". */
    suspend fun deleteVersion(versionId: String) = withContext(Dispatchers.IO) {
        if (EsvBible.isEsv(versionId)) synchronized(unsavedEsvChapters) { unsavedEsvChapters.clear() }
        LicensedReadAheadScheduler.cancelFor(context, versionId) // stops its read-ahead (#384)
        BibleDatabaseManager.deleteDownloadedVersion(context, versionId)
    }

    /** Persisted across process restarts so the app reopens on the last version the user picked. */
    fun saveSelectedVersion(versionId: String) {
        prefs.edit().putString(KEY_SELECTED_VERSION, versionId).apply()
        DailyVerseWidgetUpdates.refreshNow(context) // the widget's verse follows the translation (#245)
    }

    fun loadSelectedVersion(): String = prefs.getString(KEY_SELECTED_VERSION, DEFAULT_VERSION.id) ?: DEFAULT_VERSION.id

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        DailyVerseWidgetUpdates.refreshNow(context) // the widget follows the app's light/dark (#333)
    }

    fun loadThemeMode(): ThemeMode {
        val stored = prefs.getString(KEY_THEME_MODE, null) ?: return ThemeMode.SYSTEM
        return runCatching { ThemeMode.valueOf(stored) }.getOrDefault(ThemeMode.SYSTEM)
    }

    /** The color theme (#244). Kept on this device only, like [ThemeMode]; not synced. */
    fun saveThemePalette(palette: ThemePalette) {
        prefs.edit().putString(KEY_THEME_PALETTE, palette.name).apply()
        DailyVerseWidgetUpdates.refreshNow(context) // and its color theme (#333)
    }

    fun loadThemePalette(): ThemePalette = ThemePalette.fromStored(prefs.getString(KEY_THEME_PALETTE, null))

    /** Whether the daily verse widget uses the app's theme or the wallpaper's colors (#333). */
    fun saveWidgetColors(colors: WidgetColors) {
        prefs.edit().putString(KEY_WIDGET_COLORS, colors.name).apply()
        DailyVerseWidgetUpdates.refreshNow(context)
    }

    fun loadWidgetColors(): WidgetColors = WidgetColors.fromStored(prefs.getString(KEY_WIDGET_COLORS, null))

    /** Search's "Recent" list (#440), in its own file: backup copies bible_prefs.xml to the Google
     *  account, and searches can be personal, so these stay on this phone only. */
    private val recentSearchPrefs by lazy {
        context.applicationContext.getSharedPreferences(RECENT_SEARCHES_PREFS, Context.MODE_PRIVATE)
    }

    fun loadRecentSearches(): List<String> = RecentSearches.decode(recentSearchPrefs.getString(KEY_RECENT_SEARCHES, null))

    fun saveRecentSearches(list: List<String>) {
        recentSearchPrefs.edit().putString(KEY_RECENT_SEARCHES, RecentSearches.encode(list)).apply()
    }

    /** The Memorize practice's daily streak (#363). Kept on this device only. */
    /** Today's verse to memorize (#502), as picked on this device. */
    fun loadDailyMemoryPick(): DailyMemoryPick? {
        val day = prefs.getString(KEY_DAILY_MEMORIZE_DAY, null) ?: return null
        val id = prefs.getLong(KEY_DAILY_MEMORIZE_ID, -1L).takeIf { it >= 0 } ?: return null
        val previous = prefs.getLong(KEY_DAILY_MEMORIZE_PREVIOUS_ID, -1L).takeIf { it >= 0 }
        return DailyMemoryPick(day, id, previous, prefs.getBoolean(KEY_DAILY_MEMORIZE_DONE, false))
    }

    /**
     * Today's verse to memorize (#502) for [verses]: picked, or kept from earlier today
     * ([pickDailyMemoryVerse]); done when another device passed today's verse and the day synced
     * in (#559). The pick is saved when it's new, so a pass marked meanwhile isn't written over,
     * and recorded on its passage (#583), which syncs, so the account's devices agree on what's
     * due. The app, the widget and the reminder all pick through here. Returns the pick (null for
     * an empty list) and [verses] as they now are.
     */
    suspend fun refreshDailyMemoryPick(verses: List<MemoryVerse>, nowMillis: Long): Pair<DailyMemoryPick?, List<MemoryVerse>> {
        val stored = loadDailyMemoryPick()
        val today = dailyVerseDateKey()
        val pick = pickDailyMemoryVerse(verses, today, stored, nowMillis)
            ?.doneOnAnyDevice(today, loadPracticeDays(), practiceDayKey())
            ?: return null to verses
        if (pick != stored) saveDailyMemoryPick(pick)
        val verse = verses.first { it.localId == pick.localId }
        val (day, passed) = dailyMarkFor(verse, pick, dailyDayOf(nowMillis)) ?: return pick to verses
        withContext(Dispatchers.IO) { BibleDatabaseManager.updateMemoryDaily(context, verse.localId, day, passed) }
        return pick to verses.map { if (it.localId == verse.localId) it.copy(dailyDay = day, dailyPassed = passed) else it }
    }

    /** A due passage (#583) passed a game: it's no longer due, here or, once synced, anywhere. */
    suspend fun markMemoryDailyPassed(verse: MemoryVerse) {
        val day = verse.dailyDay ?: return
        withContext(Dispatchers.IO) { BibleDatabaseManager.updateMemoryDaily(context, verse.localId, day, dailyPassed = true) }
    }

    fun saveDailyMemoryPick(pick: DailyMemoryPick) {
        prefs.edit()
            .putString(KEY_DAILY_MEMORIZE_DAY, pick.day)
            .putLong(KEY_DAILY_MEMORIZE_ID, pick.localId)
            .putLong(KEY_DAILY_MEMORIZE_PREVIOUS_ID, pick.previousLocalId ?: -1L)
            .putBoolean(KEY_DAILY_MEMORIZE_DONE, pick.done)
            .apply()
    }

    /**
     * The Memorize streak's days (#462). The first time after the update, the old streak
     * (last day and count) becomes its days, unsent, so it survives and reaches the account.
     */
    override fun loadPracticeDays(): PracticeDays = synchronized(practiceDaysLock) {
        if (!prefs.contains(KEY_PRACTICE_DAYS_SYNCED) && !prefs.contains(KEY_PRACTICE_DAYS_PENDING)) {
            val legacy = PracticeDays.fromLegacyStreak(
                prefs.getString(KEY_PRACTICE_STREAK_DAY, null),
                prefs.getInt(KEY_PRACTICE_STREAK_DAYS, 0)
            )
            savePracticeDays(legacy)
            prefs.edit().remove(KEY_PRACTICE_STREAK_DAY).remove(KEY_PRACTICE_STREAK_DAYS).apply()
            return legacy
        }
        PracticeDays(
            synced = prefs.getString(KEY_PRACTICE_DAYS_SYNCED, null).toDaySet(),
            pending = prefs.getString(KEY_PRACTICE_DAYS_PENDING, null).toDaySet()
        )
    }

    /** Today ([practiceDayKey]) counts for the streak (#502). Returns the days now kept. */
    fun recordPracticeDay(today: String): PracticeDays = synchronized(practiceDaysLock) {
        val days = loadPracticeDays().practiced(today)
        savePracticeDays(days)
        // Today's verse is done and the streak grew: the widget says so at once (#463).
        MemorizeWidgetUpdates.refreshNow(context)
        days
    }

    override fun markPracticeDaysPushed(sent: Set<String>, serverDays: Set<String>): Boolean = synchronized(practiceDaysLock) {
        val before = loadPracticeDays()
        val after = before.pushed(sent, serverDays)
        savePracticeDays(after)
        // Another device's days came in: the widget's streak changes too (#463).
        (after.all != before.all).also { if (it) MemorizeWidgetUpdates.refreshNow(context) }
    }

    /** Sign-out or another account (#462): the account's days leave with it, unsent ones stay. */
    private fun removeAccountPracticeDays() = synchronized(practiceDaysLock) {
        savePracticeDays(loadPracticeDays().withoutAccountDays())
    }

    private fun savePracticeDays(days: PracticeDays) {
        prefs.edit()
            .putString(KEY_PRACTICE_DAYS_SYNCED, days.synced.sorted().joinToString(","))
            .putString(KEY_PRACTICE_DAYS_PENDING, days.pending.sorted().joinToString(","))
            .apply()
    }

    private fun String?.toDaySet(): Set<String> = orEmpty().split(',').filter { it.isNotBlank() }.toSet()

    /** The passages that began their first day today (#481). Kept on this device only. */
    fun loadFirstDayVerses(): FirstDayVerses = FirstDayVerses(
        prefs.getString(KEY_FIRST_DAY_DAY, null),
        prefs.getString(KEY_FIRST_DAY_IDS, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet()
    )

    fun saveFirstDayVerses(firstDay: FirstDayVerses) {
        prefs.edit()
            .putString(KEY_FIRST_DAY_DAY, firstDay.day)
            .putString(KEY_FIRST_DAY_IDS, firstDay.ids.joinToString(","))
            .apply()
    }

    /** How many times each Memorize game was finished (#476), for its one-line hint. This device only. */
    fun loadGamePlays(): Map<PracticeGame, Int> =
        PracticeGame.entries.associateWith { prefs.getInt(KEY_GAME_PLAYS_PREFIX + it.name, 0) }

    fun saveGamePlays(game: PracticeGame, plays: Int) {
        prefs.edit().putInt(KEY_GAME_PLAYS_PREFIX + game.name, plays).apply()
    }

    /** The verse image editor's last layout (#254), so the next image starts from it. Not its
     *  style: that starts from [loadImageStyle] every time (#597). */
    fun loadVerseImageOptions(): VerseImageOptions = VerseImageOptions(
        format = VerseImageFormat.fromStored(prefs.getString(KEY_VERSE_IMAGE_FORMAT, null)),
        showVerseNumbers = prefs.getBoolean(KEY_VERSE_IMAGE_NUMBERS, true),
        centered = prefs.getBoolean(KEY_VERSE_IMAGE_CENTERED, true),
        showMark = prefs.getBoolean(KEY_VERSE_IMAGE_MARK, true)
    )

    /** Settings › Image style (#597). The first time, it's taken over from the wallpaper's own
     *  style and saved, so a later theme change can't make the old default look like a choice. */
    fun loadImageStyle(): ImageStyleSetting {
        prefs.getString(KEY_IMAGE_STYLE, null)?.let { return ImageStyleSetting.fromStored(it) }
        val setting = ImageStyleSetting.fromWallpaper(DailyWallpaper.styleBeforeSharedSetting(context), loadThemePalette())
        prefs.edit().putString(KEY_IMAGE_STYLE, setting.stored).apply()
        return setting
    }

    fun saveImageStyle(setting: ImageStyleSetting) {
        prefs.edit().putString(KEY_IMAGE_STYLE, setting.stored).apply()
        DailyVerseWidgetUpdates.refreshNow(context) // redraws the daily wallpaper, if it's on
    }

    /** The daily verse wallpaper (#257). Kept by [DailyWallpaper] in its own file, which backups
     *  don't copy. */
    fun loadDailyWallpaper(): DailyWallpaperSettings =
        DailyWallpaper.load(context)

    /** Saves it and starts or stops the daily updates; turning it on sets today's wallpaper. */
    fun saveDailyWallpaper(settings: DailyWallpaperSettings) = DailyWallpaper.save(context, settings)

    fun saveVerseImageOptions(options: VerseImageOptions) {
        prefs.edit()
            .putString(KEY_VERSE_IMAGE_FORMAT, options.format.name)
            .putBoolean(KEY_VERSE_IMAGE_NUMBERS, options.showVerseNumbers)
            .putBoolean(KEY_VERSE_IMAGE_CENTERED, options.centered)
            .putBoolean(KEY_VERSE_IMAGE_MARK, options.showMark)
            .apply()
    }

    /** The versions Compare shows (#436), as last chosen; null until the reader first chooses. */
    fun loadCompareVersions(): Set<String>? = prefs.getStringSet(KEY_COMPARE_VERSIONS, null)?.toSet()

    fun saveCompareVersions(versionIds: Set<String>) {
        prefs.edit().putStringSet(KEY_COMPARE_VERSIONS, versionIds.toSet()).apply()
    }

    fun loadVerseTextScale(): VerseTextScale =
        VerseTextScale.fromMultiplier(prefs.getFloat(KEY_VERSE_TEXT_SCALE, VerseTextScale.DEFAULT.multiplier))

    /** The reader's "Aa" settings (#439); the text size keeps its own key from before. */
    fun loadReadingSettings(): ReadingSettings =
        ReadingSettings.fromPrefs(loadVerseTextScale()) { key -> prefs.getString(key, null) }

    fun saveReadingSettings(settings: ReadingSettings) {
        prefs.edit().apply {
            putFloat(KEY_VERSE_TEXT_SCALE, settings.textScale.multiplier)
            settings.toPrefs().forEach { (key, value) -> putString(key, value) }
        }.apply()
    }

    /**
     * Persisted across process restarts so the app reopens on the last book/chapter/verse read,
     * in [versionId]. Only an actual move counts: reopening the stored position (every app start)
     * changes nothing. A move also records when it happened — the time sync sends as the
     * position's `readAt` (#82). Returns that time, or null if nothing moved.
     */
    fun saveReadingPosition(bookId: Int, chapter: Int, verse: Int, versionId: String): String? = synchronized(readingLock) {
        if (ReadingPosition(bookId, chapter, verse) == loadReadingPosition()) return null
        val changedAt = isoTimestampNow()
        prefs.edit()
            .putInt(KEY_READING_BOOK, bookId)
            .putInt(KEY_READING_CHAPTER, chapter)
            .putInt(KEY_READING_VERSE, verse)
            .putString(KEY_READING_VERSION, versionId)
            .putString(KEY_READING_CHANGED_AT, changedAt)
            .apply()
        changedAt
    }

    fun loadReadingPosition(): ReadingPosition = ReadingPosition(
        bookId = prefs.getInt(KEY_READING_BOOK, 1),
        chapter = prefs.getInt(KEY_READING_CHAPTER, 1),
        verse = prefs.getInt(KEY_READING_VERSE, 1)
    )

    override fun loadReadingProgress(): LocalReadingProgress = synchronized(readingLock) {
        LocalReadingProgress(
            position = loadReadingPosition(),
            // Positions saved before the version was stored with them (#82) fall back to the
            // selected one, which is what was pushed for them back then.
            versionId = prefs.getString(KEY_READING_VERSION, null) ?: loadSelectedVersion(),
            changedAt = prefs.getString(KEY_READING_CHANGED_AT, null),
            pushedAt = prefs.getString(KEY_READING_PUSHED_AT, null),
            hasLocalPosition = prefs.contains(KEY_READING_BOOK)
        )
    }

    override fun markReadingPositionPushed(readAt: String): Unit = synchronized(readingLock) {
        if (prefs.getString(KEY_READING_CHANGED_AT, null) == readAt) {
            prefs.edit().putString(KEY_READING_PUSHED_AT, readAt).apply()
        }
    }

    /** Stores [server]'s position as already in sync (changed and pushed at its own time), so it
     *  isn't sent back. Skipped if the position moved here since [expectedChangedAt] was read. */
    override fun saveReadingPositionFromServer(server: ReadingProgressResponseDto, expectedChangedAt: String?): Boolean =
        synchronized(readingLock) {
            if (prefs.getString(KEY_READING_CHANGED_AT, null) != expectedChangedAt) return false
            prefs.edit()
                .putInt(KEY_READING_BOOK, server.bookId)
                .putInt(KEY_READING_CHAPTER, server.chapter)
                .putInt(KEY_READING_VERSE, server.verse)
                .putString(KEY_READING_VERSION, server.versionId)
                .putString(KEY_READING_CHANGED_AT, server.updatedAt)
                .putString(KEY_READING_PUSHED_AT, server.updatedAt)
                .apply()
            true
        }

    /** The book picker's Recent places (#440): device-local, one per book, newest first. */
    fun loadRecentPlaces(): List<RecentPlace> = RecentPlaces.decode(prefs.getString(KEY_RECENT_PLACES, null))

    fun addRecentPlace(bookId: Int, chapter: Int): List<RecentPlace> {
        val updated = RecentPlaces.add(loadRecentPlaces(), RecentPlace(bookId, chapter))
        prefs.edit().putString(KEY_RECENT_PLACES, RecentPlaces.encode(updated)).apply()
        return updated
    }

    /** The single reading bookmark — where the user marked they're actually reading, separate
     *  from [loadReadingPosition], which follows every jump. Device-local and translation-independent. */
    fun saveBookmark(position: ReadingPosition?) {
        prefs.edit().apply {
            if (position == null) {
                remove(KEY_BOOKMARK_BOOK).remove(KEY_BOOKMARK_CHAPTER).remove(KEY_BOOKMARK_VERSE)
            } else {
                putInt(KEY_BOOKMARK_BOOK, position.bookId)
                putInt(KEY_BOOKMARK_CHAPTER, position.chapter)
                putInt(KEY_BOOKMARK_VERSE, position.verse)
            }
        }.apply()
    }

    fun loadBookmark(): ReadingPosition? {
        if (!prefs.contains(KEY_BOOKMARK_BOOK)) return null
        return ReadingPosition(
            bookId = prefs.getInt(KEY_BOOKMARK_BOOK, 1),
            chapter = prefs.getInt(KEY_BOOKMARK_CHAPTER, 1),
            verse = prefs.getInt(KEY_BOOKMARK_VERSE, 1)
        )
    }

    // ---- Sync preferences (Phase G) — read by SyncScheduler/SyncWorker, written by Settings ----

    /** Defaults to on — matches Phase E's existing behavior before this preference existed. */
    fun isAutoSyncEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_SYNC_ENABLED, true)
    fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC_ENABLED, enabled).apply()
    }

    /** Defaults to off — matches Phase E's existing behavior (any connected network) before this
     *  preference existed. */
    fun isWifiOnlySyncEnabled(): Boolean = prefs.getBoolean(KEY_WIFI_ONLY_SYNC, false)
    fun setWifiOnlySyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY_SYNC, enabled).apply()
    }

    /** Stamped by SyncWorker at the end of a fully successful pass — drives Settings' "Synced
     *  Xm ago" status line. Null before the first successful sync this install has ever done. */
    fun loadLastSyncCompletedAt(): String? = prefs.getString(KEY_LAST_SYNC_COMPLETED_AT, null)
    fun saveLastSyncCompletedAt(iso: String) {
        prefs.edit().putString(KEY_LAST_SYNC_COMPLETED_AT, iso).apply()
    }

    /** Set by SyncWorker only once it's given up retrying a pass (see MAX_RETRY_ATTEMPTS),
     *  cleared on the next fully successful one — a simple "is the *last* attempt's outcome an
     *  error" flag rather than a log, so it never needs timestamp-ordering against
     *  [loadLastSyncCompletedAt] to know which is current (Phase H). Drives Settings' "Sync
     *  failed" status line. */
    fun isLastSyncFailed(): Boolean = prefs.getBoolean(KEY_LAST_SYNC_FAILED, false)
    fun saveLastSyncFailed(failed: Boolean) {
        prefs.edit().putBoolean(KEY_LAST_SYNC_FAILED, failed).apply()
    }

    /** Sign-out (#81): the account's highlights and notes leave this device — they're safe on the
     *  server and come back on the next sign-in — so the next person to sign in here never sees
     *  them, and none of them get uploaded to another account. Bible Helper conversations, kept
     *  only on the phone, are removed for good (#127). */
    suspend fun removeAccountContent() = withContext(Dispatchers.IO) {
        BibleDatabaseManager.deleteAllUserContent(context)
        clearSyncState(context)
        removeAccountPracticeDays()
        MemorizeWidgetUpdates.refreshNow(context) // its passage left with the account (#364)
    }

    /**
     * Called on every sign-in with the account's id (#81). Signing into a different account than
     * the one this device's content was synced with (e.g. after a session expired without a
     * sign-out) removes the old account's content and sync state first, so the new account
     * downloads all of its own and none of the old one's is pushed to it. Items made on this
     * device that were never uploaded stay, and go to the new account like any signed-out work.
     */
    suspend fun adoptContentOwner(userId: String?) = withContext(Dispatchers.IO) {
        val owner = prefs.getString(KEY_CONTENT_OWNER, null)
        if (owner != null && owner != userId) {
            BibleDatabaseManager.deleteContentSyncedToAnAccount(context)
            clearSyncState(context)
            removeAccountPracticeDays()
        }
        prefs.edit().putString(KEY_CONTENT_OWNER, userId).apply()
    }

    /** For installs from before [adoptContentOwner] existed: the account already signed in owns
     *  what's on the device. */
    fun adoptContentOwnerIfUnknown(userId: String?) {
        if (userId != null && !prefs.contains(KEY_CONTENT_OWNER)) {
            prefs.edit().putString(KEY_CONTENT_OWNER, userId).apply()
        }
    }

    internal companion object {
        const val PREFS_NAME = "bible_prefs"
        /** Left out of backup_rules.xml and data_extraction_rules.xml on purpose (#440). */
        private const val RECENT_SEARCHES_PREFS = "recent_searches"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        /** How many too-big-to-save ESV chapters stay in memory (#377): the few just read. */
        private const val UNSAVED_ESV_CHAPTERS = 3

        /** [versions] with the ESV in it when [available], and out of it when not (#561); the rest untouched. */
        fun withEsv(versions: List<BibleTranslation>, available: Boolean): List<BibleTranslation> {
            val others = versions.filterNot { EsvBible.isEsv(it.id) }
            return if (available) others + EsvBible.toTranslation() else others
        }

        /** Guards the reading position's compare-then-write steps (#82): the reader saves it on
         *  the main thread while a sync pass reads and writes it in the background. */
        private val readingLock = Any()

        /** Guards the streak days' read-then-write (#462): a game and a sync pass both change them. */
        private val practiceDaysLock = Any()

        /** Forgets the sync watermarks and status, so the next sync pulls everything, and which
         *  account the content belongs to. Also forgets when the reading position last changed,
         *  so a position from before isn't pushed as new to whatever account syncs next (#82).
         *  Also called by [BibleDatabaseManager] whenever it installs a fresh DB with no
         *  highlights or notes in it: e.g. after a cloud restore, which brings back these prefs
         *  but not the DB (see res/xml/data_extraction_rules.xml). Keeping the old watermark then
         *  would skip everything the server had before it. */
        fun clearSyncState(context: Context) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .remove(KEY_HIGHLIGHTS_SYNC_WATERMARK)
                .remove(KEY_NOTES_SYNC_WATERMARK)
                .remove(KEY_MEMORY_VERSES_SYNC_WATERMARK)
                .remove(KEY_LAST_SYNC_COMPLETED_AT)
                .remove(KEY_LAST_SYNC_FAILED)
                .remove(KEY_CONTENT_OWNER)
                .remove(KEY_READING_CHANGED_AT)
                .remove(KEY_READING_PUSHED_AT)
                .apply()
        }

        const val KEY_SELECTED_VERSION = "selected_version_id"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_PALETTE = "theme_palette"
        const val KEY_WIDGET_COLORS = "widget_colors"
        const val KEY_PRACTICE_STREAK_DAY = "memorize_practice_streak_day"
        const val KEY_DAILY_MEMORIZE_DAY = "daily_memorize_pick_day"
        const val KEY_DAILY_MEMORIZE_ID = "daily_memorize_pick_id"
        const val KEY_DAILY_MEMORIZE_PREVIOUS_ID = "daily_memorize_pick_previous_id"
        const val KEY_DAILY_MEMORIZE_DONE = "daily_memorize_pick_done"
        const val KEY_PRACTICE_STREAK_DAYS = "memorize_practice_streak_days"
        /** The streak's days (#462), comma-separated ISO dates: the account's, and this device's unsent ones.
         *  They replace the two keys above, which are only read once, to carry the old streak over. */
        const val KEY_PRACTICE_DAYS_SYNCED = "memorize_practice_days_synced"
        const val KEY_PRACTICE_DAYS_PENDING = "memorize_practice_days_pending"
        const val KEY_FIRST_DAY_DAY = "memorize_first_day_day"
        const val KEY_FIRST_DAY_IDS = "memorize_first_day_ids"
        /** Followed by a [PracticeGame] name (#476). */
        const val KEY_GAME_PLAYS_PREFIX = "memorize_game_plays_"
        const val KEY_VERSE_TEXT_SCALE = "verse_text_scale"
        const val KEY_IMAGE_STYLE = "image_style"
        const val KEY_VERSE_IMAGE_FORMAT = "verse_image_format"
        const val KEY_VERSE_IMAGE_NUMBERS = "verse_image_numbers"
        const val KEY_VERSE_IMAGE_CENTERED = "verse_image_centered"
        const val KEY_VERSE_IMAGE_MARK = "verse_image_mark"
        const val KEY_COMPARE_VERSIONS = "compare_version_ids"
        const val KEY_READING_BOOK = "reading_book_id"
        const val KEY_READING_CHAPTER = "reading_chapter"
        const val KEY_READING_VERSE = "reading_verse"
        const val KEY_READING_VERSION = "reading_version_id"
        const val KEY_READING_CHANGED_AT = "reading_changed_at"
        const val KEY_READING_PUSHED_AT = "reading_pushed_at"
        const val KEY_CONTENT_OWNER = "content_owner_user_id"
        const val KEY_BOOKMARK_BOOK = "bookmark_book_id"
        const val KEY_BOOKMARK_CHAPTER = "bookmark_chapter"
        const val KEY_BOOKMARK_VERSE = "bookmark_verse"
        const val KEY_RECENT_PLACES = "recent_places"
        const val KEY_NOTIFICATION_ENABLED = "notification_enabled"
        const val KEY_NOTIFICATION_HOUR = "notification_hour"
        const val KEY_NOTIFICATION_MINUTE = "notification_minute"
        const val KEY_MEMORIZE_REMINDER_ENABLED = "memorize_reminder_enabled"
        const val KEY_MEMORIZE_REMINDER_HOUR = "memorize_reminder_hour"
        const val KEY_MEMORIZE_REMINDER_MINUTE = "memorize_reminder_minute"
        const val KEY_MEMORIZE_REMINDER_OFFERED = "memorize_reminder_offered"
        const val DEFAULT_MEMORIZE_REMINDER_HOUR = 19
        const val KEY_HIGHLIGHTS_SYNC_WATERMARK = "highlights_sync_watermark"
        const val KEY_NOTES_SYNC_WATERMARK = "notes_sync_watermark"
        const val KEY_MEMORY_VERSES_SYNC_WATERMARK = "memory_verses_sync_watermark"
        const val KEY_AUTO_SYNC_ENABLED = "auto_sync_enabled"
        const val KEY_WIFI_ONLY_SYNC = "wifi_only_sync"
        const val KEY_LAST_SYNC_COMPLETED_AT = "last_sync_completed_at"
        const val KEY_LAST_SYNC_FAILED = "last_sync_failed"
        const val DEFAULT_NOTIFICATION_HOUR = 8
        const val DEFAULT_NOTIFICATION_MINUTE = 0

        // The catalog rarely changes; this just bounds how stale the picker's list can
        // get without forcing a fresh 850KB fetch on every cold start.
        const val TRANSLATIONS_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
        /** Bump when [BibleTranslation] gains data an older cache file wouldn't have. 2 = licenses (#98), 3 = chapter counts (#548). */
        private const val TRANSLATIONS_CACHE_FORMAT = 3
    }
}