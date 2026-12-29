package com.application.bibleapp.data.local

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.application.bibleapp.data.model.StudyArticle
import com.application.bibleapp.data.model.StudyArticleKind
import com.application.bibleapp.data.model.StudyArticleSummary
import com.application.bibleapp.data.model.StudyBookIntro
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyFile
import com.application.bibleapp.data.model.StudyNote
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.data.remote.HttpClientProvider
import com.application.bibleapp.data.remote.offlineOr
import com.application.bibleapp.utils.NetworkUtils
import io.ktor.client.plugins.timeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlin.coroutines.coroutineContext

/** One language's notes, for the study notes sheet and About this book (#487, #613); a fake stands in for it in tests. */
interface StudyNotesSource {
    fun isDownloaded(): Boolean

    /** Downloads the notes once; [onProgress] gets 0–1. Throws [NoInternetException] offline. */
    suspend fun download(onProgress: (Float) -> Unit)

    /** Every note on any verse of [chapter], including notes on several chapters. */
    suspend fun notesTouching(bookId: Int, chapter: Int): List<StudyNote>
    suspend fun note(id: Long): StudyNote?
    suspend fun article(id: Long): StudyArticle?

    /** Articles set on any verse of [chapter]. */
    suspend fun articlesTouching(bookId: Int, chapter: Int): List<StudyArticle>

    /** Articles set in [bookId] first, then those whose further-study list names it. */
    suspend fun articlesForBook(bookId: Int): List<StudyArticleSummary>
    suspend fun intro(bookId: Int): StudyBookIntro?

    /** Frees the file handle; the next read opens it again. */
    fun close() {}
}

/** The file on the phone isn't a study notes file the app can read: it's removed, to download again. */
class StudyNotesUnreadableException(cause: Throwable) : IOException("Study notes file can't be read", cause)

/**
 * One language's downloaded study notes: one read-only SQLite file in the app's own storage,
 * fetched once from GitHub (free; no account, no key, nothing about the reader sent), each file
 * checked against its SHA-256 before it's used.
 *
 * English is the app's own file of Tyndale's notes (#487). The others come from Aquifer's releases
 * as they published them (#613), and are turned into the same kind of database here on the phone,
 * so the app never hosts a copy.
 */
class StudyNotesStore(context: Context, private val edition: StudyEdition) : StudyNotesSource {

    private val appContext = context.applicationContext
    private val folder = File(appContext.filesDir, "study_notes")
    private val file = File(folder, databaseName(edition))
    private val lock = Mutex()
    private var database: SQLiteDatabase? = null

    override fun isDownloaded(): Boolean = file.isFile

    override suspend fun download(onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (file.isFile) return@withLock
            if (!NetworkUtils.isOnline(appContext)) throw NoInternetException()
            folder.mkdirs()
            val unpacked = File(folder, "${file.name}.part")
            val fetched = edition.files.associateWith { File(folder, "${file.name}.${it.kind.name.lowercase()}.part") }
            // Unpacking a database is quick; building one from Aquifer's files takes a while longer.
            val downloadShare = if (edition == StudyEdition.ENGLISH) 0.95f else 0.6f
            try {
                try {
                    var before = 0L
                    fetched.forEach { (source, target) ->
                        fetch(source, target) { bytes ->
                            onProgress(((before + bytes).toFloat() / edition.downloadBytes).coerceIn(0f, 1f) * downloadShare)
                        }
                        before += source.bytes
                    }
                } catch (e: Exception) {
                    throw offlineOr(e, NetworkUtils.connection(appContext)) // a network Android couldn't confirm (#586)
                }
                unpacked.delete()
                if (edition == StudyEdition.ENGLISH) {
                    GZIPInputStream(fetched.values.single().inputStream().buffered()).use { input ->
                        unpacked.outputStream().use { output -> input.copyTo(output) }
                    }
                } else {
                    val job = coroutineContext
                    AquiferDatabaseBuilder(appContext, edition).build(fetched.mapKeys { it.key.kind }, unpacked) { done ->
                        job.ensureActive()
                        onProgress(downloadShare + done * (1f - downloadShare))
                    }
                }
                // A file that opens and names its format is one this version of the app can read.
                SQLiteDatabase.openDatabase(unpacked.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    val format = db.rawQuery("SELECT value FROM meta WHERE key = 'format'", null).use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                    if (format != FORMAT) throw IOException("Unexpected study notes format $format")
                }
                if (!unpacked.renameTo(file)) throw IOException("Couldn't save the study notes")
                // An earlier release's notes in this language are no use any more.
                folder.listFiles { old -> old.name.startsWith("aquifer-${edition.tag}-v") && old.name != file.name && old.name.endsWith(".sqlite") }
                    ?.forEach { SQLiteDatabase.deleteDatabase(it) }
                onProgress(1f)
            } finally {
                fetched.values.forEach { it.delete() }
                unpacked.delete()
                File("${unpacked.path}-journal").delete() // SQLite's own, left empty beside it
            }
        }
    }

    /** Fetches [source] into [target]; [onBytes] gets how much has come so far. */
    private suspend fun fetch(source: StudyFile, target: File, onBytes: (Long) -> Unit) {
        // Streamed: a plain get() would hold the whole file in memory first, and the bar would jump.
        HttpClientProvider.client.prepareGet(source.url) {
            timeout {
                requestTimeoutMillis = DOWNLOAD_TIMEOUT_MS
                socketTimeoutMillis = 30_000
            }
        }.execute { response ->
            if (response.status != HttpStatusCode.OK) throw IOException("Study notes download returned ${response.status}")
            val digest = MessageDigest.getInstance("SHA-256")
            val channel = response.bodyAsChannel()
            val chunk = ByteArray(32 * 1024)
            var total = 0L
            target.outputStream().buffered().use { output ->
                while (!channel.isClosedForRead) {
                    coroutineContext.ensureActive()
                    val read = channel.readAvailable(chunk)
                    if (read == -1) break
                    if (read > 0) {
                        output.write(chunk, 0, read)
                        digest.update(chunk, 0, read)
                        total += read
                        onBytes(total)
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha256 != source.sha256) throw IOException("Study notes download didn't match its checksum")
        }
    }

    private suspend fun <T> read(block: (SQLiteDatabase) -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                val db = database ?: SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
                    .also { database = it }
                block(db)
            } catch (e: android.database.SQLException) {
                // A damaged file: drop it, so the next tap offers the download again.
                Log.e(TAG, "Study notes unreadable", e)
                database?.close()
                database = null
                file.delete()
                throw StudyNotesUnreadableException(e)
            }
        }
    }

    override suspend fun notesTouching(bookId: Int, chapter: Int): List<StudyNote> = read { db ->
        db.rawQuery(
            "SELECT $NOTE_COLUMNS FROM notes WHERE book = ? AND start_chapter <= ? AND end_chapter >= ? ORDER BY id",
            arrayOf(bookId.toString(), chapter.toString(), chapter.toString())
        ).use { it.all(::noteAt) }
    }

    override suspend fun note(id: Long): StudyNote? = read { db ->
        db.rawQuery("SELECT $NOTE_COLUMNS FROM notes WHERE id = ?", arrayOf(id.toString()))
            .use { if (it.moveToFirst()) noteAt(it) else null }
    }

    override suspend fun article(id: Long): StudyArticle? = read { db ->
        db.rawQuery("SELECT $ARTICLE_COLUMNS FROM articles WHERE id = ?", arrayOf(id.toString()))
            .use { if (it.moveToFirst()) articleAt(it) else null }
    }

    override suspend fun articlesTouching(bookId: Int, chapter: Int): List<StudyArticle> = read { db ->
        db.rawQuery(
            "SELECT $ARTICLE_COLUMNS FROM articles WHERE book = ? AND start_chapter <= ? AND end_chapter >= ? ORDER BY start_chapter, start_verse, id",
            arrayOf(bookId.toString(), chapter.toString(), chapter.toString())
        ).use { it.all(::articleAt) }
    }

    override suspend fun articlesForBook(bookId: Int): List<StudyArticleSummary> = read { db ->
        db.rawQuery(
            """SELECT a.id, a.kind, a.title, b.anchored FROM article_books b JOIN articles a ON a.id = b.article
               WHERE b.book = ? ORDER BY b.anchored DESC, a.start_chapter, a.start_verse, a.title""",
            arrayOf(bookId.toString())
        ).use { cursor ->
            cursor.all { StudyArticleSummary(it.getLong(0), kindOf(it.getString(1)), it.getString(2), it.getInt(3) == 1) }
        }
    }

    override suspend fun intro(bookId: Int): StudyBookIntro? = read { db ->
        db.rawQuery("SELECT book, summary, body FROM intros WHERE book = ?", arrayOf(bookId.toString()))
            .use { if (it.moveToFirst()) StudyBookIntro(it.getInt(0), it.getString(1), it.getString(2)) else null }
    }

    override fun close() {
        database?.close()
        database = null
    }

    private fun noteAt(c: Cursor) = StudyNote(c.getLong(0), c.getInt(1), rangeAt(c, 2), c.getString(6))

    private fun articleAt(c: Cursor) =
        StudyArticle(c.getLong(0), kindOf(c.getString(1)), c.getString(2), c.getInt(3), rangeAt(c, 4), c.getString(8))

    private fun rangeAt(c: Cursor, from: Int) = StudyRange(c.getInt(from), c.getInt(from + 1), c.getInt(from + 2), c.getInt(from + 3))

    private fun kindOf(kind: String) = if (kind == "profile") StudyArticleKind.PROFILE else StudyArticleKind.THEME

    private fun <T> Cursor.all(row: (Cursor) -> T): List<T> = buildList { while (moveToNext()) add(row(this@all)) }

    companion object {
        private const val TAG = "StudyNotesStore"
        private const val NOTE_COLUMNS = "id, book, start_chapter, start_verse, end_chapter, end_verse, body"
        private const val ARTICLE_COLUMNS = "id, kind, title, book, start_chapter, start_verse, end_chapter, end_verse, body"
        /** The tables this version reads: what both build_study_notes.py and [AquiferDatabaseBuilder] write. */
        const val FORMAT = "1"
        private const val DOWNLOAD_TIMEOUT_MS = 5 * 60_000L

        /** A new build or release of the notes gets a new name, so a phone never mixes two. */
        private fun databaseName(edition: StudyEdition) = when {
            edition == StudyEdition.ENGLISH -> "study-notes-v1.sqlite"
            edition.hasBiblica -> "aquifer-${edition.tag}-v2.sqlite" // v1 had only Aquifer's (#614)
            else -> "aquifer-${edition.tag}-v1.sqlite"
        }
    }
}
