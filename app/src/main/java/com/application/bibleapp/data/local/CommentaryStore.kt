package com.application.bibleapp.data.local

import android.content.Context
import android.util.Log
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.CommentaryFormatException
import com.application.bibleapp.data.model.CommentaryJson
import com.application.bibleapp.data.model.UsfmBookCodes
import com.application.bibleapp.data.remote.HttpClientProvider
import com.application.bibleapp.data.remote.offlineOr
import com.application.bibleapp.utils.NetworkUtils
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The classic commentaries for the study sheet (#503) and About this book (#595); a fake stands in for it in tests. */
interface CommentarySource {
    /**
     * [chapter] of [bookId] in [commentary], from the phone if it was read before, or else fetched
     * once and kept. Null when the commentary has nothing on that chapter (Matthew Henry skips
     * the Song of Songs, and Rieger more than half of the books). Throws [NoInternetException] offline
     * before it's kept.
     */
    suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryChapter?

    /**
     * [commentary]'s introduction to [bookId] (#595), as plain text, a paragraph per line; null
     * when it has none (Matthew Henry skips the Song of Songs). All of a commentary's introductions
     * come in one file, fetched and kept the first time any is opened. Throws as [chapter] does.
     */
    suspend fun bookIntroduction(commentary: Commentary, bookId: Int): String?
}

/**
 * Commentaries from bible.helloao.org (free, no key, no account; the same host as the Bibles and
 * audio): one chapter per request, `GET /api/c/<id>/<BOOK>/<chapter>.json`, when it's first
 * opened. Each answer is kept as it came in `files/commentaries/<id>/<BOOK>/<chapter>.json`, so it
 * reads offline afterwards. The books' introductions (#595) are one more file, `<id>/books.json`,
 * 270–530 KB. Not in the backup (only the files
 * `data_extraction_rules.xml` lists are), since they can be fetched again.
 */
class CommentaryStore(context: Context) : CommentarySource {

    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, FOLDER)
    private val lock = Mutex()

    override suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryChapter? {
        if (!commentary.covers(bookId)) return null
        val code = UsfmBookCodes.code(bookId) ?: return null
        return keptOrFetched("${commentary.apiId}/$code/$chapter", CommentaryJson::parse)
    }

    override suspend fun bookIntroduction(commentary: Commentary, bookId: Int): String? {
        if (!commentary.hasIntroductions) return null
        val code = UsfmBookCodes.code(bookId) ?: return null
        return keptOrFetched("${commentary.apiId}/books", CommentaryJson::parseBookIntroductions)?.get(code)
    }

    /**
     * `<path>.json`, read with [parse]: the copy on the phone, or else fetched and kept. Null when
     * the site doesn't have it (404).
     */
    private suspend fun <T : Any> keptOrFetched(path: String, parse: (String) -> T): T? = withContext(Dispatchers.IO) {
        val file = File(root, "$path.json")
        val missing = File(root, "$path.missing")
        lock.withLock {
            if (missing.isFile) return@withLock null
            if (file.isFile) {
                try {
                    return@withLock parse(file.readText())
                } catch (e: CommentaryFormatException) {
                    // A damaged copy: fetch it again.
                    Log.w(TAG, "Kept commentary file unreadable, fetching again", e)
                    file.delete()
                }
            }
            if (!NetworkUtils.isOnline(appContext)) throw NoInternetException()
            val response = try {
                HttpClientProvider.client.get("$BASE_URL/$path.json") {
                    timeout {
                        requestTimeoutMillis = TIMEOUT_MS
                        socketTimeoutMillis = TIMEOUT_MS
                    }
                }
            } catch (e: Exception) {
                throw offlineOr(e, NetworkUtils.connection(appContext)) // a network Android couldn't confirm (#586)
            }
            when (response.status) {
                HttpStatusCode.OK -> {
                    val body = response.bodyAsText()
                    // Parsed before it's kept, so a portal's login page is never saved as a commentary.
                    val parsed = try {
                        parse(body)
                    } catch (e: CommentaryFormatException) {
                        throw IOException("Commentary couldn't be read", e)
                    }
                    file.parentFile?.mkdirs()
                    val part = File(root, "$path.json.part")
                    part.writeText(body)
                    if (!part.renameTo(file)) part.delete()
                    parsed
                }
                // Not in this commentary: remembered, so offline it still says so.
                HttpStatusCode.NotFound -> {
                    missing.parentFile?.mkdirs()
                    missing.createNewFile()
                    null
                }
                else -> throw IOException("Commentary returned ${response.status}")
            }
        }
    }

    private companion object {
        const val TAG = "CommentaryStore"
        const val FOLDER = "commentaries"
        const val BASE_URL = "https://bible.helloao.org/api/c"
        /** Matthew Henry's longest chapters are a few hundred KB. */
        const val TIMEOUT_MS = 30_000L
    }
}
