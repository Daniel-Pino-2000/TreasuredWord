package com.application.bibleapp.server.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import com.application.bibleapp.server.routes.AI_DAILY_LIMIT
import com.application.bibleapp.server.routes.aiAnswersUsedToday
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Rate-limit zone name for AuthRoutes' unauthenticated endpoints (register/login/refresh) —
 *  see routes/AuthRoutes.kt. These are the only endpoints an attacker can hit without already
 *  holding a valid token, which makes them the actual brute-force/credential-stuffing target;
 *  everything else sits behind `authenticate("auth-jwt")` already. */
val AUTH_RATE_LIMIT = RateLimitName("auth")

/** Rate-limit zone for every endpoint that sends an email (#156). Much stricter than [AUTH_RATE_LIMIT]:
 *  each email costs part of the provider's daily allowance and lands in a real person's inbox. */
val EMAIL_RATE_LIMIT = RateLimitName("email")

/** Rate-limit zone for the Bible Helper's questions (#124), on top of its 15-a-day limit: a
 *  loop sending questions would otherwise use a whole day's free neurons in seconds. */
val AI_RATE_LIMIT = RateLimitName("ai")

/** Rate-limit zone for reporting Bible Helper answers (#125): plenty for real reports, not enough to flood the table. */
val AI_REPORT_RATE_LIMIT = RateLimitName("ai-report")

/** Rate-limit zone for search by meaning (#287): each search spends a little of the AI's free neurons. */
val SEARCH_RATE_LIMIT = RateLimitName("search")

/** Rate-limit zone for reporting searches that didn't help (#402): like [AI_REPORT_RATE_LIMIT], but signed out. */
val SEARCH_REPORT_RATE_LIMIT = RateLimitName("search-report")

/** Rate-limit zones for reading the ESV through the server (#377): each IP's share of the key's
 *  60 a minute and 1,000 an hour for everyone, so one phone (or a script) can't use them all up. */
val ESV_RATE_LIMIT = RateLimitName("esv")
val ESV_HOURLY_RATE_LIMIT = RateLimitName("esv-hourly")

/**
 * The caller's IP address, as both rate limits' key. Ktor's own default key is the same for
 * every caller, which made a limit server-wide (#162). On Render the server sits behind
 * Cloudflare and Render's proxy, so the TCP connection always comes from a proxy: Cloudflare puts
 * the real address in True-Client-IP, and Render puts it first in X-Forwarded-For. Either header
 * can be forged by a client that reaches the server another way, so these limits slow abuse
 * rather than stop it; the per-account limit in EmailCodeStore is what protects one person's
 * inbox, and bcrypt's slowness what protects a password.
 */
internal fun ApplicationCall.clientIp(): String =
    request.headers["True-Client-IP"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: request.headers["X-Forwarded-For"]?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
        ?: request.origin.remoteHost

/**
 * Keyed by the caller's IP ([clientIp]) rather than by account, since the whole point is
 * limiting an attacker who doesn't have valid credentials yet — a per-account key would do
 * nothing for the register/credential-stuffing case, only for an already-known email. 10
 * requests/minute is generous for a real user (a handful of login attempts, or a client retrying
 * a dropped connection) while still cutting off a brute-force loop by roughly two orders of
 * magnitude (Phase 5).
 *
 * Until #162 the auth zone had no key of its own, so Ktor's default (one key for everyone) made
 * it 10 a minute for the whole server: ten people signing in at once locked out the eleventh.
 */
fun Application.configureRateLimiting(clock: Clock = Clock.systemUTC()) {
    install(RateLimit) {
        register(AUTH_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.minutes)
            requestKey { call -> call.clientIp() }
        }
        // 10 emails an hour from one IP: enough for a household creating accounts and asking
        // for a new code or two, far too few to be worth abusing (#156).
        register(EMAIL_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.hours)
            requestKey { call -> call.clientIp() }
        }
        // 5 questions a minute per account (#124). Unlike the zones above, the caller is signed
        // in (the zone sits inside authenticate), so the key is the account and a shared IP
        // (a church's Wi-Fi) doesn't hold back everyone on it.
        register(AI_RATE_LIMIT) {
            rateLimiter(limit = 5, refillPeriod = 1.minutes)
            requestKey { call -> call.principal<JWTPrincipal>()?.payload?.subject ?: call.clientIp() }
            // Someone who has used up today's questions isn't counted here (a weight of 0 always
            // passes), so however often they try, they hear that today's questions are used up,
            // not "a lot of questions at once" (#271). One primary-key read per question.
            requestWeight { call, _ ->
                val userId = call.principal<JWTPrincipal>()?.payload?.subject?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                if (userId != null && aiAnswersUsedToday(userId, clock) >= AI_DAILY_LIMIT) 0 else 1
            }
        }
        // 10 reports an hour per account (#125), keyed like the ai zone.
        register(AI_REPORT_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.hours)
            requestKey { call -> call.principal<JWTPrincipal>()?.payload?.subject ?: call.clientIp() }
        }
        // 20 searches a minute per IP (#287): the app searches by meaning only when a search is
        // submitted, so a person makes a few a minute at most; a shared IP (a church's Wi-Fi)
        // still has room. Signed out, so the IP is the only key.
        register(SEARCH_RATE_LIMIT) {
            rateLimiter(limit = 20, refillPeriod = 1.minutes)
            requestKey { call -> call.clientIp() }
        }
        // 10 search reports an hour per IP (#402), like the Bible Helper's reports, but signed
        // out, so the IP is the only key. A person reports a search now and then, not ten an hour.
        register(SEARCH_REPORT_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.hours)
            requestKey { call -> call.clientIp() }
        }
        // ESV chapters and searches (#377), signed out, so by IP: 20 a minute is a chapter every
        // three seconds, more than anyone reads, and 200 an hour leaves the key's 1,000 for
        // others. A shared IP (a church's Wi-Fi) shares these.
        register(ESV_RATE_LIMIT) {
            rateLimiter(limit = 20, refillPeriod = 1.minutes)
            requestKey { call -> call.clientIp() }
        }
        register(ESV_HOURLY_RATE_LIMIT) {
            rateLimiter(limit = 200, refillPeriod = 1.hours)
            requestKey { call -> call.clientIp() }
        }
    }
}
