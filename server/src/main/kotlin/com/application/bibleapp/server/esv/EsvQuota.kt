package com.application.bibleapp.server.esv

import com.application.bibleapp.server.db.dbQuery
import com.application.bibleapp.server.db.tables.EsvUsage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.plus
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.sum
import org.jetbrains.exposed.sql.update
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/** How many ESV queries were made since a time, and recording one more (#377). */
interface EsvUsageStore {
    /** Queries counted in minutes starting at or after [hourFrom] and at or after [dayFrom]. */
    suspend fun counts(hourFrom: Instant, dayFrom: Instant): Pair<Int, Int>

    /** Counts one query in [minute] (already cut to the minute). */
    suspend fun add(minute: Instant)
}

/**
 * The counts in Postgres (`esv_usage`, one row per minute with a query), so the hour's and day's
 * limits hold across restarts: Render's free plan sleeps after 15 idle minutes, and a count kept
 * only in memory would start again from zero each time it woke. Rows older than a day are
 * deleted by the retention cleanup. Called only inside [EsvQuota]'s lock, and Render runs one
 * instance, so the read-then-write in [add] can't race.
 */
class DbEsvUsageStore : EsvUsageStore {
    override suspend fun counts(hourFrom: Instant, dayFrom: Instant): Pair<Int, Int> = dbQuery {
        val sum = EsvUsage.count.sum()
        fun since(from: Instant) = EsvUsage.select(sum).where { EsvUsage.minute greaterEq from }.single()[sum] ?: 0
        since(hourFrom) to since(dayFrom)
    }

    override suspend fun add(minute: Instant) {
        dbQuery {
            val updated = EsvUsage.update({ EsvUsage.minute eq minute }) { it[count] = count + 1 }
            if (updated == 0) EsvUsage.insert { it[EsvUsage.minute] = minute; it[count] = 1 }
        }
    }
}

/**
 * The ESV API key's limits for every reader together (#377): "5,000 queries per day", "no more than
 * 1,000 requests per hour" and "no more than 60 requests per minute" (api.esv.org). Each query is
 * reserved here before it's sent, so the server stops at the limit instead of relying on
 * Crossway's throttling. The minute is a sliding window kept in memory (exact, and a restart only
 * follows 15 idle minutes); the hour and the day are summed from whole minutes in [store],
 * counting the current minute and the whole first one, so they're never under the real count. A
 * sliding 24 hours under 5,000 is under 5,000 on any calendar day too.
 */
class EsvQuota(
    private val store: EsvUsageStore = DbEsvUsageStore(),
    private val clock: Clock = Clock.systemUTC(),
    private val perMinute: Int = PER_MINUTE,
    private val perHour: Int = PER_HOUR,
    private val perDay: Int = PER_DAY
) {
    private val lock = Mutex()
    private val lastMinute = ArrayDeque<Instant>()

    /** Reserves one query: null when it may be sent, or the seconds to wait before trying again. */
    suspend fun reserve(): Long? = lock.withLock {
        val now = clock.instant()
        while (lastMinute.isNotEmpty() && Duration.between(lastMinute.first(), now) >= MINUTE) lastMinute.removeFirst()
        if (lastMinute.size >= perMinute) {
            return@withLock (MINUTE.seconds - Duration.between(lastMinute.first(), now).seconds).coerceAtLeast(1)
        }
        val minute = now.truncatedTo(ChronoUnit.MINUTES)
        val (hour, day) = store.counts(hourFrom = minute.minus(59, ChronoUnit.MINUTES), dayFrom = minute.minus(1439, ChronoUnit.MINUTES))
        if (day >= perDay) return@withLock HOUR.seconds
        if (hour >= perHour) return@withLock 5 * MINUTE.seconds
        store.add(minute)
        lastMinute.addLast(now)
        null
    }

    companion object {
        const val PER_MINUTE = 60
        const val PER_HOUR = 1_000
        const val PER_DAY = 5_000
        private val MINUTE: Duration = Duration.ofMinutes(1)
        private val HOUR: Duration = Duration.ofHours(1)

        /** How long `esv_usage` rows are kept: the day's limit reads no further back. */
        val KEEP_FOR: Duration = Duration.ofDays(1)
    }
}
