package com.application.bibleapp.data.local

import android.content.Context
import android.util.Log
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.model.CommentaryChapter
import com.application.bibleapp.data.model.CommentaryFormatException
import com.application.bibleapp.data.model.CommentaryJson
import com.application.bibleapp.data.model.UsfmBookCodes
import com.application.bibleapp.data.remote.HttpClientProvider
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

/** A chapter of a classic commentary for the study sheet (#503); a fake stands in for it in tests. */
interface CommentarySource {
    /**
     * [chapter] of [bookId] in [commentary], from the phone if it was read before, or else fetched
     * once and kept. Null when the commentary has nothing on that chapter (Matthew Henry skips
     * the Song of Songs). Throws [NoInternetException] offline before it's kept.
     */
    suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryChapter?
}

/**
 * Commentaries from bible.helloao.org (free, no key, no account; the same host as the Bibles and
 * audio): one chapter per request, `GET /api/c/<id>/<BOOK>/<chapter>.json`, when it's first
 * opened. Each answer is kept as it came in `files/commentaries/<id>/<BOOK>/<chapter>.json`, so it
 * reads offline afterwards; nothing is downloaded in bulk. Not in the backup (only the files
 * `data_extraction_rules.xml` lists are), since they can be fetched again.
 */
class CommentaryStore(context: Context) : CommentarySource {

    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, FOLDER)
    private val lock = Mutex()

    override suspend fun chapter(commentary: Commentary, bookId: Int, chapter: Int): CommentaryChapter? =
        withContext(Dispatchers.IO) {
            val code = UsfmBookCodes.code(bookId) ?: return@withContext null
            val folder = File(root, "${commentary.apiId}/$code")
            val file = File(folder, "$chapter.json")
            val missing = File(folder, "$chapter.missing")
            lock.withLock {
                if (missing.isFile) return@withLock null
                if (file.isFile) {
                    try {
                        return@withLock CommentaryJson.parse(file.readText())
                    } catch (e: CommentaryFormatException) {
                        // A damaged copy: fetch it again.
                        Log.w(TAG, "Kept commentary chapter unreadable, fetching again", e)
                        file.delete()
                    }
                }
                if (!NetworkUtils.isOnline(appContext)) throw NoInternetException()
                val response = HttpClientProvider.client.get("$BASE_URL/${commentary.apiId}/$code/$chapter.json") {
                    timeout {
                        requestTimeoutMillis = TIMEOUT_MS
                        socketTimeoutMillis = TIMEOUT_MS
                    }
                }
                when (response.status) {
                    HttpStatusCode.OK -> {
                        val body = response.bodyAsText()
                        // Parsed before it's kept, so a portal's login page is never saved as a chapter.
                        val parsed = try {
                            CommentaryJson.parse(body)
                        } catch (e: CommentaryFormatException) {
                            throw IOException("Commentary chapter couldn't be read", e)
                        }
                        folder.mkdirs()
                        val part = File(folder, "$chapter.json.part")
                        part.writeText(body)
                        if (!part.renameTo(file)) part.delete()
                        parsed
                    }
                    // Not in this commentary: remembered, so offline it still says so.
                    HttpStatusCode.NotFound -> {
                        folder.mkdirs()
                        missing.createNewFile()
                        null
                    }
                    else -> throw IOException("Commentary chapter returned ${response.status}")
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
