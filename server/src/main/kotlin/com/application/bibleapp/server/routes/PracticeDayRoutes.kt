package com.application.bibleapp.server.routes

import com.application.bibleapp.server.auth.currentUserId
import com.application.bibleapp.server.db.dbQuery
import com.application.bibleapp.server.db.tables.PracticeDays
import com.application.bibleapp.server.models.ErrorResponse
import com.application.bibleapp.server.models.PracticeDaysRequest
import com.application.bibleapp.server.models.PracticeDaysResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.andWhere
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** How many days back the account keeps (#462): more than any streak the app shows needs. */
const val PRACTICE_DAYS_KEPT = 400L

/** The most days one push takes: a device keeps no more than [PRACTICE_DAYS_KEPT]. */
const val MAX_PRACTICE_DAYS_PER_PUSH = 400

/**
 * The oldest day kept as of [today] (the server's UTC date). Phones are up to 14 hours either
 * side of UTC, which a 400-day window doesn't need to care about.
 */
internal fun oldestPracticeDayKept(today: LocalDate): LocalDate = today.minusDays(PRACTICE_DAYS_KEPT)

/**
 * The days of a push worth storing, or an error message. Days older than the kept window are
 * dropped quietly (a long-offline phone may still hold them). A day more than one day past the
 * server's date can't be a real local date anywhere (UTC+14 is at most a day ahead), so it's refused.
 */
internal fun practiceDaysToStore(request: PracticeDaysRequest, today: LocalDate): Result<Set<LocalDate>> {
    if (request.days.size > MAX_PRACTICE_DAYS_PER_PUSH) {
        return Result.failure(IllegalArgumentException("at most $MAX_PRACTICE_DAYS_PER_PUSH days per push"))
    }
    val parsed = request.days.map { runCatching { LocalDate.parse(it) }.getOrNull() }
    if (parsed.any { it == null }) return Result.failure(IllegalArgumentException("days must be ISO dates (yyyy-MM-dd)"))
    val days = parsed.filterNotNull().toSet()
    if (days.any { it.isAfter(today.plusDays(1)) }) return Result.failure(IllegalArgumentException("days must not be in the future"))
    val oldest = oldestPracticeDayKept(today)
    return Result.success(days.filterTo(mutableSetOf()) { !it.isBefore(oldest) })
}

private fun keptDays(userId: UUID, since: LocalDate?): List<String> {
    val query = PracticeDays.selectAll().where { PracticeDays.userId eq userId }
    if (since != null) query.andWhere { PracticeDays.day greaterEq since }
    return query.orderBy(PracticeDays.day, SortOrder.ASC).map { it[PracticeDays.day].toString() }
}

/** The Memorize streak's days (#462) — see docs/api_contract.md, "Practice days". */
fun Route.practiceDayRoutes() {
    authenticate("auth-jwt") {

        get("/practice-days") {
            val userId = call.currentUserId()
            val since = call.request.queryParameters["since"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            call.respond(HttpStatusCode.OK, PracticeDaysResponse(dbQuery { keptDays(userId, since) }))
        }

        // Adds days (a day already there is ignored, so a push sent twice is harmless), trims
        // what's older than the kept window, and answers with every day kept: one request both
        // pushes and pulls.
        post("/practice-days") {
            val userId = call.currentUserId()
            val request = call.receive<PracticeDaysRequest>()
            val today = LocalDate.now(ZoneOffset.UTC)
            val days = practiceDaysToStore(request, today).getOrElse {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(code = "VALIDATION_ERROR", message = it.message ?: "invalid days"))
                return@post
            }
            val kept = dbQuery {
                if (days.isNotEmpty()) {
                    PracticeDays.batchInsert(days, ignore = true, shouldReturnGeneratedValues = false) { day ->
                        this[PracticeDays.userId] = userId
                        this[PracticeDays.day] = day
                    }
                }
                val oldest = oldestPracticeDayKept(today)
                PracticeDays.deleteWhere { with(it) { (PracticeDays.userId eq userId) and (PracticeDays.day less oldest) } }
                keptDays(userId, null)
            }
            call.respond(HttpStatusCode.OK, PracticeDaysResponse(kept))
        }
    }
}
