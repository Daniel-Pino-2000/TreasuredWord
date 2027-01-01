package com.application.bibleapp.data.local

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteFullException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.viewmodel.downloadErrorText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A database that runs out of room (#695), on the phone's own SQLite. A size limit gives the same
 * SQLITE_FULL as a full disk, without filling the phone.
 */
@RunWith(AndroidJUnit4::class)
class TransactionsTest {

    private val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "transactions-test.db")
    private lateinit var db: SQLiteDatabase

    @Before
    fun setUp() {
        SQLiteDatabase.deleteDatabase(file)
        db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL("CREATE TABLE verses (text TEXT)")
        db.maximumSize = 64 * 1024
    }

    @After
    fun tearDown() {
        db.close()
        SQLiteDatabase.deleteDatabase(file)
    }

    private fun rows() = db.rawQuery("SELECT count(*) FROM verses", null).use { it.moveToFirst(); it.getInt(0) }

    private fun insert(text: String) = db.execSQL("INSERT INTO verses VALUES (?)", arrayOf(text))

    @Test
    fun fullStorageKeepsItsOwnErrorAndLeavesNothingBehind() {
        val error = assertThrows(SQLiteFullException::class.java) {
            db.runInTransaction { repeat(1000) { insert("x".repeat(1000)) } }
        }
        assertEquals(R.string.download_error_storage, (downloadErrorText(error) as UiText.Res).id)
        assertEquals(0, rows())
        // The next try starts clean.
        assertFalse(db.inTransaction())
        db.runInTransaction { insert("In the beginning") }
        assertEquals(1, rows())
    }

    @Test
    fun anyOtherFailureIsRolledBackAndPassedOn() {
        val error = assertThrows(IllegalStateException::class.java) {
            db.runInTransaction {
                insert("half")
                error("stop")
            }
        }
        assertEquals("stop", error.message)
        assertEquals(0, rows())
    }
}
