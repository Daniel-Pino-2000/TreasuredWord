package com.application.bibleapp.data.local

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.application.bibleapp.BuildConfig
import com.application.bibleapp.data.model.EsvStorage
import com.application.bibleapp.data.model.AiConversation
import com.application.bibleapp.data.model.AiMessage
import com.application.bibleapp.data.model.AiQuestionPassage
import com.application.bibleapp.data.model.AiRole
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.BibleVerse
import com.application.bibleapp.data.model.CachedDailyVerse
import com.application.bibleapp.data.model.DailyVerseRef
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.Footnote
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.MemoryPassage
import com.application.bibleapp.data.model.MemoryStatus
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.matchesServer
import com.application.bibleapp.data.remote.MemoryProgressDto
import com.application.bibleapp.data.remote.MemoryVerseResponseDto
import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.SyncStatus
import com.application.bibleapp.data.model.TranslationLicense
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.model.decodeVerseContentOrNull
import com.application.bibleapp.data.model.encodeToJson
import com.application.bibleapp.data.remote.BibleRemoteDataSource
import com.application.bibleapp.data.remote.DownloadedTranslation
import com.application.bibleapp.data.remote.MappedBookName
import com.application.bibleapp.data.remote.MappedChapterInfo
import com.application.bibleapp.data.remote.ParsedVerse
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.data.remote.decodeVerseLocationsOrEmpty
import com.application.bibleapp.data.repository.BibleRepository
import com.application.bibleapp.data.remote.offlineOr
import com.application.bibleapp.data.remote.encodeToJson as encodeVerseLocationsToJson
import com.application.bibleapp.utils.Connection
import com.application.bibleapp.utils.NetworkUtils
import com.application.bibleapp.utils.SearchQuery
import com.application.bibleapp.utils.SearchTerm
import com.application.bibleapp.utils.TextUtils.isWrittenWithoutSpaces
import com.application.bibleapp.utils.TextUtils.normalizeForSearch
import com.application.bibleapp.utils.isoTimestampNow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** What actually got written to disk after a translation download. */
data class VersionDownloadSummary(
    val downloadedVerseCount: Int,
    val downloadedChapterCount: Int,
    val skippedBookCount: Int
)

/**
 * Owns the single on-device SQLite connection and every query/write against it.
 *
 * Storage model: the bundled `KJV_verses` table (shipped as an asset, `text` only)
 * keeps the asset's verses unchanged; the only thing added to it is the derived
 * `search_text` column (see [ensureSearchTextColumns]). Everything downloaded from
 * the helloao API lands in three separate tables instead — `downloaded_versions`
 * (one row per downloaded translation, plus [DownloadedVersionInfo.schemaVersion]
 * recording which shape of [downloadAndSaveVersion] wrote it), `downloaded_verses`
 * (plain `text`, normalized `search_text` for search, `rich_content` for
 * rendering — see [encodeToJson]/[decodeVerseContentOrNull]),
 * and `downloaded_footnotes` (chapter-wide footnote text, looked up separately
 * from verse rendering by version/book/chapter/noteId rather than duplicated
 * onto every verse that references one).
 *
 * New columns/tables are added idempotently via [addColumnIfMissing] rather than
 * a versioned migration framework — there's no ordered migration history to
 * replay, just "does this column exist yet."
 */
object BibleDatabaseManager {

    private const val DB_NAME = "bible_default.db"
    // Bump this whenever the bundled asset changes (e.g. a corrected KJV_verses). Existing
    // installs then refresh just the asset's own tables — see [refreshBundledTables].
    private const val DB_VERSION = 2
    @Volatile private var dbInstance: SQLiteDatabase? = null

    /**
     * Makes sure the on-device DB exists and matches [DB_VERSION]. The version is tracked in a
     * tiny file next to the DB, written only once the DB is fully in place, so a crash halfway
     * through just means the same step runs again on the next launch.
     *
     * - No DB yet (fresh install): copy the asset into place.
     * - Older version: the file also holds highlights, notes and downloaded translations, so it's
     *   never replaced. Only the tables the asset ships are refreshed in place.
     */
    private fun copyDatabaseIfNeeded(context: Context): File {
        val dbFile = context.getDatabasePath(DB_NAME)
        val versionFile = File(dbFile.parent, "${DB_NAME}.ver")

        val installedVersion = if (versionFile.exists()) versionFile.readText().trim().toIntOrNull() ?: 0 else 0

        try {
            if (!dbFile.exists()) {
                copyAsset(context, dbFile)
                versionFile.writeText(DB_VERSION.toString())
                // The fresh copy has no highlights or notes, so any sync watermark left in prefs
                // (e.g. restored from a cloud backup, which doesn't carry this DB) is stale.
                BibleRepository.clearSyncState(context)
                Log.d("BibleDB", "Database copied (schema version $DB_VERSION)")
            } else if (installedVersion < DB_VERSION) {
                refreshBundledTables(context, dbFile)
                versionFile.writeText(DB_VERSION.toString())
                Log.d("BibleDB", "Bundled tables refreshed (schema version $installedVersion -> $DB_VERSION)")
            } else {
                Log.d("BibleDB", "Database up to date (version $installedVersion)")
            }
        } catch (e: Exception) {
            Log.e("BibleDB", "Error installing database: ${e.message}")
            throw e
        }

        return dbFile
    }

    /** Copies the asset to [target] via a temp file and a rename, so [target] never exists half-written. */
    private fun copyAsset(context: Context, target: File) {
        target.parentFile?.mkdirs()
        val temp = File(target.parent, "${target.name}.tmp")
        context.assets.open(DB_NAME).use { input ->
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Couldn't move ${temp.name} to ${target.name}")
        }
    }

    /**
     * Replaces every table the asset ships (today `KJV_verses`, `KJV_books`, `translations`)
     * with the new asset's copy, in one transaction, leaving every other table untouched.
     * Which tables count as "bundled" is read from the asset itself, so the asset must never
     * contain the app's own tables (highlights, notes, downloaded_*): they'd be overwritten.
     *
     * Runs on its own short-lived connection, since ATTACH would otherwise stick to the shared one.
     */
    private fun refreshBundledTables(context: Context, dbFile: File) {
        val bundledFile = File(context.cacheDir, "$DB_NAME.bundled")
        copyAsset(context, bundledFile)
        try {
            val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                db.execSQL("ATTACH DATABASE ? AS bundled", arrayOf(bundledFile.path))
                // sqlite_sequence is maintained by SQLite itself (refilled by the inserts below);
                // autoindexes have no SQL and come back with their table.
                val schema = db.rawQuery(
                    "SELECT type, name, sql FROM bundled.sqlite_master " +
                        "WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' " +
                        "ORDER BY CASE type WHEN 'table' THEN 0 ELSE 1 END",
                    null
                ).use { c -> buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getString(1), c.getString(2))) } }

                db.beginTransaction()
                try {
                    for ((type, name, sql) in schema) {
                        if (type == "table") {
                            db.execSQL("DROP TABLE IF EXISTS main.\"$name\"")
                            db.execSQL(sql)
                            db.execSQL("INSERT INTO main.\"$name\" SELECT * FROM bundled.\"$name\"")
                        } else {
                            db.execSQL("DROP ${type.uppercase()} IF EXISTS main.\"$name\"")
                            db.execSQL(sql)
                        }
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                db.execSQL("DETACH DATABASE bundled")
            } finally {
                db.close()
            }
        } finally {
            bundledFile.delete()
        }
    }

    /**
     * Synchronized because the UI and background workers all reach for the DB at startup;
     * without it, each one copied the asset over the same file and opened its own connection.
     */
    @Synchronized
    fun getDatabase(context: Context): SQLiteDatabase {
        dbInstance?.takeIf { it.isOpen }?.let { return it }
        // Close stale instance before reopening
        dbInstance?.close()
        val dbFile = copyDatabaseIfNeeded(context)
        val db = SQLiteDatabase.openDatabase(
            dbFile.path,
            null,
            SQLiteDatabase.OPEN_READWRITE
        )
        ensureDownloadedVersionsTable(db)
        ensureUserContentTables(db)
        // The Bible Helper's tables (#127), created on every open: people updating from a version
        // without the Bible Helper get them here, since #131 turned it on for release builds.
        if (BuildConfig.AI_HELPER_ENABLED) ensureAiHelperTables(db)
        ensureSearchTextColumns(db)
        dbInstance = db
        return db
    }

    /**
     * Creates a separate table for downloaded (non-KJV) verses.
     * We never touch KJV_verses — it stays exactly as bundled.
     */
    internal fun ensureDownloadedVersionsTable(db: SQLiteDatabase) {
        // Tracks which versions have been fully downloaded
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_versions (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                downloaded_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // Existing rows predate this column and default to 1 ("plain text only") —
        // that's exactly what they are, since rich_content/footnotes didn't exist yet
        // when they were downloaded. New downloads always stamp the current version.
        addColumnIfMissing(db, "downloaded_versions", "schema_version", "INTEGER NOT NULL DEFAULT 1")
        // The translation's full title and its TranslationLicense as JSON, for the reader's credit
        // offline (#98). Null on older rows until saveMissingCredits fills them in from the catalog.
        addColumnIfMissing(db, "downloaded_versions", "full_name", "TEXT")
        addColumnIfMissing(db, "downloaded_versions", "license", "TEXT")

        // Separate table for downloaded verses — never mixed with bundled KJV.
        // rich_content is nullable JSON (StoredVerseContent) alongside plain `text` —
        // `text` stays plain on purpose (search's `search_text` is made from it); only
        // the reading screen looks at rich_content.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_verses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                version TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                verse INTEGER NOT NULL,
                text TEXT NOT NULL,
                rich_content TEXT,
                UNIQUE(version, book_id, chapter, verse)
            )
            """.trimIndent()
        )
        addColumnIfMissing(db, "downloaded_verses", "rich_content", "TEXT")

        // Footnote text is chapter-wide, referenced by noteId from a verse's rich_content
        // runs — kept in its own table rather than duplicated per-verse.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_footnotes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                version TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                note_id INTEGER NOT NULL,
                verse INTEGER NOT NULL,
                caller TEXT,
                text TEXT NOT NULL,
                UNIQUE(version, book_id, chapter, note_id)
            )
            """.trimIndent()
        )

        // Each book's name as given by the translation itself (e.g. "Génesis" for a
        // Spanish translation) — the bundled KJV has no row here and never needs one,
        // since BibleBooks' hardcoded English names are already correct for it.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_book_names (
                version TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                name TEXT NOT NULL,
                PRIMARY KEY (version, book_id)
            )
            """.trimIndent()
        )

        // Per-chapter verse count as this translation actually has it — versification
        // (verse numbering/splitting) can differ slightly between translations, so
        // navigation shouldn't just assume the bundled KJV's structure applies to every
        // downloaded version. Chapter count for a book is derived from COUNT(*) of its
        // rows here rather than stored separately.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_chapter_info (
                version TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                verse_count INTEGER NOT NULL,
                PRIMARY KEY (version, book_id, chapter)
            )
            """.trimIndent()
        )

        // Single-row cache of the daily-verse reference, refreshed once a day by
        // DailyVerseFetchWorker and read by the Home screen instead of hitting the
        // remote API on every open. `CHECK (id = 0)` enforces at the DB level that
        // this table can only ever hold one row — the "replace, don't accumulate"
        // upsert the daily verse feature needs. end_verse is a real nullable column
        // (SQLite supports NULL natively), so no SharedPreferences-style sentinel
        // value is needed here the way one was for the old int-based cache.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_verse_cache (
                id INTEGER PRIMARY KEY CHECK (id = 0),
                date_key TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                start_verse INTEGER NOT NULL,
                end_verse INTEGER
            )
            """.trimIndent()
        )

        Log.d("BibleDB", "Downloaded versions/verses/footnotes tables ready")
    }

    /**
     * Local-first storage for highlights and notes — see server/docs/api_contract.md and
     * data/model/Highlight.kt, Note.kt. This device's Room-free SQLite is the source of truth;
     * `sync_status` marks rows the sync worker (Phase E) still needs to push. `remote_id` stays
     * NULL until the first successful push. Soft deletes (`deleted_at`) mirror the server's
     * tombstone model so a pending deletion can still be pushed after the row is "gone" locally.
     */
    internal fun ensureUserContentTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS highlights (
                local_id INTEGER PRIMARY KEY AUTOINCREMENT,
                remote_id TEXT,
                version_id TEXT NOT NULL,
                verses_json TEXT NOT NULL,
                color INTEGER NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                deleted_at TEXT,
                sync_status TEXT NOT NULL DEFAULT 'PENDING'
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS notes (
                local_id INTEGER PRIMARY KEY AUTOINCREMENT,
                remote_id TEXT,
                version_id TEXT NOT NULL,
                verses_json TEXT NOT NULL,
                text TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                deleted_at TEXT,
                sync_status TEXT NOT NULL DEFAULT 'PENDING'
            )
            """.trimIndent()
        )
        // The Memorize list (#362): one passage per row, its progress in columns. progress_at is
        // when the progress last changed here, so the server keeps whichever is newer (decision 21).
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS memory_verses (
                local_id INTEGER PRIMARY KEY AUTOINCREMENT,
                remote_id TEXT,
                version_id TEXT NOT NULL,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                verse_start INTEGER NOT NULL,
                verse_end INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'NEW',
                level INTEGER NOT NULL DEFAULT 0,
                next_review_at TEXT,
                last_practiced_at TEXT,
                correct_streak INTEGER NOT NULL DEFAULT 0,
                memorized_at TEXT,
                progress_at TEXT,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                deleted_at TEXT,
                sync_status TEXT NOT NULL DEFAULT 'PENDING'
            )
            """.trimIndent()
        )
        // One verse due a day (#583): the last day a passage was today's verse (an ISO date) and
        // whether it passed a game since. Synced with its progress.
        addColumnIfMissing(db, "memory_verses", "daily_day", "TEXT")
        addColumnIfMissing(db, "memory_verses", "daily_passed", "INTEGER NOT NULL DEFAULT 0")
        Log.d("BibleDB", "Highlight/note/memorize tables ready")
    }

    /**
     * The Bible Helper's conversations (#127), kept only on this phone: there's no sync status or
     * remote id, and sign-out removes them with the highlights and notes ([deleteAllUserContent]).
     * `crisis` and `prompt_version` are only set on answers; a conversation's `failure` is why its
     * last question went unanswered (#271), cleared by the next answer. A conversation's messages are deleted
     * with it by [deleteAiConversation] itself: SQLite ignores `ON DELETE CASCADE` unless
     * `PRAGMA foreign_keys` is on, which this shared connection never turns on.
     */
    internal fun ensureAiHelperTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ai_conversations (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ai_messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                conversation_id INTEGER NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                crisis INTEGER NOT NULL DEFAULT 0,
                prompt_version TEXT,
                created_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ai_messages_by_conversation ON ai_messages (conversation_id, id)")
        // Why the conversation's last question has no answer, and when that reason ends (#271), so
        // reopening it still says "You've asked all of today's questions" and not a generic failure.
        addColumnIfMissing(db, "ai_conversations", "failure", "TEXT")
        addColumnIfMissing(db, "ai_conversations", "failure_resets_at", "INTEGER")
        // The passage a question was asked about (#281): its chip label, USFM reference and text.
        addColumnIfMissing(db, "ai_messages", "passage_label", "TEXT")
        addColumnIfMissing(db, "ai_messages", "passage_reference", "TEXT")
        addColumnIfMissing(db, "ai_messages", "passage_text", "TEXT")
        // Set when the passage is a licensed version's (#383), whose text is shown but never sent.
        addColumnIfMissing(db, "ai_messages", "passage_licensed_version", "TEXT")
        Log.d("BibleDB", "Bible Helper tables ready")
    }

    /**
     * Each verse's text as search matches it, normalized in Kotlin by the same
     * [normalizeForSearch] as the query (#90). SQL alone can't do that: `LOWER` only knows A-Z,
     * and folding accents with nested `REPLACE`s covered only Spanish and slowed every search.
     * New downloads fill it as they're written; the bundled KJV (whose table is replaced
     * without it whenever the asset changes) and versions downloaded before it existed are
     * filled by [ensureSearchText] once, when they're first opened or searched.
     */
    internal fun ensureSearchTextColumns(db: SQLiteDatabase) {
        addColumnIfMissing(db, "KJV_verses", "search_text", "TEXT")
        addColumnIfMissing(db, "downloaded_verses", "search_text", "TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS search_text_state (id INTEGER PRIMARY KEY CHECK (id = 0), normalizer_version INTEGER NOT NULL)"
        )
        val storedVersion = db.rawQuery("SELECT normalizer_version FROM search_text_state WHERE id = 0", null)
            .use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        if (storedVersion < SEARCH_TEXT_VERSION) {
            // Text normalized by an older [normalizeForSearch] wouldn't match today's queries.
            db.beginTransaction()
            try {
                db.execSQL("UPDATE KJV_verses SET search_text = NULL")
                db.execSQL("UPDATE downloaded_verses SET search_text = NULL")
                db.execSQL("INSERT OR REPLACE INTO search_text_state (id, normalizer_version) VALUES (0, ?)", arrayOf(SEARCH_TEXT_VERSION))
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        synchronized(searchTextReady) { searchTextReady.clear() }
    }

    /** Bump whenever [normalizeForSearch] changes, so every stored `search_text` is rebuilt. */
    private const val SEARCH_TEXT_VERSION = 2 // 2: Traditional Chinese folded to Simplified (#96)

    /** Versions whose `search_text` is known to be filled in, so the check runs once per launch. */
    private val searchTextReady = mutableSetOf<String>()

    /**
     * Fills in `search_text` for any of [version]'s verses that don't have it yet: a one-time
     * cost of a second or two for a whole Bible, normally paid in the background by
     * [prepareSearch] when the version is opened. Synchronized so a search arriving meanwhile
     * waits for it instead of doing it again.
     */
    private fun ensureSearchText(db: SQLiteDatabase, version: String) = synchronized(searchTextReady) {
        if (version in searchTextReady) return@synchronized
        val isKjv = version == "kjv"
        val table = verseTable(version)
        // Normalized as they're read, so the write transaction below only writes.
        val missing = db.rawQuery(
            "SELECT id, text FROM $table WHERE search_text IS NULL" + if (isKjv) "" else " AND version = ?",
            if (isKjv) null else arrayOf(version)
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0) to cursor.getString(1).orEmpty().normalizeForSearch()) }
        }

        if (missing.isNotEmpty()) {
            db.beginTransaction()
            try {
                db.compileStatement("UPDATE $table SET search_text = ? WHERE id = ?").use { statement ->
                    missing.forEach { (id, searchText) ->
                        statement.bindString(1, searchText)
                        statement.bindLong(2, id)
                        statement.executeUpdateDelete()
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            Log.d("BibleDB", "Filled search_text for ${missing.size} verses of $version")
        }
        searchTextReady += version
    }

    /** Overwrites the cached daily-verse reference — always a single row, replaced wholesale. */
    fun saveCachedDailyVerse(context: Context, dateKey: String, ref: DailyVerseRef) {
        val db = getDatabase(context)
        db.execSQL(
            """
            INSERT OR REPLACE INTO daily_verse_cache (id, date_key, book_id, chapter, start_verse, end_verse)
            VALUES (0, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf(dateKey, ref.bookId, ref.chapter, ref.startVerse, ref.endVerse)
        )
    }

    /** The cached daily-verse reference and the day it's for, or null if nothing has been cached
     *  yet. The caller checks the day — the row can be days old when the background job didn't run (#183). */
    fun getCachedDailyVerse(context: Context): CachedDailyVerse? {
        val db = getDatabase(context)
        val cursor = db.rawQuery(
            "SELECT date_key, book_id, chapter, start_verse, end_verse FROM daily_verse_cache WHERE id = 0",
            null
        )
        return cursor.use {
            if (!it.moveToFirst()) return@use null
            CachedDailyVerse(
                dateKey = it.getString(0),
                ref = DailyVerseRef(
                    bookId = it.getInt(1),
                    chapter = it.getInt(2),
                    startVerse = it.getInt(3),
                    endVerse = if (it.isNull(4)) null else it.getInt(4)
                )
            )
        }
    }

    /**
     * SQLite has no `ADD COLUMN IF NOT EXISTS`; this makes adding a column to an
     * existing installation idempotent without a full migration framework. Safe to
     * call every time the DB opens — a no-op once the column exists.
     */
    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        val columnExists = db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == column }
        }
        if (!columnExists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            Log.d("BibleDB", "Added missing column $table.$column")
        }
    }

    fun isVersionDownloaded(context: Context, versionId: String): Boolean {
        if (versionId == "kjv") return true // always available
        val db = getDatabase(context)
        val cursor = db.rawQuery(
            "SELECT 1 FROM downloaded_versions WHERE id = ? LIMIT 1",
            arrayOf(versionId)
        )
        val exists = cursor.moveToFirst()
        cursor.close()
        return exists
    }

    /** All locally downloaded (non-bundled) versions, for badging the picker without one query per row. */
    fun getDownloadedVersions(context: Context): List<DownloadedVersionInfo> {
        val db = getDatabase(context)
        val results = mutableListOf<DownloadedVersionInfo>()
        val cursor = db.rawQuery("SELECT id, schema_version, name, full_name, license FROM downloaded_versions", null)
        cursor.use {
            while (it.moveToNext()) {
                results.add(
                    DownloadedVersionInfo(
                        id = it.getString(0),
                        schemaVersion = it.getInt(1),
                        name = it.getString(2),
                        fullName = if (it.isNull(3)) "" else it.getString(3),
                        license = if (it.isNull(4)) null else decodeLicenseOrNull(it.getString(4))
                    )
                )
            }
        }
        return results
    }

    /**
     * Gives downloads made before credits were saved (#98) their title and license from the
     * catalog entry [catalog], so their credit keeps working offline afterwards. Only fills empty
     * columns: what was saved with the download describes the text actually on the device.
     */
    fun saveMissingCredits(context: Context, catalog: List<BibleTranslation>) {
        if (catalog.isEmpty()) return
        val db = getDatabase(context)
        db.beginTransaction()
        try {
            catalog.forEach { version ->
                db.execSQL(
                    """
                    UPDATE downloaded_versions
                    SET full_name = COALESCE(full_name, ?), license = COALESCE(license, ?)
                    WHERE id = ? AND (full_name IS NULL OR license IS NULL)
                    """.trimIndent(),
                    arrayOf(
                        version.nativeName,
                        version.license?.let { licenseJson.encodeToString(TranslationLicense.serializer(), it) },
                        version.id
                    )
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private val licenseJson = Json { ignoreUnknownKeys = true }

    private fun decodeLicenseOrNull(json: String): TranslationLicense? = try {
        licenseJson.decodeFromString(TranslationLicense.serializer(), json)
    } catch (e: SerializationException) {
        Log.w("BibleDB", "Unreadable saved license, ignoring: ${e.message}")
        null
    } catch (e: IllegalArgumentException) {
        Log.w("BibleDB", "Unreadable saved license, ignoring: ${e.message}")
        null
    }

    /** Forgets the text of every passage asked about in a licensed version taken off the app (#381,
     *  #383), [isWithdrawn]: the questions keep their reference, but its words leave the phone. */
    fun forgetWithdrawnPassageText(context: Context, isWithdrawn: (versionId: String) -> Boolean) {
        if (!BuildConfig.AI_HELPER_ENABLED) return // no Bible Helper tables
        val db = getDatabase(context)
        val versions = db.rawQuery(
            "SELECT DISTINCT passage_licensed_version FROM ai_messages WHERE passage_licensed_version IS NOT NULL AND passage_text != ''",
            null
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toList() }
        versions.filter(isWithdrawn).forEach { versionId ->
            db.execSQL("UPDATE ai_messages SET passage_text = '' WHERE passage_licensed_version = ?", arrayOf(versionId))
        }
    }

    /** Removes a downloaded translation at the reader's request. Updating one never goes through
     *  here: its old copy is only replaced once the new one is in hand ([downloadAndSaveVersion]). */
    fun deleteDownloadedVersion(context: Context, versionId: String) {
        if (versionId == "kjv") return // bundled, never deletable
        val db = getDatabase(context)
        db.runInTransaction { deleteVersionRows(db, versionId) }
    }

    /** Everything a download wrote for [versionId], and nothing of the reader's own: highlights,
     *  notes and memory verses stay. Call it inside a transaction. */
    private fun deleteVersionRows(db: SQLiteDatabase, versionId: String) {
        db.execSQL("DELETE FROM downloaded_verses WHERE version = ?", arrayOf(versionId))
        db.execSQL("DELETE FROM downloaded_footnotes WHERE version = ?", arrayOf(versionId))
        db.execSQL("DELETE FROM downloaded_book_names WHERE version = ?", arrayOf(versionId))
        db.execSQL("DELETE FROM downloaded_chapter_info WHERE version = ?", arrayOf(versionId))
        db.execSQL("DELETE FROM downloaded_versions WHERE id = ?", arrayOf(versionId))
    }

    /**
     * Adds a YouVersion version (#366) the way a download would, but without its text: chapters
     * are saved one by one by [saveChapter] as they're read. Book names and verse counts come
     * first, so navigation and verse pickers work before any chapter is opened. Stamped with the
     * current schema, since nothing is ever re-downloaded in bulk for these. With [replaceSaved]
     * (an update) the old copy's chapters go in the same transaction, so a failure keeps them (#697).
     */
    fun registerOnlineVersion(
        db: SQLiteDatabase,
        versionId: String,
        name: String,
        fullName: String,
        license: TranslationLicense?,
        bookNames: List<MappedBookName>,
        chapterInfo: List<MappedChapterInfo>,
        replaceSaved: Boolean = false
    ) {
        db.runInTransaction {
            if (replaceSaved) deleteVersionRows(db, versionId)
            bookNames.forEach {
                db.execSQL(
                    "INSERT OR REPLACE INTO downloaded_book_names (version, book_id, name) VALUES (?, ?, ?)",
                    arrayOf(versionId, it.bookId, it.name)
                )
            }
            chapterInfo.forEach {
                db.execSQL(
                    "INSERT OR REPLACE INTO downloaded_chapter_info (version, book_id, chapter, verse_count) VALUES (?, ?, ?, ?)",
                    arrayOf(versionId, it.bookId, it.chapter, it.verseCount)
                )
            }
            db.execSQL(
                "INSERT OR REPLACE INTO downloaded_versions (id, name, downloaded_at, schema_version, full_name, license) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf(
                    versionId,
                    name,
                    System.currentTimeMillis(),
                    DownloadedVersionInfo.CURRENT_DOWNLOAD_SCHEMA_VERSION,
                    fullName.ifBlank { null },
                    license?.let { licenseJson.encodeToString(TranslationLicense.serializer(), it) }
                )
            )
        }
    }

    /** Whether any verse of [bookId] [chapter] is saved for [versionId]. */
    fun hasChapter(context: Context, versionId: String, bookId: Int, chapter: Int): Boolean {
        if (versionId == "kjv") return true
        getDatabase(context).rawQuery(
            "SELECT 1 FROM downloaded_verses WHERE version = ? AND book_id = ? AND chapter = ? LIMIT 1",
            arrayOf(versionId, bookId.toString(), chapter.toString())
        ).use { return it.moveToFirst() }
    }

    /**
     * Saves one chapter of a YouVersion version as it's read (#366), so it opens offline next
     * time. The licenses allow keeping the text on the device inside the app (docs/bible-licensing.md).
     * Synchronous on purpose: the caller fetches first, then writes with no suspension in between.
     */
    fun saveChapter(
        context: Context,
        versionId: String,
        bookId: Int,
        chapter: Int,
        verses: List<ParsedVerse>,
        footnotes: List<Footnote>
    ) {
        if (verses.isEmpty()) return
        val db = getDatabase(context)
        db.beginTransaction()
        try {
            verses.forEach { verse ->
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO downloaded_verses (version, book_id, chapter, verse, text, rich_content, search_text)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(
                        versionId, bookId, chapter, verse.number, verse.plainText,
                        verse.richContent.encodeToJson(), verse.plainText.normalizeForSearch()
                    )
                )
            }
            footnotes.forEach { note ->
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO downloaded_footnotes (version, book_id, chapter, note_id, verse, caller, text)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(versionId, bookId, chapter, note.noteId, note.verse, note.caller, note.text)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Saves one ESV chapter (#377) and deletes the saved ones that no longer keep to Crossway's
     * limit ([EsvStorage.toEvict]: at most 500 verses, never more than half of a book), in one
     * transaction so the phone never holds more. [bookVerses] is a book's verse count. The chapter
     * is saved last, so it's the newest; saving it again makes it the newest again.
     */
    fun saveChapterWithinLimit(
        context: Context,
        versionId: String,
        bookId: Int,
        chapter: Int,
        verses: List<ParsedVerse>,
        footnotes: List<Footnote>,
        bookVerses: (bookId: Int) -> Int
    ) {
        if (verses.isEmpty()) return
        val db = getDatabase(context)
        db.beginTransaction()
        try {
            deleteChapter(db, versionId, bookId, chapter) // its old rows are replaced, never left behind
            saveChapter(context, versionId, bookId, chapter, verses, footnotes)
            EsvStorage.toEvict(savedChapters(db, versionId), bookVerses).forEach {
                deleteChapter(db, versionId, it.bookId, it.chapter)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** [versionId]'s saved chapters, the oldest saved first. */
    fun savedChapters(context: Context, versionId: String): List<EsvStorage.SavedChapter> =
        savedChapters(getDatabase(context), versionId)

    private fun savedChapters(db: SQLiteDatabase, versionId: String): List<EsvStorage.SavedChapter> =
        db.rawQuery(
            "SELECT book_id, chapter, COUNT(*) FROM downloaded_verses WHERE version = ? " +
                "GROUP BY book_id, chapter ORDER BY MIN(id)",
            arrayOf(versionId)
        ).use { cursor ->
            generateSequence { if (cursor.moveToNext()) EsvStorage.SavedChapter(cursor.getInt(0), cursor.getInt(1), cursor.getInt(2)) else null }
                .toList()
        }

    private fun deleteChapter(db: SQLiteDatabase, versionId: String, bookId: Int, chapter: Int) {
        val args = arrayOf<Any>(versionId, bookId, chapter)
        db.execSQL("DELETE FROM downloaded_verses WHERE version = ? AND book_id = ? AND chapter = ?", args)
        db.execSQL("DELETE FROM downloaded_footnotes WHERE version = ? AND book_id = ? AND chapter = ?", args)
    }

    /** Records how many verses [versionId]'s [bookId] [chapter] really has, once it's been fetched (#377). */
    fun updateChapterVerseCount(context: Context, versionId: String, bookId: Int, chapter: Int, verseCount: Int) {
        getDatabase(context).execSQL(
            "UPDATE downloaded_chapter_info SET verse_count = ? WHERE version = ? AND book_id = ? AND chapter = ?",
            arrayOf<Any>(verseCount, versionId, bookId, chapter)
        )
    }

    /**
     * Downloads a whole translation via [remote] — a single bulk request under the
     * hood — and writes it in one batched transaction.
     *
     * IMPORTANT: all network I/O + JSON parsing happens inside
     * [BibleRemoteDataSource.downloadTranslation], fully before any transaction is
     * opened here. `SQLiteDatabase` ties an open transaction to the calling thread
     * via a thread-local session; `Dispatchers.IO` is free to resume a coroutine on
     * a *different* pool thread after it suspends on I/O, so awaiting network calls
     * inside `beginTransaction()/endTransaction()` intermittently makes a later
     * `execSQL`/`endTransaction()` run on a thread that has no record of the
     * transaction, throwing "Cannot perform this operation because there is no
     * current transaction" (and, since the connection stays checked out the whole
     * time, starves any other caller trying to touch the DB — including ones on the
     * main thread). The write loop below is purely synchronous `execSQL` calls with
     * no suspension points in between, so it can't hop threads mid-transaction.
     *
     * If the download or the write fails (network error, malformed JSON, translation not
     * found, full disk), nothing changes: [translationId] is left un-downloaded for a clean
     * retry or, when updating one ([replaceSaved]), with the copy it already had (#697).
     */
    suspend fun downloadAndSaveVersion(
        context: Context,
        translationId: String,
        remote: BibleRemoteDataSource,
        replaceSaved: Boolean = false,
        onProgress: (Float) -> Unit = {}
    ): Result<VersionDownloadSummary> = withContext(Dispatchers.IO) {
        if (translationId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Translation id must not be blank"))
        }

        // The bundled KJV has nothing to update.
        if ((!replaceSaved || translationId == "kjv") && isVersionDownloaded(context, translationId)) {
            Log.d("BibleDB", "Version $translationId already downloaded, skipping")
            return@withContext Result.success(VersionDownloadSummary(0, 0, 0))
        }

        fetchThenSave(getDatabase(context), translationId, remote, { NetworkUtils.connection(context) }, onProgress)
    }

    /** [downloadAndSaveVersion]'s work, on any database so tests can use their own. A copy of
     *  [translationId] already in [db] is replaced, in the transaction that writes the new one. */
    internal suspend fun fetchThenSave(
        db: SQLiteDatabase,
        translationId: String,
        remote: BibleRemoteDataSource,
        connection: () -> Connection,
        onProgress: (Float) -> Unit = {}
    ): Result<VersionDownloadSummary> {
        if (connection() == Connection.NONE) return Result.failure(NoInternetException())

        val downloaded: DownloadedTranslation = try {
            remote.downloadTranslation(translationId, onProgress)
        } catch (e: Exception) {
            Log.e("BibleDB", "Failed to download $translationId: ${e.message}")
            return Result.failure(offlineOr(e, connection()))
        }

        if (downloaded.verses.isEmpty()) {
            Log.e("BibleDB", "Translation $translationId has no usable content")
            return Result.failure(NoContentException())
        }

        if (downloaded.skippedBookCount > 0) {
            Log.d(
                "BibleDB",
                "Translation $translationId is a partial canon: ${downloaded.verses.size} verses downloaded, " +
                    "${downloaded.skippedBookCount} book(s) outside the supported 1-66 canon skipped"
            )
        }

        // --- Write phase: synchronous DB calls only, no suspension points. ---
        return try {
            db.runInTransaction {
                deleteVersionRows(db, translationId) // an older copy, when updating (#697)
                downloaded.verses.forEach { verse ->
                    db.execSQL(
                        """
                        INSERT OR REPLACE INTO downloaded_verses (version, book_id, chapter, verse, text, rich_content, search_text)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf(
                            translationId,
                            verse.bookId,
                            verse.chapter,
                            verse.verse,
                            verse.text,
                            verse.richContent?.encodeToJson(),
                            verse.text.normalizeForSearch()
                        )
                    )
                }

                downloaded.bookNames.forEach { bookName ->
                    db.execSQL(
                        "INSERT OR REPLACE INTO downloaded_book_names (version, book_id, name) VALUES (?, ?, ?)",
                        arrayOf(translationId, bookName.bookId, bookName.name)
                    )
                }

                downloaded.chapterInfo.forEach { chapterInfo ->
                    db.execSQL(
                        "INSERT OR REPLACE INTO downloaded_chapter_info (version, book_id, chapter, verse_count) VALUES (?, ?, ?, ?)",
                        arrayOf(translationId, chapterInfo.bookId, chapterInfo.chapter, chapterInfo.verseCount)
                    )
                }

                downloaded.footnotes.forEach { footnote ->
                    db.execSQL(
                        """
                        INSERT OR REPLACE INTO downloaded_footnotes (version, book_id, chapter, note_id, verse, caller, text)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf(
                            translationId,
                            footnote.bookId,
                            footnote.chapter,
                            footnote.noteId,
                            footnote.verse,
                            footnote.caller,
                            footnote.text
                        )
                    )
                }

                db.execSQL(
                    "INSERT OR REPLACE INTO downloaded_versions (id, name, downloaded_at, schema_version, full_name, license) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf(
                        translationId,
                        downloaded.translationName,
                        System.currentTimeMillis(),
                        DownloadedVersionInfo.CURRENT_DOWNLOAD_SCHEMA_VERSION,
                        downloaded.fullName.ifBlank { null },
                        downloaded.license?.let { licenseJson.encodeToString(TranslationLicense.serializer(), it) }
                    )
                )
            }
            Log.d(
                "BibleDB",
                "Version $translationId saved successfully (${downloaded.verses.size} verses, " +
                    "${downloaded.footnotes.size} footnotes, ${downloaded.skippedBookCount} book(s) skipped)"
            )
            onProgress(1f)
            Result.success(
                VersionDownloadSummary(
                    downloadedVerseCount = downloaded.verses.size,
                    downloadedChapterCount = downloaded.downloadedChapterCount,
                    skippedBookCount = downloaded.skippedBookCount
                )
            )
        } catch (e: Exception) {
            Log.e("BibleDB", "Failed to save version $translationId: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Routes to KJV_verses for "kjv", downloaded_verses for everything else.
     * KJV_verses has no rich_content column (it's a separate bundled schema, never
     * touched by the helloao download path), so it's selected as a literal NULL to
     * keep the cursor shape identical either way.
     */
    fun getVersesByChapter(context: Context, bookId: Int, chNum: Int, version: String): List<BibleVerse> {
        val db = getDatabase(context)

        val (table, richContentColumn, versionClause) = if (version == "kjv") {
            Triple("KJV_verses", "NULL", "")
        } else {
            Triple("downloaded_verses", "rich_content", "AND version = ?")
        }

        val args = if (version == "kjv") {
            arrayOf(bookId.toString(), chNum.toString())
        } else {
            arrayOf(bookId.toString(), chNum.toString(), version)
        }

        val cursor = db.rawQuery(
            "SELECT id, text, $richContentColumn, book_id, chapter, verse FROM $table " +
                "WHERE book_id = ? AND chapter = ? $versionClause ORDER BY verse",
            args
        )

        val verses = mutableListOf<BibleVerse>()
        while (cursor.moveToNext()) {
            verses.add(
                BibleVerse(
                    id = cursor.getInt(0),
                    text = cursor.getString(1),
                    richContent = decodeVerseContentOrNull(if (cursor.isNull(2)) null else cursor.getString(2)),
                    bookId = cursor.getInt(3),
                    chapter = cursor.getInt(4),
                    verse = cursor.getInt(5)
                )
            )
        }
        cursor.close()
        return verses
    }

    /**
     * Footnotes for one chapter of a downloaded (non-KJV) version. KJV has no
     * footnote table at all — it's the bundled asset DB, never touched by the
     * helloao path — so this simply returns empty for "kjv" rather than querying.
     */
    fun getFootnotesForChapter(context: Context, bookId: Int, chNum: Int, version: String): List<Footnote> {
        if (version == "kjv") return emptyList()
        val db = getDatabase(context)

        val cursor = db.rawQuery(
            "SELECT note_id, verse, caller, text FROM downloaded_footnotes " +
                "WHERE version = ? AND book_id = ? AND chapter = ? ORDER BY note_id",
            arrayOf(version, bookId.toString(), chNum.toString())
        )

        val footnotes = mutableListOf<Footnote>()
        cursor.use {
            while (it.moveToNext()) {
                footnotes.add(
                    Footnote(
                        noteId = it.getInt(0),
                        verse = it.getInt(1),
                        caller = if (it.isNull(2)) null else it.getString(2),
                        text = it.getString(3)
                    )
                )
            }
        }
        return footnotes
    }

    /**
     * Book names in [versionId]'s own language, keyed by book_id (1-66). Empty for "kjv"
     * (bundled, English-only — BibleBooks' hardcoded names already cover it) and for any
     * version downloaded before this table existed, in which case the caller falls back
     * to BibleBooks' English names.
     */
    fun getBookNames(context: Context, versionId: String): Map<Int, String> {
        if (versionId == "kjv") return emptyMap()
        val db = getDatabase(context)
        val cursor = db.rawQuery(
            "SELECT book_id, name FROM downloaded_book_names WHERE version = ?",
            arrayOf(versionId)
        )
        val names = mutableMapOf<Int, String>()
        cursor.use {
            while (it.moveToNext()) {
                names[it.getInt(0)] = it.getString(1)
            }
        }
        return names
    }

    /**
     * Chapter/verse structure for [versionId], as bookId -> (chapter -> verseCount).
     * Empty for "kjv" and for any version downloaded before this table existed, in
     * which case the caller falls back to BibleBooks' hardcoded (KJV-based) structure.
     * A book's chapter count is just the size of its inner map — there's no separate
     * "total chapters" row to keep in sync.
     */
    fun getChapterStructure(context: Context, versionId: String): Map<Int, Map<Int, Int>> {
        if (versionId == "kjv") return emptyMap()
        val db = getDatabase(context)
        val cursor = db.rawQuery(
            "SELECT book_id, chapter, verse_count FROM downloaded_chapter_info WHERE version = ?",
            arrayOf(versionId)
        )
        val structure = mutableMapOf<Int, MutableMap<Int, Int>>()
        cursor.use {
            while (it.moveToNext()) {
                val bookId = it.getInt(0)
                structure.getOrPut(bookId) { mutableMapOf() }[it.getInt(1)] = it.getInt(2)
            }
        }
        return structure
    }

    private fun verseTable(version: String) = if (version == "kjv") "KJV_verses" else "downloaded_verses"

    /**
     * The WHERE clause and arguments shared by [hasSearchMatch] and [searchVerses]: every term of
     * [query] must be in the verse's `search_text` as [SearchTerm] says, at the start of a word in
     * most languages (#95). [SPACED_SEARCH_TEXT] puts a space on each side so a verse's first and
     * last words count too. Needles hold only letters, digits and spaces, so never a LIKE wildcard.
     *
     * A plain `LIKE '%love%'` runs first and the word-start check only on the verses it lets
     * through: SQLite skips ahead to a pattern's first letter, so "%love%" is fast, while
     * "% love%" stops at every space, and building the spaced text for every verse tripled the
     * time to search the KJV.
     *
     * Null if the query has nothing searchable in it. Each table holds one row per verse
     * (downloaded_verses is UNIQUE on it, and the KJV asset has 31,102 rows for 31,102 verses),
     * so rows are matched directly instead of grouped into verses first.
     */
    private fun searchCondition(query: SearchQuery, version: String): Pair<String, Array<String>>? {
        if (query.terms.isEmpty()) return null
        val isKjv = version == "kjv"
        val conditions = buildList {
            if (!isKjv) add("version = ?")
            query.terms.forEach { add(if (it.ignoresSpaces) "$UNSPACED_SEARCH_TEXT LIKE ?" else "search_text LIKE ? AND $SPACED_SEARCH_TEXT LIKE ?") }
        }.joinToString(" AND ")
        val args = buildList {
            if (!isKjv) add(version)
            query.terms.forEach {
                if (!it.ignoresSpaces) add("%${it.needle.trim()}%")
                add("%${it.needle}%")
            }
        }.toTypedArray()
        return conditions to args
    }

    private const val SPACED_SEARCH_TEXT = "(' ' || search_text || ' ')"
    private const val UNSPACED_SEARCH_TEXT = "REPLACE(search_text, ' ', '')"

    /**
     * Ranks search results: 0 for a verse with every word of [query] as a whole word, 1 for the
     * rest, which only have words starting with them. So "amor" lists its verses about love
     * before those about the Amorites ("amorreus"), and Bible order applies within each group (#95).
     */
    private fun wholeWordRank(query: SearchQuery): Pair<String, Array<String>> {
        val condition = query.terms.joinToString(" AND ") { "${if (it.ignoresSpaces) UNSPACED_SEARCH_TEXT else SPACED_SEARCH_TEXT} LIKE ?" }
        return "CASE WHEN $condition THEN 0 ELSE 1 END" to query.terms.map { "%${it.wholeNeedle}%" }.toTypedArray()
    }

    /**
     * Fills in [version]'s missing `search_text` ahead of its first search, from the background
     * when a version is opened, so neither Search nor its suggestion checks wait for it.
     */
    suspend fun prepareSearch(context: Context, version: String) = withContext(Dispatchers.IO) {
        ensureSearchText(getDatabase(context), version)
    }

    /**
     * Whether a word search for [query] would find anything in [version], matched exactly as
     * [searchVerses] matches, with LIMIT 1 so it's cheap enough to run for each Search
     * suggestion (#88). A Chinese suggestion must also be written in the version's own script:
     * search finds "爱" and "愛" in every Chinese Bible (#96), but the chip should show the one
     * the reader sees in the text. A phrase must be there as a phrase, as its example promises (#648).
     */
    suspend fun hasSearchMatch(context: Context, query: String, version: String): Boolean = withContext(Dispatchers.IO) {
        val db = getDatabase(context)
        val words = SearchQuery.parse(query)
        var (conditions, args) = searchCondition(words.asPhrase ?: words, version) ?: return@withContext false
        if (query.isWrittenWithoutSpaces()) {
            conditions += " AND text LIKE ?"
            args += "%${query.trim()}%"
        }
        ensureSearchText(db, version)
        db.rawQuery("SELECT 1 FROM ${verseTable(version)} WHERE $conditions LIMIT 1", args).use { it.moveToFirst() }
    }

    /**
     * Every verse matching [query], best matches first ([wholeWordRank]). All of them, not a first
     * page: Search shows how many there are and where in the Bible they fall (#596), and a cap
     * filled up by Genesis to Psalms left its New Testament filter empty. [limit] is for the
     * licensed versions, whose terms cap what one screen lists.
     */
    suspend fun searchVerses(query: String, version: String, limit: Int? = null): List<VerseUI> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()

        val db = dbInstance ?: throw IllegalStateException("DB not initialized")
        val words = SearchQuery.parse(query)
        val (conditions, args) = searchCondition(words, version) ?: return@withContext emptyList()
        val (rank, rankArgs) = wholeWordRank(words)

        try {
            ensureSearchText(db, version)
            val cursor = db.rawQuery(
                """
                SELECT book_id, chapter, verse, text
                FROM ${verseTable(version)}
                WHERE $conditions
                ORDER BY $rank, book_id, chapter, verse
                ${if (limit != null) "LIMIT $limit" else ""}
                """.trimIndent(),
                args + rankArgs
            )

            val results = mutableListOf<VerseUI>()
            cursor.use {
                while (it.moveToNext()) {
                    // Typing on cancels this search: don't read thousands of rows ("th") for nothing.
                    ensureActive()
                    results.add(
                        VerseUI(
                            id = "${it.getInt(0)}_${it.getInt(1)}_${it.getInt(2)}".hashCode(),
                            text = it.getString(3),
                            bookId = it.getInt(0),
                            chapter = it.getInt(1),
                            verse = it.getInt(2),
                            isUserVerse = false,
                            isHighlighted = false,
                            highlightColor = 0x00000000
                        )
                    )
                }
            }
            results
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Rethrown so the Search screen can show an error instead of a misleading "no results".
            Log.e("BibleDB", "Search error: ${e.message}")
            throw e
        }
    }

    // ---- Highlights & Notes (local-first; see ensureUserContentTables) ----

    private fun lastInsertRowId(db: SQLiteDatabase): Long =
        db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getLong(0)
        }

    private const val HIGHLIGHT_COLUMNS =
        "local_id, remote_id, version_id, verses_json, color, created_at, updated_at, deleted_at, sync_status"

    private fun cursorToHighlight(cursor: Cursor): Highlight = Highlight(
        localId = cursor.getLong(0),
        remoteId = if (cursor.isNull(1)) null else cursor.getString(1),
        versionId = cursor.getString(2),
        verses = decodeVerseLocationsOrEmpty(cursor.getString(3)),
        color = cursor.getInt(4),
        createdAt = cursor.getString(5),
        updatedAt = cursor.getString(6),
        deletedAt = if (cursor.isNull(7)) null else cursor.getString(7),
        syncStatus = SyncStatus.fromStored(cursor.getString(8))
    )

    /** Saves locally right away (PENDING) — no account or network required; Phase E's sync worker pushes it later. */
    fun insertHighlight(context: Context, versionId: String, verses: List<VerseLocationDto>, color: Int): Highlight {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.execSQL(
            """
            INSERT INTO highlights (version_id, verses_json, color, created_at, updated_at, sync_status)
            VALUES (?, ?, ?, ?, ?, 'PENDING')
            """.trimIndent(),
            arrayOf(versionId, verses.encodeVerseLocationsToJson(), color, now, now)
        )
        return Highlight(lastInsertRowId(db), null, versionId, verses, color, now, now, null, SyncStatus.PENDING)
    }

    /** Recoloring is the only post-creation edit for a highlight (contract decision 14). */
    fun recolorHighlight(context: Context, localId: Long, color: Int) {
        val db = getDatabase(context)
        db.execSQL(
            "UPDATE highlights SET color = ?, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ?",
            arrayOf(color, isoTimestampNow(), localId)
        )
    }

    /** Soft delete, mirroring the server's tombstone model — the row stays until it's pushed. */
    fun softDeleteHighlight(context: Context, localId: Long) {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.execSQL(
            "UPDATE highlights SET deleted_at = ?, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ?",
            arrayOf(now, now, localId)
        )
    }

    /** Undo for [softDeleteHighlight]: clears the tombstone and re-queues the row for sync. If a
     *  sync already purged the row (pushed delete → [purgeHighlight]) there's nothing to clear, so
     *  it's re-created from [highlight] instead — same verses/color, new local id. */
    fun restoreHighlight(context: Context, highlight: Highlight) {
        val db = getDatabase(context)
        val restored = db.compileStatement(
            "UPDATE highlights SET deleted_at = NULL, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ? AND deleted_at IS NOT NULL"
        ).use { statement ->
            statement.bindString(1, isoTimestampNow())
            statement.bindLong(2, highlight.localId)
            statement.executeUpdateDelete() > 0
        }
        if (!restored) insertHighlight(context, highlight.versionId, highlight.verses, highlight.color)
    }

    /** Active highlights covering any verse in [bookId]/[chapter] — same "any entry matches" filter as the
     *  server's query params (contract decision 15), applied locally for rendering the reading view. */
    fun getHighlightsForChapter(context: Context, bookId: Int, chapter: Int): List<Highlight> =
        getDatabase(context).rawQuery("SELECT $HIGHLIGHT_COLUMNS FROM highlights WHERE deleted_at IS NULL", null)
            .use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToHighlight(cursor) else null }.toList() }
            .filter { highlight -> highlight.verses.any { it.bookId == bookId && it.chapter == chapter } }

    /** All active highlights, most recently created first — for the Library screen. */
    fun getAllActiveHighlights(context: Context): List<Highlight> =
        getDatabase(context).rawQuery(
            "SELECT $HIGHLIGHT_COLUMNS FROM highlights WHERE deleted_at IS NULL ORDER BY created_at DESC",
            null
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToHighlight(cursor) else null }.toList() }

    /** Every row (active or soft-deleted) still needing a push — the sync worker's queue (Phase E). */
    fun getPendingHighlights(context: Context): List<Highlight> =
        getDatabase(context).rawQuery(
            "SELECT $HIGHLIGHT_COLUMNS FROM highlights WHERE sync_status = 'PENDING'",
            null
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToHighlight(cursor) else null }.toList() }

    private const val NOTE_COLUMNS =
        "local_id, remote_id, version_id, verses_json, text, created_at, updated_at, deleted_at, sync_status"

    private fun cursorToNote(cursor: Cursor): Note = Note(
        localId = cursor.getLong(0),
        remoteId = if (cursor.isNull(1)) null else cursor.getString(1),
        versionId = cursor.getString(2),
        verses = decodeVerseLocationsOrEmpty(cursor.getString(3)),
        text = cursor.getString(4),
        createdAt = cursor.getString(5),
        updatedAt = cursor.getString(6),
        deletedAt = if (cursor.isNull(7)) null else cursor.getString(7),
        syncStatus = SyncStatus.fromStored(cursor.getString(8))
    )

    fun insertNote(context: Context, versionId: String, verses: List<VerseLocationDto>, text: String): Note {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.execSQL(
            """
            INSERT INTO notes (version_id, verses_json, text, created_at, updated_at, sync_status)
            VALUES (?, ?, ?, ?, ?, 'PENDING')
            """.trimIndent(),
            arrayOf(versionId, verses.encodeVerseLocationsToJson(), text, now, now)
        )
        return Note(lastInsertRowId(db), null, versionId, verses, text, now, now, null, SyncStatus.PENDING)
    }

    /** Both the verse list and text are editable in place for notes (contract decision 14). */
    fun updateNote(context: Context, localId: Long, verses: List<VerseLocationDto>, text: String) {
        val db = getDatabase(context)
        db.execSQL(
            "UPDATE notes SET verses_json = ?, text = ?, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ?",
            arrayOf(verses.encodeVerseLocationsToJson(), text, isoTimestampNow(), localId)
        )
    }

    fun softDeleteNote(context: Context, localId: Long) {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.execSQL(
            "UPDATE notes SET deleted_at = ?, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ?",
            arrayOf(now, now, localId)
        )
    }

    /** Undo for [softDeleteNote] — see [restoreHighlight]. */
    fun restoreNote(context: Context, note: Note) {
        val db = getDatabase(context)
        val restored = db.compileStatement(
            "UPDATE notes SET deleted_at = NULL, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ? AND deleted_at IS NOT NULL"
        ).use { statement ->
            statement.bindString(1, isoTimestampNow())
            statement.bindLong(2, note.localId)
            statement.executeUpdateDelete() > 0
        }
        if (!restored) insertNote(context, note.versionId, note.verses, note.text)
    }

    /** Opened directly by a note's own editor screen, not just from an already-loaded list (contract's note-detail rationale). */
    fun getNoteById(context: Context, localId: Long): Note? =
        getDatabase(context).rawQuery(
            "SELECT $NOTE_COLUMNS FROM notes WHERE local_id = ? AND deleted_at IS NULL",
            arrayOf(localId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursorToNote(cursor) else null }

    fun getNotesForChapter(context: Context, bookId: Int, chapter: Int): List<Note> =
        getDatabase(context).rawQuery("SELECT $NOTE_COLUMNS FROM notes WHERE deleted_at IS NULL", null)
            .use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToNote(cursor) else null }.toList() }
            .filter { note -> note.verses.any { it.bookId == bookId && it.chapter == chapter } }

    /** All active notes, most recently created first — for the Library screen. */
    fun getAllActiveNotes(context: Context): List<Note> =
        getDatabase(context).rawQuery(
            "SELECT $NOTE_COLUMNS FROM notes WHERE deleted_at IS NULL ORDER BY created_at DESC",
            null
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToNote(cursor) else null }.toList() }

    /** Every row (active or soft-deleted) still needing a push — the sync worker's queue (Phase E). */
    fun getPendingNotes(context: Context): List<Note> =
        getDatabase(context).rawQuery(
            "SELECT $NOTE_COLUMNS FROM notes WHERE sync_status = 'PENDING'",
            null
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToNote(cursor) else null }.toList() }

    // ---- Sync support (Phase E) — see worker/SyncEngine.kt ----

    /** Runs an UPDATE/DELETE and returns how many rows it touched — [SQLiteDatabase.execSQL] can't. */
    private fun SQLiteDatabase.executeCounting(sql: String, vararg args: Any?): Int =
        compileStatement(sql).use { statement ->
            args.forEachIndexed { index, arg ->
                when (arg) {
                    null -> statement.bindNull(index + 1)
                    is String -> statement.bindString(index + 1, arg)
                    is Int -> statement.bindLong(index + 1, arg.toLong())
                    is Long -> statement.bindLong(index + 1, arg)
                    else -> error("Unsupported SQL argument: $arg")
                }
            }
            statement.executeUpdateDelete()
        }

    /**
     * After a successful create/recolor push — stamps the server's id and timestamps and clears
     * PENDING, but only if the row is unchanged since [pushedUpdatedAt] was read for the push.
     * A recolor or delete made while the request was out (#83) would otherwise be marked synced
     * without ever being sent; instead the row keeps PENDING, gets the server's id (so its next
     * push is an update or delete, not a second create), and goes out again next pass.
     */
    fun markHighlightPushed(
        context: Context,
        localId: Long,
        pushedUpdatedAt: String,
        remoteId: String,
        createdAt: String,
        updatedAt: String
    ): Boolean {
        val db = getDatabase(context)
        val marked = db.executeCounting(
            "UPDATE highlights SET remote_id = ?, created_at = ?, updated_at = ?, sync_status = 'SYNCED' WHERE local_id = ? AND updated_at = ?",
            remoteId, createdAt, updatedAt, localId, pushedUpdatedAt
        ) > 0
        if (!marked) db.executeCounting("UPDATE highlights SET remote_id = ? WHERE local_id = ?", remoteId, localId)
        return marked
    }

    /** Hard-removes a local row once its deletion has been confirmed pushed (or, for a row that
     *  was created and soft-deleted again before ever reaching the server, immediately — there's
     *  nothing to push for a row the server never saw). Unlike [softDeleteHighlight], this isn't
     *  a tombstone; nothing references a purged row afterward. If it was restored (Undo) while
     *  the delete was out, it's kept and loses its remote id instead: the server's copy is now a
     *  tombstone, so the next pass creates it again (#83). */
    fun purgeHighlight(context: Context, localId: Long, pushedUpdatedAt: String) {
        val db = getDatabase(context)
        val purged = db.executeCounting("DELETE FROM highlights WHERE local_id = ? AND updated_at = ?", localId, pushedUpdatedAt) > 0
        if (!purged) db.executeCounting("UPDATE highlights SET remote_id = NULL WHERE local_id = ?", localId)
    }

    /** The server answered 404 for this row's remote id (it isn't in this account): forget the id
     *  and keep the row PENDING, so the next pass creates it instead of retrying forever. */
    fun detachHighlight(context: Context, localId: Long) {
        getDatabase(context).executeCounting(
            "UPDATE highlights SET remote_id = NULL, sync_status = 'PENDING' WHERE local_id = ?", localId
        )
    }

    /** Removes this device's copy of a highlight the server reports as deleted (a pulled
     *  tombstone) — false if this device had no copy of it. A deletion from another device wins
     *  over an unpushed local edit to the same highlight. */
    fun deleteHighlightByRemoteId(context: Context, remoteId: String): Boolean =
        getDatabase(context).executeCounting("DELETE FROM highlights WHERE remote_id = ?", remoteId) > 0

    /** Inserts or refreshes the local copy of a highlight from the server's authoritative state —
     *  either a highlight seen for the first time (created on another device) or this device's
     *  own row, freshly confirmed. Matched by [remoteId], not local_id, since the two devices
     *  don't share local row ids. A row that's PENDING here (its push failed, or it changed
     *  mid-push) is left alone so the local change isn't lost; it's pushed next pass (#83).
     *  Returns whether anything changed, so screens only reload when they need to (#79). */
    fun upsertHighlightFromServer(
        context: Context,
        remoteId: String,
        versionId: String,
        verses: List<VerseLocationDto>,
        color: Int,
        createdAt: String,
        updatedAt: String
    ): Boolean {
        val db = getDatabase(context)
        val versesJson = verses.encodeVerseLocationsToJson()
        val existing = db.rawQuery("SELECT local_id, sync_status FROM highlights WHERE remote_id = ?", arrayOf(remoteId))
            .use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) to SyncStatus.fromStored(cursor.getString(1)) else null }
        if (existing != null) {
            val (localId, status) = existing
            if (status == SyncStatus.PENDING) return false
            return db.executeCounting(
                """
                UPDATE highlights SET version_id = ?, verses_json = ?, color = ?, created_at = ?,
                    updated_at = ?, deleted_at = NULL, sync_status = 'SYNCED'
                WHERE local_id = ? AND sync_status = 'SYNCED' AND (version_id IS NOT ? OR verses_json IS NOT ?
                    OR color IS NOT ? OR created_at IS NOT ? OR updated_at IS NOT ? OR deleted_at IS NOT NULL)
                """.trimIndent(),
                versionId, versesJson, color, createdAt, updatedAt,
                localId, versionId, versesJson, color, createdAt, updatedAt
            ) > 0
        }
        db.execSQL(
            """
            INSERT INTO highlights (remote_id, version_id, verses_json, color, created_at, updated_at, sync_status)
            VALUES (?, ?, ?, ?, ?, ?, 'SYNCED')
            """.trimIndent(),
            arrayOf(remoteId, versionId, versesJson, color, createdAt, updatedAt)
        )
        return true
    }

    /** See [markHighlightPushed] — the note equivalent. */
    fun markNotePushed(
        context: Context,
        localId: Long,
        pushedUpdatedAt: String,
        remoteId: String,
        createdAt: String,
        updatedAt: String
    ): Boolean {
        val db = getDatabase(context)
        val marked = db.executeCounting(
            "UPDATE notes SET remote_id = ?, created_at = ?, updated_at = ?, sync_status = 'SYNCED' WHERE local_id = ? AND updated_at = ?",
            remoteId, createdAt, updatedAt, localId, pushedUpdatedAt
        ) > 0
        if (!marked) db.executeCounting("UPDATE notes SET remote_id = ? WHERE local_id = ?", remoteId, localId)
        return marked
    }

    /** See [purgeHighlight] — the note equivalent. */
    fun purgeNote(context: Context, localId: Long, pushedUpdatedAt: String) {
        val db = getDatabase(context)
        val purged = db.executeCounting("DELETE FROM notes WHERE local_id = ? AND updated_at = ?", localId, pushedUpdatedAt) > 0
        if (!purged) db.executeCounting("UPDATE notes SET remote_id = NULL WHERE local_id = ?", localId)
    }

    /** See [detachHighlight] — the note equivalent. */
    fun detachNote(context: Context, localId: Long) {
        getDatabase(context).executeCounting(
            "UPDATE notes SET remote_id = NULL, sync_status = 'PENDING' WHERE local_id = ?", localId
        )
    }

    /** See [deleteHighlightByRemoteId] — the note equivalent. */
    fun deleteNoteByRemoteId(context: Context, remoteId: String): Boolean =
        getDatabase(context).executeCounting("DELETE FROM notes WHERE remote_id = ?", remoteId) > 0

    /** See [upsertHighlightFromServer] — the note equivalent (text instead of color). */
    fun upsertNoteFromServer(
        context: Context,
        remoteId: String,
        versionId: String,
        verses: List<VerseLocationDto>,
        text: String,
        createdAt: String,
        updatedAt: String
    ): Boolean {
        val db = getDatabase(context)
        val versesJson = verses.encodeVerseLocationsToJson()
        val existing = db.rawQuery("SELECT local_id, sync_status FROM notes WHERE remote_id = ?", arrayOf(remoteId))
            .use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) to SyncStatus.fromStored(cursor.getString(1)) else null }
        if (existing != null) {
            val (localId, status) = existing
            if (status == SyncStatus.PENDING) return false
            return db.executeCounting(
                """
                UPDATE notes SET version_id = ?, verses_json = ?, text = ?, created_at = ?,
                    updated_at = ?, deleted_at = NULL, sync_status = 'SYNCED'
                WHERE local_id = ? AND sync_status = 'SYNCED' AND (version_id IS NOT ? OR verses_json IS NOT ?
                    OR text IS NOT ? OR created_at IS NOT ? OR updated_at IS NOT ? OR deleted_at IS NOT NULL)
                """.trimIndent(),
                versionId, versesJson, text, createdAt, updatedAt,
                localId, versionId, versesJson, text, createdAt, updatedAt
            ) > 0
        }
        db.execSQL(
            """
            INSERT INTO notes (remote_id, version_id, verses_json, text, created_at, updated_at, sync_status)
            VALUES (?, ?, ?, ?, ?, ?, 'SYNCED')
            """.trimIndent(),
            arrayOf(remoteId, versionId, versesJson, text, createdAt, updatedAt)
        )
        return true
    }

    // ---- The Memorize list (#362) — synced like highlights; see worker/SyncEngine.kt ----

    private const val MEMORY_VERSE_COLUMNS =
        "local_id, remote_id, version_id, book_id, chapter, verse_start, verse_end, status, level, next_review_at, " +
            "last_practiced_at, correct_streak, memorized_at, progress_at, created_at, updated_at, deleted_at, sync_status, " +
            "daily_day, daily_passed"

    private fun Cursor.stringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)

    private fun cursorToMemoryVerse(cursor: Cursor): MemoryVerse = MemoryVerse(
        localId = cursor.getLong(0),
        remoteId = cursor.stringOrNull(1),
        versionId = cursor.getString(2),
        bookId = cursor.getInt(3),
        chapter = cursor.getInt(4),
        verseStart = cursor.getInt(5),
        verseEnd = cursor.getInt(6),
        status = MemoryStatus.fromStored(cursor.getString(7)),
        level = cursor.getInt(8),
        nextReviewAt = cursor.stringOrNull(9),
        lastPracticedAt = cursor.stringOrNull(10),
        correctStreak = cursor.getInt(11),
        memorizedAt = cursor.stringOrNull(12),
        progressAt = cursor.stringOrNull(13),
        createdAt = cursor.getString(14),
        updatedAt = cursor.getString(15),
        deletedAt = cursor.stringOrNull(16),
        syncStatus = SyncStatus.fromStored(cursor.getString(17)),
        dailyDay = cursor.stringOrNull(18),
        dailyPassed = cursor.getInt(19) != 0
    )

    private fun SQLiteDatabase.queryMemoryVerses(where: String, vararg args: String): List<MemoryVerse> =
        rawQuery("SELECT $MEMORY_VERSE_COLUMNS FROM memory_verses WHERE $where", args)
            .use { cursor -> generateSequence { if (cursor.moveToNext()) cursorToMemoryVerse(cursor) else null }.toList() }

    /** Saves a new passage locally (NEW, PENDING); the sync pass pushes it when signed in. */
    fun insertMemoryVerse(context: Context, versionId: String, passage: MemoryPassage): MemoryVerse {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.execSQL(
            """
            INSERT INTO memory_verses (version_id, book_id, chapter, verse_start, verse_end, created_at, updated_at, sync_status)
            VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING')
            """.trimIndent(),
            arrayOf(versionId, passage.bookId, passage.chapter, passage.verseStart, passage.verseEnd, now, now)
        )
        return MemoryVerse(
            localId = lastInsertRowId(db), remoteId = null, versionId = versionId, bookId = passage.bookId,
            chapter = passage.chapter, verseStart = passage.verseStart, verseEnd = passage.verseEnd,
            createdAt = now, updatedAt = now
        )
    }

    /** The active passage covering exactly [passage]'s verses, in any version, or null. */
    fun findActiveMemoryVerse(context: Context, passage: MemoryPassage): MemoryVerse? =
        getDatabase(context).queryMemoryVerses(
            "deleted_at IS NULL AND book_id = ? AND chapter = ? AND verse_start = ? AND verse_end = ?",
            passage.bookId.toString(), passage.chapter.toString(), passage.verseStart.toString(), passage.verseEnd.toString()
        ).firstOrNull()

    /** Every active passage — for Library's Memorize tab, which sorts them itself. */
    fun getAllActiveMemoryVerses(context: Context): List<MemoryVerse> =
        getDatabase(context).queryMemoryVerses("deleted_at IS NULL ORDER BY created_at DESC")

    /**
     * Records new practice progress (for the games, #363), stamped now as [MemoryVerse.progressAt]
     * so the server can tell it from an older device's (decision 21).
     */
    fun updateMemoryProgress(context: Context, localId: Long, progress: MemoryProgressDto) {
        val now = isoTimestampNow()
        getDatabase(context).executeCounting(
            """
            UPDATE memory_verses SET status = ?, level = ?, next_review_at = ?, last_practiced_at = ?, correct_streak = ?,
                memorized_at = ?, progress_at = ?, updated_at = ?, sync_status = 'PENDING'
            WHERE local_id = ?
            """.trimIndent(),
            progress.status, progress.level, progress.nextReviewAt, progress.lastPracticedAt, progress.correctStreak,
            progress.memorizedAt, now, now, localId
        )
    }

    /**
     * Records that a passage is today's verse ([dailyDay], an ISO date) or has passed since
     * ([dailyPassed]) (#583), for the next push. Not stamped as new progress: the server merges
     * this pair on its own (api_contract.md decision 23), so a pick made before a pull can't
     * replace newer progress from another device.
     */
    fun updateMemoryDaily(context: Context, localId: Long, dailyDay: String, dailyPassed: Boolean) {
        val now = isoTimestampNow()
        getDatabase(context).executeCounting(
            """
            UPDATE memory_verses SET daily_day = ?, daily_passed = ?, updated_at = ?, sync_status = 'PENDING'
            WHERE local_id = ?
            """.trimIndent(),
            dailyDay, if (dailyPassed) 1 else 0, now, localId
        )
    }

    /** Soft delete, like [softDeleteHighlight]. */
    fun softDeleteMemoryVerse(context: Context, localId: Long) {
        val now = isoTimestampNow()
        getDatabase(context).executeCounting(
            "UPDATE memory_verses SET deleted_at = ?, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ?",
            now, now, localId
        )
    }

    /** Undo for [softDeleteMemoryVerse] — see [restoreHighlight]. A passage re-created after a
     *  sync already purged it keeps its progress. */
    fun restoreMemoryVerse(context: Context, verse: MemoryVerse) {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        val restored = db.executeCounting(
            "UPDATE memory_verses SET deleted_at = NULL, updated_at = ?, sync_status = 'PENDING' WHERE local_id = ? AND deleted_at IS NOT NULL",
            now, verse.localId
        ) > 0
        if (restored) return
        val progress = verse.progress
        db.executeCounting(
            """
            INSERT INTO memory_verses (version_id, book_id, chapter, verse_start, verse_end, status, level, next_review_at,
                last_practiced_at, correct_streak, memorized_at, progress_at, created_at, updated_at, sync_status,
                daily_day, daily_passed)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)
            """.trimIndent(),
            verse.versionId, verse.bookId, verse.chapter, verse.verseStart, verse.verseEnd, progress.status, progress.level,
            progress.nextReviewAt, progress.lastPracticedAt, progress.correctStreak, progress.memorizedAt, progress.progressAt,
            verse.createdAt, now, progress.dailyDay, if (progress.dailyPassed) 1 else 0
        )
    }

    /** Every row (active or soft-deleted) still needing a push. */
    fun getPendingMemoryVerses(context: Context): List<MemoryVerse> =
        getDatabase(context).queryMemoryVerses("sync_status = 'PENDING'")

    /** See [SyncLocalStore.markMemoryVersePushed][com.application.bibleapp.worker.SyncLocalStore.markMemoryVersePushed]. */
    fun markMemoryVersePushed(context: Context, localId: Long, pushedUpdatedAt: String, dto: MemoryVerseResponseDto): Boolean {
        val db = getDatabase(context)
        val duplicate = db.queryMemoryVerses("remote_id = ? AND local_id != ?", dto.id, localId.toString()).isNotEmpty()
        if (duplicate) {
            db.executeCounting("DELETE FROM memory_verses WHERE local_id = ?", localId)
            return false
        }
        val p = dto.progress
        val marked = db.executeCounting(
            """
            UPDATE memory_verses SET remote_id = ?, version_id = ?, status = ?, level = ?, next_review_at = ?,
                last_practiced_at = ?, correct_streak = ?, memorized_at = ?, progress_at = ?, created_at = ?,
                updated_at = ?, daily_day = ?, daily_passed = ?, sync_status = 'SYNCED'
            WHERE local_id = ? AND updated_at = ?
            """.trimIndent(),
            dto.id, dto.versionId, p.status, p.level, p.nextReviewAt, p.lastPracticedAt, p.correctStreak, p.memorizedAt,
            p.progressAt, dto.createdAt, dto.updatedAt, p.dailyDay, if (p.dailyPassed) 1 else 0, localId, pushedUpdatedAt
        ) > 0
        if (!marked) db.executeCounting("UPDATE memory_verses SET remote_id = ? WHERE local_id = ?", dto.id, localId)
        return marked
    }

    /** See [purgeHighlight] — the Memorize equivalent. */
    fun purgeMemoryVerse(context: Context, localId: Long, pushedUpdatedAt: String) {
        val db = getDatabase(context)
        val purged = db.executeCounting("DELETE FROM memory_verses WHERE local_id = ? AND updated_at = ?", localId, pushedUpdatedAt) > 0
        if (!purged) db.executeCounting("UPDATE memory_verses SET remote_id = NULL WHERE local_id = ?", localId)
    }

    /** See [detachHighlight] — the Memorize equivalent. */
    fun detachMemoryVerse(context: Context, localId: Long) {
        getDatabase(context).executeCounting(
            "UPDATE memory_verses SET remote_id = NULL, sync_status = 'PENDING' WHERE local_id = ?", localId
        )
    }

    /** See [deleteHighlightByRemoteId] — the Memorize equivalent. */
    fun deleteMemoryVerseByRemoteId(context: Context, remoteId: String): Boolean =
        getDatabase(context).executeCounting("DELETE FROM memory_verses WHERE remote_id = ?", remoteId) > 0

    /** See [upsertHighlightFromServer]: the server's copy replaces a SYNCED row here (the server
     *  keeps the newest progress, decision 21); a PENDING one is left for its own push. */
    fun upsertMemoryVerseFromServer(context: Context, dto: MemoryVerseResponseDto): Boolean {
        val db = getDatabase(context)
        val existing = db.queryMemoryVerses("remote_id = ?", dto.id).firstOrNull()
        if (existing != null && (existing.syncStatus == SyncStatus.PENDING || existing.matchesServer(dto))) return false
        val p = dto.progress
        if (existing != null) {
            return db.executeCounting(
                """
                UPDATE memory_verses SET version_id = ?, book_id = ?, chapter = ?, verse_start = ?, verse_end = ?, status = ?,
                    level = ?, next_review_at = ?, last_practiced_at = ?, correct_streak = ?, memorized_at = ?, progress_at = ?,
                    created_at = ?, updated_at = ?, daily_day = ?, daily_passed = ?, deleted_at = NULL, sync_status = 'SYNCED'
                WHERE local_id = ? AND sync_status = 'SYNCED'
                """.trimIndent(),
                dto.versionId, dto.bookId, dto.chapter, dto.verseStart, dto.verseEnd, p.status, p.level, p.nextReviewAt,
                p.lastPracticedAt, p.correctStreak, p.memorizedAt, p.progressAt, dto.createdAt, dto.updatedAt,
                p.dailyDay, if (p.dailyPassed) 1 else 0, existing.localId
            ) > 0
        }
        db.executeCounting(
            """
            INSERT INTO memory_verses (remote_id, version_id, book_id, chapter, verse_start, verse_end, status, level,
                next_review_at, last_practiced_at, correct_streak, memorized_at, progress_at, created_at, updated_at, sync_status,
                daily_day, daily_passed)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SYNCED', ?, ?)
            """.trimIndent(),
            dto.id, dto.versionId, dto.bookId, dto.chapter, dto.verseStart, dto.verseEnd, p.status, p.level, p.nextReviewAt,
            p.lastPracticedAt, p.correctStreak, p.memorizedAt, p.progressAt, dto.createdAt, dto.updatedAt,
            p.dailyDay, if (p.dailyPassed) 1 else 0
        )
        return true
    }

    /** Highlights, notes and Memorize passages not yet on the server — what signing out would lose (#81). A row
     *  created and deleted again before it was ever pushed doesn't count: there's nothing to lose. */
    fun countPendingChanges(context: Context): Int {
        val db = getDatabase(context)
        val pendingClause = "sync_status = 'PENDING' AND NOT (deleted_at IS NOT NULL AND remote_id IS NULL)"
        return listOf("highlights", "notes", "memory_verses").sumOf { table ->
            db.rawQuery("SELECT COUNT(*) FROM $table WHERE $pendingClause", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
        }
    }

    // ---- Bible Helper conversations (#127) — see data/repository/AiHelperRepository.kt ----

    fun insertAiConversation(context: Context, title: String): AiConversation {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        val id = db.compileStatement("INSERT INTO ai_conversations (title, created_at, updated_at) VALUES (?, ?, ?)")
            .use { statement ->
                statement.bindString(1, title)
                statement.bindString(2, now)
                statement.bindString(3, now)
                statement.executeInsert()
            }
        return AiConversation(id, title, now, now)
    }

    /** Saves a question or answer and moves its conversation to the top of the list. */
    fun insertAiMessage(
        context: Context,
        conversationId: Long,
        role: AiRole,
        content: String,
        crisis: Boolean = false,
        promptVersion: String? = null,
        passage: AiQuestionPassage? = null
    ): AiMessage {
        val db = getDatabase(context)
        val now = isoTimestampNow()
        db.beginTransaction()
        try {
            val id = db.compileStatement(
                "INSERT INTO ai_messages (conversation_id, role, content, crisis, prompt_version, created_at, " +
                    "passage_label, passage_reference, passage_text, passage_licensed_version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
            ).use { statement ->
                statement.bindLong(1, conversationId)
                statement.bindString(2, role.stored)
                statement.bindString(3, content)
                statement.bindLong(4, if (crisis) 1 else 0)
                if (promptVersion == null) statement.bindNull(5) else statement.bindString(5, promptVersion)
                statement.bindString(6, now)
                if (passage == null) {
                    statement.bindNull(7)
                    statement.bindNull(8)
                    statement.bindNull(9)
                } else {
                    statement.bindString(7, passage.label)
                    statement.bindString(8, passage.reference)
                    statement.bindString(9, passage.text)
                }
                val licensed = passage?.licensedVersionId
                if (licensed == null) statement.bindNull(10) else statement.bindString(10, licensed)
                statement.executeInsert()
            }
            db.execSQL("UPDATE ai_conversations SET updated_at = ? WHERE id = ?", arrayOf(now, conversationId))
            db.setTransactionSuccessful()
            return AiMessage(id, conversationId, role, content, crisis, promptVersion, now, passage)
        } finally {
            db.endTransaction()
        }
    }

    /** Most recently used first — for the conversation list (#128). */
    fun getAiConversations(context: Context): List<AiConversation> =
        getDatabase(context).rawQuery(
            "SELECT id, title, created_at, updated_at FROM ai_conversations ORDER BY updated_at DESC, id DESC",
            null
        ).use { cursor ->
            generateSequence {
                if (cursor.moveToNext()) {
                    AiConversation(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getString(3))
                } else {
                    null
                }
            }.toList()
        }

    /** Oldest first, in the order they were saved. */
    fun getAiMessages(context: Context, conversationId: Long): List<AiMessage> =
        getDatabase(context).rawQuery(
            "SELECT id, conversation_id, role, content, crisis, prompt_version, created_at, " +
                "passage_label, passage_reference, passage_text, passage_licensed_version FROM ai_messages WHERE conversation_id = ? ORDER BY id",
            arrayOf(conversationId.toString())
        ).use { cursor ->
            generateSequence {
                if (cursor.moveToNext()) {
                    AiMessage(
                        id = cursor.getLong(0),
                        conversationId = cursor.getLong(1),
                        role = AiRole.fromStored(cursor.getString(2)),
                        content = cursor.getString(3),
                        crisis = cursor.getInt(4) != 0,
                        promptVersion = if (cursor.isNull(5)) null else cursor.getString(5),
                        createdAt = cursor.getString(6),
                        // All three or none: a passage is saved whole (#281).
                        passage = if (cursor.isNull(7) || cursor.isNull(8) || cursor.isNull(9)) {
                            null
                        } else {
                            AiQuestionPassage(
                                label = cursor.getString(7),
                                reference = cursor.getString(8),
                                text = cursor.getString(9),
                                licensedVersionId = if (cursor.isNull(10)) null else cursor.getString(10)
                            )
                        }
                    )
                } else {
                    null
                }
            }.toList()
        }

    /** Stores why [conversationId]'s last question has no answer ([kind], null once answered) and
     *  when that reason ends, in epoch milliseconds (#271). */
    fun setAiConversationFailure(context: Context, conversationId: Long, kind: String?, resetsAtMillis: Long?) {
        getDatabase(context).execSQL(
            "UPDATE ai_conversations SET failure = ?, failure_resets_at = ? WHERE id = ?",
            arrayOf(kind, resetsAtMillis, conversationId)
        )
    }

    /** What [setAiConversationFailure] stored: the kind and its end, or null when there's none. */
    fun getAiConversationFailure(context: Context, conversationId: Long): Pair<String, Long?>? =
        getDatabase(context).rawQuery(
            "SELECT failure, failure_resets_at FROM ai_conversations WHERE id = ?",
            arrayOf(conversationId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                cursor.getString(0) to (if (cursor.isNull(1)) null else cursor.getLong(1))
            } else {
                null
            }
        }

    fun deleteAiConversation(context: Context, conversationId: Long) {
        val db = getDatabase(context)
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM ai_messages WHERE conversation_id = ?", arrayOf(conversationId))
            db.execSQL("DELETE FROM ai_conversations WHERE id = ?", arrayOf(conversationId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---- Account changes (#81) — see BibleRepository.removeAccountContent/adoptContentOwner ----

    /** Signing out removes the account's highlights and notes from this device; they're safe on
     *  the server and come back on the next sign-in. Bible Helper conversations go too, for good:
     *  they were only ever on this phone (#127). */
    fun deleteAllUserContent(context: Context) = deleteAllUserContent(getDatabase(context))

    internal fun deleteAllUserContent(db: SQLiteDatabase) {
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM highlights")
            db.execSQL("DELETE FROM notes")
            db.execSQL("DELETE FROM memory_verses")
            if (BuildConfig.AI_HELPER_ENABLED) deleteAllAiConversations(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Signing into a different account than the one this device's content was synced with:
     *  removes everything that came from (or went to) the old account, keeping only items made
     *  here that were never uploaded anywhere. Every Bible Helper conversation belongs to the old
     *  account, since asking needs an account (#127). */
    fun deleteContentSyncedToAnAccount(context: Context) = deleteContentSyncedToAnAccount(getDatabase(context))

    internal fun deleteContentSyncedToAnAccount(db: SQLiteDatabase) {
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM highlights WHERE remote_id IS NOT NULL")
            db.execSQL("DELETE FROM notes WHERE remote_id IS NOT NULL")
            db.execSQL("DELETE FROM memory_verses WHERE remote_id IS NOT NULL")
            if (BuildConfig.AI_HELPER_ENABLED) deleteAllAiConversations(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun deleteAllAiConversations(db: SQLiteDatabase) {
        db.execSQL("DELETE FROM ai_messages")
        db.execSQL("DELETE FROM ai_conversations")
    }
}

/** A version download was refused because the device is offline. The UI shows its own,
 *  translated message for it; [message] is for logs. */
class NoInternetException : IOException("No internet connection")

/** A version downloaded fine but held no usable verses. */
class NoContentException : IOException("No content is available for this translation")
