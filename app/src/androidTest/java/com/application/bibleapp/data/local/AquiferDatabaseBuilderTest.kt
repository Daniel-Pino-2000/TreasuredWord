package com.application.bibleapp.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyFile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Building the study notes from Aquifer's zips on the phone (#613), offline and with made-up notes. */
@RunWith(AndroidJUnit4::class)
class AquiferDatabaseBuilderTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "aquifer-builder-test")

    @Before
    fun setUp() {
        folder.deleteRecursively()
        folder.mkdirs()
    }

    @After
    fun tearDown() {
        folder.deleteRecursively()
    }

    private fun item(content: String, reference: Long, start: String, end: String, body: String) =
        """{"content_id":"$content","reference_id":$reference,"title":"標題","content":"${body.replace("\"", "\\\"")}",
           "associations":{"passage":[{"start_ref":"$start","end_ref":"$end"}]}}"""

    private fun zip(name: String, vararg items: String) = File(folder, name).also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("json/43.content.json"))
            zip.write(items.joinToString(",", "[", "]").toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("json/metadata.json"))
            zip.write("{}".toByteArray())
            zip.closeEntry()
        }
    }

    private fun SQLiteDatabase.strings(sql: String): List<String> = rawQuery(sql, null).use { c ->
        buildList { while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { c.getString(it) }) }
    }

    @Test
    fun notesIntrosAndArticlesAreBuiltAndLinked() {
        val base = StudyEdition.CHINESE.noteIdBase
        val link = """<data class="resource-ref" data-content-id="2">註釋</data>"""
        val files = mapOf(
            StudyFile.Kind.NOTES to zip(
                "notes",
                item("2", 1, "43003016", "43003016", "<p>愛</p>"),
                item("1", 2, "43003001", "43003021", "<p>見$link</p>"),
                item("3", 3, "43003017", "43003017", "<p></p>") // empty: left out
            ),
            StudyFile.Kind.SUMMARIES to zip("summaries", item("4", 4, "43001001", "43001001", "<p>摘要</p>")),
            StudyFile.Kind.INTROS to zip("intros", item("5", 5, "43001001", "43001001", "<h1>背景</h1>")),
            // 203393 is the table's first article: Tyndale's 1, on Genesis 2:7-4:2.
            StudyFile.Kind.PROFILES to zip("profiles", item("6", 203393, "01001001", "01001001", "<p>人</p>"))
        )
        val target = File(folder, "built.sqlite")
        var last = 0f
        AquiferDatabaseBuilder(context, StudyEdition.CHINESE).build(files, target) {
            assertTrue(it in last..1f)
            last = it
        }
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            assertEquals(
                listOf(
                    "${base + 1}|43|3|1|3|21|<p><b><a href=\"ref:43.3.1\">3:1-21</a></b> 见<a href=\"note:${base + 2}\">注释</a></p>",
                    "${base + 2}|43|3|16|3|16|<p><b><a href=\"ref:43.3.16\">3:16</a></b> 爱</p>"
                ),
                db.strings("SELECT * FROM notes ORDER BY id")
            )
            assertEquals(listOf("43|标题|<p>摘要</p>|<h>背景</h>"), db.strings("SELECT * FROM intros"))
            assertEquals(listOf("1|profile|1|2|7|4|2"), db.strings("SELECT id, kind, book, start_chapter, start_verse, end_chapter, end_verse FROM articles"))
            assertEquals(listOf("1"), db.strings("SELECT book FROM article_books WHERE anchored = 1"))
            assertEquals(listOf(StudyNotesStore.FORMAT), db.strings("SELECT value FROM meta WHERE key = 'format'"))
        }
    }

    /** Biblica's notes (#614) go in only where they reach a chapter Aquifer's don't, with ids of their own. */
    @Test
    fun biblicaFillsOnlyTheGaps() {
        val files = mapOf(
            StudyFile.Kind.NOTES to zip("notes", item("1", 1, "43003016", "43003016", "<p>Amor</p>")),
            StudyFile.Kind.BIBLICA_NOTES to zip(
                "biblica",
                item("7", 7, "43003001", "43003036", "<p>Cubierto</p>"),
                item("9", 9, "43005001", "43005047", "<p>Betesda</p>"),
                item("8", 8, "43003022", "43004054", "<p>Una <data class=\"resource-ref\" data-content-id=\"99\">mujer</data></p>")
            )
        )
        val target = File(folder, "gaps.sqlite")
        AquiferDatabaseBuilder(context, StudyEdition.SPANISH).build(files, target) {}
        val base = StudyEdition.SPANISH.biblicaIdBase
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            assertEquals(
                listOf(
                    "${StudyEdition.SPANISH.noteIdBase + 1}|<p><b><a href=\"ref:43.3.16\">3:16</a></b> Amor</p>",
                    "${base + 1}|<p><b><a href=\"ref:43.3.22\">3:22–4:54</a></b> Una mujer</p>",
                    "${base + 2}|<p><b><a href=\"ref:43.5.1\">5:1-47</a></b> Betesda</p>"
                ),
                db.strings("SELECT id, body FROM notes ORDER BY id")
            )
        }
    }

    @Test
    fun aDownloadWithNoNotesIsRefused() {
        val files = mapOf(StudyFile.Kind.NOTES to zip("notes"))
        assertThrows(IOException::class.java) {
            AquiferDatabaseBuilder(context, StudyEdition.SPANISH).build(files, File(folder, "empty.sqlite")) {}
        }
    }
}
