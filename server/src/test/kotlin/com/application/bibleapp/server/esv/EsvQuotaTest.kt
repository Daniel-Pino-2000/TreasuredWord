package com.application.bibleapp.server.esv

import kotlinx.coroutines.runBlocking
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The ESV key's 60 a minute, 1,000 an hour and 5,000 a day for everyone together (#377). */
class EsvQuotaTest {

    /** Counts in memory, by minute, like `esv_usage`. */
    class MemoryUsageStore : EsvUsageStore {
        val minutes = sortedMapOf<Instant, Int>()
        override suspend fun counts(hourFrom: Instant, dayFrom: Instant): Pair<Int, Int> =
            minutes.filterKeys { it >= hourFrom }.values.sum() to minutes.filterKeys { it >= dayFrom }.values.sum()
        override suspend fun add(minute: Instant) {
            minutes[minute] = (minutes[minute] ?: 0) + 1
        }
    }

    class MovableClock(var now: Instant) : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
    }

    private val start = Instant.parse("2027-01-04T10:00:00Z")

    @Test
    fun the61stQueryInAMinuteWaitsUntilTheFirstIsAMinuteOld() = runBlocking {
        val clock = MovableClock(start)
        val quota = EsvQuota(MemoryUsageStore(), clock)
        repeat(60) {
            assertNull(quota.reserve(), "query ${it + 1}")
            clock.now = clock.now.plusMillis(500)
        }
        val wait = assertNotNull(quota.reserve(), "the 61st within a minute")
        assertEquals(30L, wait, "the first query is 30 s old")
        clock.now = start.plusSeconds(60)
        assertNull(quota.reserve(), "a minute after the first, there's room again")
    }

    @Test
    fun aRefusedQueryIsNotCounted() = runBlocking {
        val clock = MovableClock(start)
        val store = MemoryUsageStore()
        val quota = EsvQuota(store, clock, perMinute = 2)
        repeat(5) { quota.reserve() }
        assertEquals(2, store.minutes.values.sum())
    }

    @Test
    fun theHourStopsAt1000EvenSpreadOverManyMinutes() = runBlocking {
        val clock = MovableClock(start)
        val store = MemoryUsageStore()
        val quota = EsvQuota(store, clock)
        // 50 a minute for 20 minutes: never the minute's limit, but the hour's 1,000.
        repeat(20) { minute ->
            repeat(50) { assertNull(quota.reserve()) }
            clock.now = start.plus(Duration.ofMinutes(minute + 1L))
        }
        val wait = assertNotNull(quota.reserve(), "the 1,001st in the hour")
        assertTrue(wait > 0)
        clock.now = start.plus(Duration.ofMinutes(61))
        assertNull(quota.reserve(), "an hour later, the first minutes no longer count")
    }

    @Test
    fun theDayStopsAt5000AndCountsWhatAnEarlierStartRecorded() = runBlocking {
        val clock = MovableClock(start)
        val store = MemoryUsageStore()
        // Another run of the server (before Render put it to sleep) made 4,999 queries today.
        store.minutes[start.minus(Duration.ofHours(3))] = 4_999
        val quota = EsvQuota(store, clock)
        assertNull(quota.reserve(), "the 5,000th")
        assertEquals(3_600L, quota.reserve(), "the 5,001st waits an hour")
        clock.now = start.plus(Duration.ofHours(21)).plusSeconds(60)
        assertNull(quota.reserve(), "24 hours after those 4,999, the day has room again")
    }
}
