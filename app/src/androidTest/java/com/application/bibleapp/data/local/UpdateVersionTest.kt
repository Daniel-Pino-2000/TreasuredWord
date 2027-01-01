package com.application.bibleapp.data.local

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteFullException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.remote.BibleRemoteDataSource
import com.application.bibleapp.data.remote.DownloadedTranslation
import com.application.bibleapp.data.remote.MappedBookName
import com.application.bibleapp.data.remote.MappedChapterInfo
import com.application.bibleapp.data.remote.MappedFootnote
import com.application.bibleapp.data.remote.MappedVerse
import com.application.bibleapp.utils.Connection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

/**
 * Updating a downloaded Bible (#697): the old copy stays until the new one is in hand, and the
 * reader's own highlights, notes and memory verses stay either way. On the phone's own SQLite,
 * with a database of its own, never the app's.
 */
@RunWith(AndroidJUnit4::class)
class UpdateVersionTest {

    private val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "update-version-test.db")
    private lateinit var db: SQLiteDatabase
    private lateinit var before: Map<String, List<String>>

    @Before
    fun setUp() {
        SQLiteDatabase.deleteDatabase(file)
        db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL("CREATE TABLE KJV_verses (id INTEGER PRIMARY KEY, text TEXT)") // ships with the app
        BibleDatabaseManager.ensureDownloadedVersionsTable(db)
        BibleDatabaseManager.ensureSearchTextColumns(db)
        BibleDatabaseManager.ensureUserContentTables(db)

        // An old download: verse 3 and note 9 aren't in the new one.
        for (version in listOf(ID, OTHER)) {
            for (verse in 1..3) {
                db.execSQL(
                    "INSERT INTO downloaded_verses (version, book_id, chapter, verse, text) VALUES (?, 1, 1, ?, 'old')",
                    arrayOf<Any>(version, verse)
                )
            }
            db.execSQL("INSERT INTO downloaded_footnotes (version, book_id, chapter, note_id, verse, text) VALUES (?, 1, 1, 9, 3, 'old')", arrayOf(version))
            db.execSQL("INSERT INTO downloaded_book_names (version, book_id, name) VALUES (?, 1, 'old')", arrayOf(version))
            db.execSQL("INSERT INTO downloaded_chapter_info (version, book_id, chapter, verse_count) VALUES (?, 1, 1, 3)", arrayOf(version))
            db.execSQL("INSERT INTO downloaded_versions (id, name, downloaded_at, schema_version) VALUES (?, 'old', 0, 1)", arrayOf(version))
        }
        db.execSQL("INSERT INTO highlights (version_id, verses_json, color, created_at, updated_at) VALUES ('$ID', '[]', 1, 't', 't')")
        db.execSQL("INSERT INTO notes (version_id, verses_json, text, created_at, updated_at) VALUES ('$ID', '[]', 'mine', 't', 't')")
        db.execSQL("INSERT INTO memory_verses (version_id, book_id, chapter, verse_start, verse_end, created_at, updated_at) VALUES ('$ID', 1, 1, 1, 1, 't', 't')")
        before = everything()
    }

    @After
    fun tearDown() {
        db.close()
        SQLiteDatabase.deleteDatabase(file)
    }

    private fun rows(sql: String): List<String> = db.rawQuery(sql, null).use { cursor ->
        buildList { while (cursor.moveToNext()) add((0 until cursor.columnCount).joinToString("|") { cursor.getString(it) ?: "null" }) }
    }

    private fun everything() = (DOWNLOAD_TABLES + USER_TABLES).associateWith { rows("SELECT * FROM $it") }

    private fun update(connection: Connection = Connection.CONFIRMED, download: () -> DownloadedTranslation) = runBlocking {
        BibleDatabaseManager.fetchThenSave(
            db = db,
            translationId = ID,
            remote = object : BibleRemoteDataSource {
                override suspend fun getAvailableTranslations(): List<BibleTranslation> = emptyList()
                override suspend fun downloadTranslation(translationId: String, onProgress: (Float) -> Unit) = download()
            },
            connection = { connection }
        )
    }

    private fun translation(text: String = "new", verses: Int = 2) = DownloadedTranslation(
        translationId = ID,
        translationName = "new",
        verses = (1..verses).map { MappedVerse(bookId = 1, chapter = 1, verse = it, text = text) },
        footnotes = listOf(MappedFootnote(bookId = 1, chapter = 1, noteId = 0, verse = 1, caller = "+", text = "new")),
        bookNames = listOf(MappedBookName(1, "new")),
        chapterInfo = listOf(MappedChapterInfo(1, 1, verses)),
        downloadedChapterCount = 1,
        skippedBookCount = 0
    )

    @Test
    fun offlineKeepsTheOldCopy() {
        val error = update(Connection.NONE) { error("nothing should be requested offline") }.exceptionOrNull()
        assertTrue("$error", error is NoInternetException)
        assertEquals(before, everything())
    }

    @Test
    fun aDownloadThatFailsKeepsTheOldCopy() {
        assertTrue(update { throw IOException("connection lost") }.isFailure)
        assertEquals(before, everything())
    }

    @Test
    fun aDownloadWithNoTextKeepsTheOldCopy() {
        assertTrue(update { translation(verses = 0) }.exceptionOrNull() is NoContentException)
        assertEquals(before, everything())
    }

    @Test
    fun aFullPhoneKeepsTheOldCopy() {
        db.maximumSize = File(db.path).length() + 64 * 1024 // the same SQLITE_FULL as a full disk (#695)
        val error = update { translation(text = "x".repeat(1000), verses = 1000) }.exceptionOrNull()
        assertTrue("$error", error is SQLiteFullException)
        assertFalse(db.inTransaction())
        assertEquals(before, everything())
    }

    @Test
    fun anUpdateLeavesNothingOfTheOldCopy() {
        assertTrue(update { translation() }.isSuccess)
        assertEquals(listOf("1|new", "2|new"), rows("SELECT verse, text FROM downloaded_verses WHERE version = '$ID'"))
        assertEquals(listOf("0|new"), rows("SELECT note_id, text FROM downloaded_footnotes WHERE version = '$ID'"))
        assertEquals(listOf("new"), rows("SELECT name FROM downloaded_book_names WHERE version = '$ID'"))
        assertEquals(listOf("2"), rows("SELECT verse_count FROM downloaded_chapter_info WHERE version = '$ID'"))
        assertEquals(
            listOf("new|${DownloadedVersionInfo.CURRENT_DOWNLOAD_SCHEMA_VERSION}"),
            rows("SELECT name, schema_version FROM downloaded_versions WHERE id = '$ID'")
        )
        assertReaderContentAndOtherVersionKept()
    }

    /** The ESV and the licensed versions save no text when added, so an update drops their chapters. */
    private fun registerOnline(replaceSaved: Boolean, name: String = "new") = BibleDatabaseManager.registerOnlineVersion(
        db = db,
        versionId = ID,
        name = name,
        fullName = name,
        license = null,
        bookNames = listOf(MappedBookName(1, name)),
        chapterInfo = listOf(MappedChapterInfo(1, 1, 2)),
        replaceSaved = replaceSaved
    )

    @Test
    fun updatingAnOnlineVersionDropsItsOldChapters() {
        registerOnline(replaceSaved = true)
        assertEquals(emptyList<String>(), rows("SELECT * FROM downloaded_verses WHERE version = '$ID'"))
        assertEquals(emptyList<String>(), rows("SELECT * FROM downloaded_footnotes WHERE version = '$ID'"))
        assertEquals(listOf("new"), rows("SELECT name FROM downloaded_versions WHERE id = '$ID'"))
        assertReaderContentAndOtherVersionKept()
    }

    @Test
    fun updatingAnOnlineVersionOnAFullPhoneKeepsItsChapters() {
        db.maximumSize = File(db.path).length() + 64 * 1024
        assertThrows(SQLiteFullException::class.java) { registerOnline(replaceSaved = true, name = "x".repeat(200_000)) }
        assertEquals(before, everything())
    }

    private fun assertReaderContentAndOtherVersionKept() {
        val after = everything()
        USER_TABLES.forEach { assertEquals(it, before[it], after[it]) }
        assertEquals(listOf("3"), rows("SELECT count(*) FROM downloaded_verses WHERE version = '$OTHER' AND text = 'old'"))
        assertEquals(listOf("1"), rows("SELECT count(*) FROM downloaded_footnotes WHERE version = '$OTHER'"))
        assertEquals(listOf("old|1"), rows("SELECT name, schema_version FROM downloaded_versions WHERE id = '$OTHER'"))
    }

    private companion object {
        const val ID = "test_old"
        const val OTHER = "test_other"
        val DOWNLOAD_TABLES = listOf(
            "downloaded_verses", "downloaded_footnotes", "downloaded_book_names", "downloaded_chapter_info", "downloaded_versions"
        )
        val USER_TABLES = listOf("highlights", "notes", "memory_verses")
    }
}
