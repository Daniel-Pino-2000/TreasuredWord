package com.application.bibleapp.server.routes

import com.application.bibleapp.server.models.PracticeDaysRequest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which pushed streak days are stored (#462). No database needed. */
class PracticeDayValidationTest {

    private val today = LocalDate.parse("2026-12-22")

    @Test
    fun verifyDuplicatesCollapse() {
        val days = practiceDaysToStore(PracticeDaysRequest(listOf("2026-12-21", "2026-12-21", "2026-12-22")), today).getOrThrow()
        assertEquals(setOf(LocalDate.parse("2026-12-21"), today), days)
    }

    @Test
    fun verifyDaysOlderThanTheWindowAreDroppedQuietly() {
        val oldest = oldestPracticeDayKept(today)
        val days = practiceDaysToStore(PracticeDaysRequest(listOf(oldest.minusDays(1).toString(), oldest.toString())), today).getOrThrow()
        assertEquals(setOf(oldest), days)
    }

    @Test
    fun verifyTomorrowIsAllowedForPhonesAheadOfUtc() {
        assertTrue(practiceDaysToStore(PracticeDaysRequest(listOf("2026-12-23")), today).isSuccess)
        assertTrue(practiceDaysToStore(PracticeDaysRequest(listOf("2026-12-24")), today).isFailure)
    }

    @Test
    fun verifyBadDatesAndHugePushesAreRefused() {
        assertTrue(practiceDaysToStore(PracticeDaysRequest(listOf("2026-356")), today).isFailure)
        val tooMany = (0..MAX_PRACTICE_DAYS_PER_PUSH).map { today.minusDays(it.toLong()).toString() }
        assertTrue(practiceDaysToStore(PracticeDaysRequest(tooMany), today).isFailure)
    }
}
