package com.application.bibleapp.data.remote

import kotlinx.serialization.Serializable

/**
 * Client-side mirror of the Bible Helper's endpoints (#127). Built against the draft contract in
 * docs/ai_helper_plan.md section 5 until #124 copies it into docs/api_contract.md; keep the two
 * in step.
 */

/** `role` is "user" or "assistant" ([com.application.bibleapp.data.model.AiRole.stored]). */
@Serializable
data class AiMessageDto(val role: String, val content: String)

/** The passage "Ask about this verse" attaches (#132): a USFM `reference` within one chapter, such
 *  as "JHN 3:16-18", and its `text` in the reader's translation, at most 2,000 characters. A
 *  licensed version's text is never sent (#383): `text` is left out of the JSON, `version` names the
 *  version ("NASB 2020"), and the server quotes the public-domain BSB to the AI instead. */
@Serializable
data class AiPassageDto(val reference: String, val text: String? = null, val version: String? = null)

/** `messages`: 1–10, oldest first, alternating, the last one from the user. `language` is one of
 *  [com.application.bibleapp.utils.AppLanguage.supportedTags]. [passage] is left out of the JSON
 *  when null, so a server without it still reads the request; so is [starter], the id of the Ask
 *  tab's starter question this first question came from (#284), which gets a ready answer. */
@Serializable
data class AiAskRequestDto(
    val messages: List<AiMessageDto>,
    val language: String,
    val passage: AiPassageDto? = null,
    val starter: String? = null
)

/** The answer marks the verses it cites as `[[JHN 3:16]]` (#129). `remainingToday` is how many of
 *  the day's questions are left after this one. */
@Serializable
data class AiAskResponseDto(
    val answer: String,
    val crisis: Boolean = false,
    val remainingToday: Int? = null,
    val promptVersion: String? = null
)

/** `GET /ai/usage` (#465): the day's questions left on the account, from every device. The app
 *  works out the reset (00:00 UTC) itself, so `resetsAt` isn't read. */
@Serializable
data class AiUsageResponseDto(
    val remainingToday: Int,
    val limit: Int,
    val resetsAt: String? = null
)

/** Why an answer was reported (#130). */
@Serializable
enum class AiReportReason { WRONG_TEACHING, WRONG_VERSE, HARMFUL, OTHER }

/** `comment` is optional, at most 500 characters. The server stores reports without the user's ID. */
@Serializable
data class AiReportRequestDto(
    val question: String,
    val answer: String,
    val reason: AiReportReason,
    val comment: String? = null,
    val language: String,
    val promptVersion: String? = null
)

/** The shared error body (docs/api_contract.md's `ErrorResponse`). Everything is optional here:
 *  Ktor's own rate limiter answers 429 with no body at all. */
@Serializable
data class BackendErrorDto(
    val code: String? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String>? = null
)

/** A `text` event of `POST /api/v1/ai/ask/stream` (#285): the next piece of the answer. */
@Serializable
data class AiStreamTextDto(val text: String)
