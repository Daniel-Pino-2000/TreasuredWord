package com.application.bibleapp.data.model

import com.application.bibleapp.data.remote.VerseLocationDto

/**
 * A note = a set of verses (in one version) + free text — mirrors server/docs/api_contract.md.
 * Unlike [Highlight], both [verses] and [text] can be edited in place after creation.
 */
data class Note(
    val localId: Long,
    val remoteId: String?,
    val versionId: String,
    val verses: List<VerseLocationDto>,
    val text: String,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

/**
 * The notes that cover at least one of [verses], newest first — what a highlight's page in
 * Library lists under its verse (#467). Matched by verse location only, so a note written in
 * another translation of the same verses still counts.
 */
fun List<Note>.sharingVersesWith(verses: List<VerseLocationDto>): List<Note> {
    if (verses.isEmpty()) return emptyList()
    val wanted = verses.toSet()
    return filter { note -> note.verses.any { it in wanted } }
        .sortedWith(compareByDescending<Note> { it.createdAt }.thenByDescending { it.localId })
}
