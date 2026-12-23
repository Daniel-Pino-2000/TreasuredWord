package com.application.bibleapp.data

import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.sharingVersesWith
import com.application.bibleapp.data.remote.VerseLocationDto
import org.junit.Assert.assertEquals
import org.junit.Test

/** The notes a highlight's Library page lists under its verse (#467). */
class NotesSharingVersesTest {

    private fun v(verse: Int, chapter: Int = 8, book: Int = 45) = VerseLocationDto(book, chapter, verse)

    private fun note(id: Long, verses: List<VerseLocationDto>, createdAt: String, versionId: String = "kjv") =
        Note(id, null, versionId, verses, "note $id", createdAt, createdAt)

    @Test
    fun `keeps notes sharing at least one verse, newest first`() {
        val highlight = (28..39).map { v(it) }
        val notes = listOf(
            note(1, listOf(v(28)), "2026-11-01T10:00:00.000Z"),
            note(2, listOf(v(39), v(1, chapter = 9)), "2026-11-20T10:00:00.000Z"),
            note(3, listOf(v(27)), "2026-12-01T10:00:00.000Z"),
            note(4, listOf(v(28)), "2026-11-05T10:00:00.000Z", versionId = "BSB")
        )
        assertEquals(listOf(2L, 4L, 1L), notes.sharingVersesWith(highlight).map { it.localId })
    }

    @Test
    fun `other books and chapters with the same verse number do not match`() {
        val notes = listOf(note(1, listOf(v(28, chapter = 7)), "2026-11-01T10:00:00.000Z"),
            note(2, listOf(v(28, book = 1)), "2026-11-01T10:00:00.000Z"))
        assertEquals(emptyList<Note>(), notes.sharingVersesWith(listOf(v(28))))
    }

    @Test
    fun `no verses means no notes`() {
        assertEquals(emptyList<Note>(), listOf(note(1, listOf(v(1)), "2026-11-01T10:00:00.000Z")).sharingVersesWith(emptyList()))
    }
}
