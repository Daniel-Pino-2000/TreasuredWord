package com.application.bibleapp.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Client-side mirror of the backend's sync contract (Highlights, Notes, Reading Progress) —
 * see server/docs/api_contract.md. A highlight/note covers a *list* of verses, not a
 * contiguous range, so a user can select several verses (contiguous or not, even across
 * chapters) and save them as one item.
 */

@Serializable
data class VerseLocationDto(val bookId: Int, val chapter: Int, val verse: Int)

private val verseLocationsJson = Json { ignoreUnknownKeys = true }
private val verseLocationListSerializer = ListSerializer(VerseLocationDto.serializer())

/** Used to store a highlight/note's verse list as one JSON column locally (see BibleDatabaseManager). */
fun List<VerseLocationDto>.encodeToJson(): String =
    verseLocationsJson.encodeToString(verseLocationListSerializer, this)

/** Empty on malformed/missing JSON rather than throwing — a locally corrupted row shouldn't crash the reader. */
fun decodeVerseLocationsOrEmpty(json: String?): List<VerseLocationDto> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
        verseLocationsJson.decodeFromString(verseLocationListSerializer, json)
    } catch (e: Exception) {
        emptyList()
    }
}

@Serializable
data class CreateHighlightRequestDto(
    val versionId: String,
    val verses: List<VerseLocationDto>,
    val color: Int
)

/** Color is the only editable field after creation — delete and recreate to change verses. */
@Serializable
data class UpdateHighlightRequestDto(val color: Int)

@Serializable
data class HighlightResponseDto(
    val id: String,
    val versionId: String,
    val verses: List<VerseLocationDto>,
    val color: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

/** [serverTime] is the server's clock when it read the list — the next pull's `updatedSince`, so a
 *  phone whose clock runs fast doesn't skip changes (#84). Null from a server older than that. */
@Serializable
data class HighlightListResponseDto(val highlights: List<HighlightResponseDto>, val serverTime: String? = null)

@Serializable
data class CreateNoteRequestDto(
    val versionId: String,
    val verses: List<VerseLocationDto>,
    val text: String
)

@Serializable
data class UpdateNoteRequestDto(val verses: List<VerseLocationDto>, val text: String)

@Serializable
data class NoteResponseDto(
    val id: String,
    val versionId: String,
    val verses: List<VerseLocationDto>,
    val text: String,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

/** See [HighlightListResponseDto.serverTime] (#84). */
@Serializable
data class NoteListResponseDto(val notes: List<NoteResponseDto>, val serverTime: String? = null)

@Serializable
data class ReadingProgressResponseDto(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val updatedAt: String
)

@Serializable
data class UpdateReadingProgressRequestDto(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    /** When this position was read on this device, not when it's sent (#82) — see api_contract.md decision 8:
     *  the server ignores the write if it's older than what's already stored, so a device
     *  that was offline for a while can't clobber a newer position from another device. */
    val readAt: String
)

/** A Memorize passage's practice progress (#362) — see server/docs/api_contract.md, "Memorize".
 *  [status] is a [com.application.bibleapp.data.model.MemoryStatus] name. [dailyDay] (an ISO
 *  date) is the last day it was today's verse and [dailyPassed] whether it passed since (#583). */
@Serializable
data class MemoryProgressDto(
    val status: String = "NEW",
    val level: Int = 0,
    val nextReviewAt: String? = null,
    val lastPracticedAt: String? = null,
    val correctStreak: Int = 0,
    val memorizedAt: String? = null,
    val progressAt: String? = null,
    val dailyDay: String? = null,
    val dailyPassed: Boolean = false
)

@Serializable
data class CreateMemoryVerseRequestDto(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
    val progress: MemoryProgressDto
)

/** Only the progress changes after a passage is added. */
@Serializable
data class UpdateMemoryVerseRequestDto(val progress: MemoryProgressDto)

@Serializable
data class MemoryVerseResponseDto(
    val id: String,
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
    val progress: MemoryProgressDto,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

/** See [HighlightListResponseDto.serverTime] (#84). */
@Serializable
data class MemoryVerseListResponseDto(val memoryVerses: List<MemoryVerseResponseDto>, val serverTime: String? = null)

/** The Memorize streak's days sent to the account (#462), ISO dates in the phone's calendar. */
@Serializable
data class PracticeDaysRequestDto(val days: List<String>)

/** Every day the account keeps (the last ~400), oldest first. */
@Serializable
data class PracticeDaysResponseDto(val days: List<String> = emptyList())
