package com.application.bibleapp.server.models

import kotlinx.serialization.Serializable

/** `GET /api/v1/esv/status` (#377): whether this server can serve the ESV (ESV_API_KEY is set). */
@Serializable
data class EsvStatusResponse(val available: Boolean)

/** `GET /api/v1/esv/chapters/{bookId}/{chapter}` (#377): the chapter as Crossway's HTML, passed through. */
@Serializable
data class EsvChapterResponse(val html: String)

/** `POST /api/v1/esv/search` (#377): the words to find (1–100 characters) and the page, from 1. */
@Serializable
data class EsvSearchRequest(val q: String, val page: Int = 1)

/** One verse found: its reference as Crossway writes it ("John 3:16") and its text. */
@Serializable
data class EsvSearchResult(val reference: String, val content: String)

/**
 * One page of results; there are more while [page] < [totalPages]. [totalResults] is how many verses
 * Crossway found on all pages, null if it didn't say (#645).
 */
@Serializable
data class EsvSearchResponse(val page: Int, val totalPages: Int, val results: List<EsvSearchResult>, val totalResults: Int? = null)

/**
 * `GET /api/v1/esv/audio/{bookId}/{chapter}` (#422): where Crossway's recording of the chapter
 * streams from (https). The app plays it straight from there; the server only looks the address up.
 */
@Serializable
data class EsvAudioResponse(val url: String)
