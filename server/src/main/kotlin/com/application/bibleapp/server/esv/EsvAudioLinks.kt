package com.application.bibleapp.server.esv

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * The last few chapter recordings' addresses (#422), so a reader who pauses, seeks or loses the
 * connection doesn't cost another of the key's queries each time the player opens the stream
 * again. Only Crossway's MP3 addresses are kept, never ESV text or audio, and only for [keepFor]:
 * long enough for one listening session, short enough that an address Crossway changes or
 * expires is soon asked for again.
 */
class EsvAudioLinks(
    private val clock: Clock = Clock.systemUTC(),
    private val keepFor: Duration = KEEP_FOR,
    private val maxEntries: Int = MAX_ENTRIES
) {
    private class Entry(val url: String?, val at: Instant)

    private val lock = Mutex()
    private val entries = LinkedHashMap<Pair<Int, Int>, Entry>(16, 0.75f, true)

    /**
     * [bookId] [chapter]'s address: the kept one while it's fresh, otherwise [fetch]'s, which is
     * then kept. Null (no recording) is kept too. [fetch] runs outside the lock, so a slow call
     * to Crossway doesn't hold up other chapters.
     */
    suspend fun get(bookId: Int, chapter: Int, fetch: suspend () -> String?): String? {
        val key = bookId to chapter
        lock.withLock {
            val entry = entries[key]
            if (entry != null && Duration.between(entry.at, clock.instant()) < keepFor) return entry.url
        }
        val url = fetch()
        lock.withLock {
            entries[key] = Entry(url, clock.instant())
            while (entries.size > maxEntries) entries.remove(entries.keys.first())
        }
        return url
    }

    /** Whether [bookId] [chapter]'s address is kept and fresh: then asking for it costs nothing. */
    suspend fun isFresh(bookId: Int, chapter: Int): Boolean = lock.withLock {
        val entry = entries[bookId to chapter] ?: return@withLock false
        Duration.between(entry.at, clock.instant()) < keepFor
    }

    companion object {
        val KEEP_FOR: Duration = Duration.ofMinutes(10)
        const val MAX_ENTRIES = 300
    }
}
