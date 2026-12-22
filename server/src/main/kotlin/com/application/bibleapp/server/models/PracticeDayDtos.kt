package com.application.bibleapp.server.models

import kotlinx.serialization.Serializable

/** Days practiced on a device (#462), as ISO dates ("2026-12-22") in the phone's own calendar. */
@Serializable
data class PracticeDaysRequest(val days: List<String> = emptyList())

/** Every day the account has kept (the last [com.application.bibleapp.server.routes.PRACTICE_DAYS_KEPT] days), oldest first. */
@Serializable
data class PracticeDaysResponse(val days: List<String>)
