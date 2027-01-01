package com.application.bibleapp.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement
import com.application.bibleapp.data.model.AquiferArticlePlace
import com.application.bibleapp.data.model.AquiferItem
import com.application.bibleapp.data.model.AquiferNotes
import com.application.bibleapp.data.model.StudyEdition
import com.application.bibleapp.data.model.StudyFile
import com.application.bibleapp.data.model.StudyRange
import com.application.bibleapp.utils.ChineseSimplifier
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * Turns Aquifer's downloaded zips into the same database as Tyndale's file (#613), so everything
 * that reads the notes works for both. The tables are described in build_study_notes.py. It reads
 * a book at a time: all of a language's notes are about 40 MB of JSON.
 */
class AquiferDatabaseBuilder(private val context: Context, private val edition: StudyEdition) {

    /** Aquifer's id for an item to the link that opens it here. */
    private val links = HashMap<String, String>()

    /** [onProgress] gets 0–1, and may throw to stop. */
    fun build(files: Map<StudyFile.Kind, File>, target: File, onProgress: (Float) -> Unit) {
        val places = context.assets.open(ARTICLES).use { AquiferArticlePlace.parseTable(it.reader().readText()) }
        // An article with no translation still opens, in English.
        places.forEach { links[it.englishContentId] = "article:${it.articleId}" }
        val total = files.values.sumOf { it.length() }.coerceAtLeast(1)
        var done = 0L

        SQLiteDatabase.openOrCreateDatabase(target, null).use { db ->
            db.runInTransaction {
                try {
                    TABLES.forEach(db::execSQL)
                    var note = edition.noteIdBase
                    val summaries = HashMap<Int, String>()
                    val byReference = places.associateBy { it.referenceId }

                    fun read(kind: StudyFile.Kind, use: (List<AquiferItem>) -> Unit) {
                        val file = files[kind] ?: return
                        ZipFile(file).use { zip ->
                            zip.entries().asSequence().filter { it.name.endsWith(".content.json") }.sortedBy { it.name }.forEach { entry ->
                                use(AquiferNotes.parse(zip.getInputStream(entry).use { it.reader().readText() }))
                                onProgress((done + entry.compressedSize).toFloat().div(total).coerceIn(0f, 1f))
                                done += entry.compressedSize
                            }
                        }
                    }

                    fun readNotes(kind: StudyFile.Kind, use: (AquiferItem, book: Int, StudyRange, markup: String) -> Unit) = read(kind) { items ->
                        items.mapNotNull { item -> item.range()?.let { (book, range) -> book to (item to range) } }
                            .groupBy({ it.first }, { it.second })
                            .forEach { (book, notes) ->
                                notes.sortedWith(AquiferNotes.studyOrder).forEach { (item, range) ->
                                    // A few of the French notes are empty.
                                    AquiferNotes.noteMarkup(item, book, range)?.let { use(item, book, range, it) }
                                }
                            }
                    }

                    val covered = HashSet<Pair<Int, Int>>()
                    readNotes(StudyFile.Kind.NOTES) { item, book, range, markup ->
                        note++
                        links[item.contentId] = "note:$note"
                        db.insertRow("notes", note, book, *range.columns(), body(markup))
                        range.chapters().forEach { covered += book to it }
                    }
                    // Biblica's (#614) only where they fill a gap. One can also run into a chapter that
                    // has Aquifer's: StudyNoteMatching.oneSource leaves it out there.
                    var biblica = edition.biblicaIdBase
                    readNotes(StudyFile.Kind.BIBLICA_NOTES) { _, book, range, markup ->
                        if (range.chapters().any { (book to it) !in covered }) {
                            db.insertRow("notes", ++biblica, book, *range.columns(), body(markup))
                        }
                    }
                    read(StudyFile.Kind.SUMMARIES) { items ->
                        items.forEach { item -> item.range()?.let { (book, _) -> summaries[book] = body(AquiferNotes.markup(item.content)) } }
                    }
                    read(StudyFile.Kind.INTROS) { items ->
                        items.forEach { item ->
                            val book = item.range()?.first ?: return@forEach
                            links[item.contentId] = "intro:$book"
                            db.insertRow("intros", book, words(item.title), summaries[book].orEmpty(), body(AquiferNotes.markup(item.content)))
                        }
                    }
                    for (kind in listOf(StudyFile.Kind.PROFILES, StudyFile.Kind.THEMES)) read(kind) { items ->
                        items.forEach { item ->
                            val place = byReference[item.referenceId] ?: return@forEach
                            links[item.contentId] = "article:${place.articleId}"
                            db.insertRow(
                                "articles", place.articleId, if (kind == StudyFile.Kind.PROFILES) "profile" else "theme",
                                item.referenceId.toString(), words(item.title), place.bookId, *place.range.columns(),
                                body(AquiferNotes.markup(item.content))
                            )
                            place.books.forEach { db.insertRow("article_books", place.articleId, it, if (it == place.bookId) 1 else 0) }
                        }
                    }
                    followLinks(db)
                    // A release that no longer looks like this one must not pass for an empty set of notes.
                    if (note == edition.noteIdBase || edition.hasBiblica && biblica == edition.biblicaIdBase) {
                        throw IOException("No study notes in the download")
                    }
                    db.insertRow("meta", "format", StudyNotesStore.FORMAT)
                    db.insertRow("meta", "source", "Aquifer Open Study Notes")
                    db.insertRow("meta", "copyright", "© 2026 Mission Mutual; adapted from Tyndale Open Study Notes © 2023 Tyndale House Publishers")
                    db.insertRow("meta", "license", "CC BY-SA 4.0, https://creativecommons.org/licenses/by-sa/4.0/")
                    if (edition.hasBiblica) {
                        db.insertRow("meta", "gaps", "Biblica Study Notes, © 2023 Biblica Inc., translated by Mission Mutual, CC BY-SA 4.0")
                    }
                } finally {
                    inserts.values.forEach { it.close() }
                    inserts.clear()
                }
            }
        }
    }

    /** Links between items, once every item has its id. */
    private fun followLinks(db: SQLiteDatabase) {
        for ((table, key) in listOf("notes" to "id", "intros" to "book", "articles" to "id")) {
            val changed = db.rawQuery("SELECT $key, body FROM $table WHERE instr(body, '\"content:') > 0", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getLong(0) to AquiferNotes.linked(cursor.getString(1)) { links[it] })
                }
            }
            changed.forEach { (id, body) -> db.execSQL("UPDATE $table SET body = ? WHERE $key = ?", arrayOf<Any>(body, id)) }
        }
    }

    private fun words(text: String) = if (edition == StudyEdition.CHINESE) ChineseSimplifier.simplify(text) else text

    /** The markup's tags and links are plain ASCII, so converting the characters leaves them be. */
    private fun body(markup: String) = words(markup)

    private fun StudyRange.chapters() = startChapter..endChapter

    private fun StudyRange.columns(): Array<Any> = arrayOf(startChapter, startVerse, endChapter, endVerse)

    /** A statement per table, compiled once: a language has some 17,000 rows. */
    private val inserts = HashMap<String, SQLiteStatement>()

    private fun SQLiteDatabase.insertRow(table: String, vararg values: Any) {
        val insert = inserts.getOrPut(table) { compileStatement("INSERT INTO $table VALUES (${values.joinToString(",") { "?" }})") }
        values.forEachIndexed { index, value ->
            if (value is Number) insert.bindLong(index + 1, value.toLong()) else insert.bindString(index + 1, value.toString())
        }
        insert.executeInsert()
    }

    private companion object {
        const val ARTICLES = "study/aquifer_articles.tsv"

        /** As in build_study_notes.py. */
        val TABLES = listOf(
            "CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)",
            "CREATE TABLE notes(id INTEGER PRIMARY KEY, book INTEGER NOT NULL, start_chapter INTEGER NOT NULL, " +
                "start_verse INTEGER NOT NULL, end_chapter INTEGER NOT NULL, end_verse INTEGER NOT NULL, body TEXT NOT NULL)",
            "CREATE INDEX notes_by_chapter ON notes(book, start_chapter, end_chapter)",
            "CREATE TABLE intros(book INTEGER PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL, body TEXT NOT NULL)",
            "CREATE TABLE articles(id INTEGER PRIMARY KEY, kind TEXT NOT NULL, name TEXT NOT NULL, title TEXT NOT NULL, " +
                "book INTEGER NOT NULL, start_chapter INTEGER NOT NULL, start_verse INTEGER NOT NULL, " +
                "end_chapter INTEGER NOT NULL, end_verse INTEGER NOT NULL, body TEXT NOT NULL)",
            "CREATE INDEX articles_by_book ON articles(book, start_chapter)",
            "CREATE TABLE article_books(article INTEGER NOT NULL, book INTEGER NOT NULL, anchored INTEGER NOT NULL, " +
                "PRIMARY KEY(book, article))"
        )
    }
}
